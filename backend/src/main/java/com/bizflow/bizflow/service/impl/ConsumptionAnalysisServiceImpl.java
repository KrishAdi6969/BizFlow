package com.bizflow.bizflow.service.impl;

import com.bizflow.bizflow.dto.ConsumptionPoint;
import com.bizflow.bizflow.dto.ConsumptionReport;
import com.bizflow.bizflow.dto.DailyConsumption;
import com.bizflow.bizflow.dto.ItemConsumption;
import com.bizflow.bizflow.dto.ItemConsumptionTotal;
import com.bizflow.bizflow.dto.ItemOption;
import com.bizflow.bizflow.dto.ItemOptionPage;
import com.bizflow.bizflow.entity.Inventory;
import com.bizflow.bizflow.enums.ConsumptionGrouping;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.InventoryRepository;
import com.bizflow.bizflow.repository.ItemAverageStock;
import com.bizflow.bizflow.repository.StockTransactionRepository;
import com.bizflow.bizflow.service.ConsumptionAnalysisService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ConsumptionAnalysisServiceImpl implements ConsumptionAnalysisService {
    static final int MAX_RANGE_DAYS = 366;
    private static final int TOP_ITEMS = 3;
    /** Most items returned when no item is selected; the report says how many there were in all. */
    static final int MAX_ITEMS = 50;
    static final int MAX_OPTION_PAGE_SIZE = 50;
    private static final BigDecimal DAYS_PER_WEEK = BigDecimal.valueOf(7);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /** Highest turnover first; items with no stock on hand (no turnover) after those; then quantity, then name. */
    private static final Comparator<ItemConsumption> HIGHEST_CONSUMPTION_FIRST =
            Comparator.comparing(ItemConsumption::turnover, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(ItemConsumption::total, Comparator.reverseOrder())
                    .thenComparing(ItemConsumption::name, String.CASE_INSENSITIVE_ORDER);

    private final StockTransactionRepository transactionRepository;
    private final InventoryRepository inventoryRepository;
    private final AuthRepository authRepository;
    private final Clock clock;

    @Autowired
    public ConsumptionAnalysisServiceImpl(StockTransactionRepository transactionRepository,
                                          InventoryRepository inventoryRepository,
                                          AuthRepository authRepository) {
        this(transactionRepository, inventoryRepository, authRepository, Clock.systemDefaultZone());
    }

    public ConsumptionAnalysisServiceImpl(StockTransactionRepository transactionRepository,
                                          InventoryRepository inventoryRepository,
                                          AuthRepository authRepository, Clock clock) {
        this.transactionRepository = transactionRepository;
        this.inventoryRepository = inventoryRepository;
        this.authRepository = authRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public ConsumptionReport consumption(String email, LocalDate from, LocalDate to, Long itemId,
                                         ConsumptionGrouping groupBy) {
        return consumption(email, from, to, itemId, groupBy, MAX_ITEMS);
    }

    @Override
    @Transactional(readOnly = true)
    public ConsumptionReport consumptionForExport(String email, LocalDate from, LocalDate to, ConsumptionGrouping groupBy) {
        return consumption(email, from, to, null, groupBy, Integer.MAX_VALUE);
    }

    private ConsumptionReport consumption(String email, LocalDate from, LocalDate to, Long itemId,
                                          ConsumptionGrouping groupBy, int maxItems) {
        Long businessId = requireBusinessId(email);
        long days = validateRange(from, to);
        ConsumptionGrouping grouping = groupBy == null ? ConsumptionGrouping.WEEK : groupBy;
        Inventory selected = itemId == null ? null : inventoryRepository.findByIdAndBusinessId(itemId, businessId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found"));

        LocalDate previousTo = from.minusDays(1);
        LocalDate previousFrom = previousTo.minusDays(days - 1);

        List<ItemConsumption> items = rankedItems(
                transactionRepository.sumConsumedByItem(businessId, itemId, from, to),
                transactionRepository.sumConsumedByItem(businessId, itemId, previousFrom, previousTo),
                transactionRepository.averageOnHand(businessId, itemId, from, to),
                selected, days);
        int itemCount = items.size();
        if (items.size() > maxItems) {
            items = items.subList(0, maxItems);
        }

        List<ConsumptionPoint> series = selected == null ? List.of()
                : buckets(from, to, grouping, transactionRepository.dailyConsumed(businessId, itemId, from, to));

        return new ConsumptionReport(from, to, previousFrom, previousTo, grouping, items, itemCount, series);
    }

    private List<ItemConsumption> rankedItems(List<ItemConsumptionTotal> current, List<ItemConsumptionTotal> previous,
                                              List<ItemAverageStock> stock, Inventory selected, long days) {
        // Every item consumed in either period, so a drop to zero is still visible
        Map<Long, ItemConsumptionTotal> items = new LinkedHashMap<>();
        current.forEach(t -> items.put(t.itemId(), t));
        previous.forEach(t -> items.putIfAbsent(t.itemId(), t));
        if (selected != null) {
            items.putIfAbsent(selected.getId(),
                    new ItemConsumptionTotal(selected.getId(), selected.getName(), selected.getUnit(), BigDecimal.ZERO));
        }
        Map<Long, BigDecimal> currentTotals = totalsById(current);
        Map<Long, BigDecimal> previousTotals = totalsById(previous);
        Map<Long, BigDecimal> averages = stock.stream()
                .filter(s -> s.getAverageOnHand() != null)
                .collect(Collectors.toMap(ItemAverageStock::getItemId, ItemAverageStock::getAverageOnHand, (a, b) -> a));

        List<ItemConsumption> ranked = items.values().stream()
                .map(item -> {
                    BigDecimal total = currentTotals.getOrDefault(item.itemId(), BigDecimal.ZERO);
                    BigDecimal before = previousTotals.getOrDefault(item.itemId(), BigDecimal.ZERO);
                    BigDecimal average = averages.getOrDefault(item.itemId(), BigDecimal.ZERO)
                            .setScale(2, RoundingMode.HALF_UP);
                    return new ItemConsumption(item.itemId(), item.name(), item.unit(), total,
                            perWeek(total, days), before, changePercent(total, before),
                            average, turnover(total, average), false);
                })
                .sorted(HIGHEST_CONSUMPTION_FIRST)
                .toList();

        List<ItemConsumption> flagged = new ArrayList<>(ranked.size());
        int topCount = 0;
        for (ItemConsumption item : ranked) {
            boolean top = topCount < TOP_ITEMS && item.total().signum() > 0;
            if (top) {
                topCount++;
            }
            flagged.add(top ? withTop(item) : item);
        }
        return flagged;
    }

    /** Splits the range into day, Monday-week or calendar-month buckets clamped to it, with empty buckets as 0. */
    private static List<ConsumptionPoint> buckets(LocalDate from, LocalDate to, ConsumptionGrouping grouping,
                                                  List<DailyConsumption> daily) {
        List<ConsumptionPoint> points = new ArrayList<>();
        int next = 0;
        for (LocalDate start = from; !start.isAfter(to); ) {
            LocalDate end = min(bucketEnd(start, grouping), to);
            BigDecimal quantity = BigDecimal.ZERO;
            // daily is sorted oldest first, so each row belongs to the current or a later bucket
            while (next < daily.size() && !daily.get(next).date().isAfter(end)) {
                if (!daily.get(next).date().isBefore(start)) {
                    quantity = quantity.add(daily.get(next).total());
                }
                next++;
            }
            points.add(new ConsumptionPoint(start, end, quantity));
            start = end.plusDays(1);
        }
        return points;
    }

    private static LocalDate bucketEnd(LocalDate date, ConsumptionGrouping grouping) {
        return switch (grouping) {
            case DAY -> date;
            case WEEK -> date.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
            case MONTH -> date.with(TemporalAdjusters.lastDayOfMonth());
        };
    }

    private long validateRange(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw badRequest("Both from and to dates are required.");
        }
        if (from.isAfter(to)) {
            throw badRequest("The start date must be on or before the end date.");
        }
        if (to.isAfter(LocalDate.now(clock))) {
            throw badRequest("The end date cannot be in the future.");
        }
        long days = ChronoUnit.DAYS.between(from, to) + 1;
        if (days > MAX_RANGE_DAYS) {
            throw badRequest("The date range cannot be longer than " + MAX_RANGE_DAYS + " days.");
        }
        return days;
    }

    private static BigDecimal perWeek(BigDecimal total, long days) {
        return total.multiply(DAYS_PER_WEEK).divide(BigDecimal.valueOf(days), 2, RoundingMode.HALF_UP);
    }

    /** How many times the average stock was used up; null when there was no stock on hand to measure against. */
    private static BigDecimal turnover(BigDecimal total, BigDecimal averageOnHand) {
        if (averageOnHand.signum() <= 0) {
            return null;
        }
        return total.divide(averageOnHand, 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal changePercent(BigDecimal current, BigDecimal previous) {
        if (previous.signum() == 0) {
            return null;
        }
        return current.subtract(previous).multiply(HUNDRED).divide(previous, 1, RoundingMode.HALF_UP);
    }

    private static Map<Long, BigDecimal> totalsById(List<ItemConsumptionTotal> totals) {
        return totals.stream().collect(Collectors.toMap(ItemConsumptionTotal::itemId, ItemConsumptionTotal::total,
                BigDecimal::add));
    }

    private static ItemConsumption withTop(ItemConsumption i) {
        return new ItemConsumption(i.itemId(), i.name(), i.unit(), i.total(), i.perWeek(), i.previousTotal(),
                i.changePercent(), i.averageOnHand(), i.turnover(), true);
    }

    @Override
    @Transactional(readOnly = true)
    public ItemOptionPage searchItems(String email, String q, int page, int size) {
        Long businessId = requireBusinessId(email);
        if (page < 0 || size < 1 || size > MAX_OPTION_PAGE_SIZE) {
            throw badRequest("Page must be 0 or more and size between 1 and " + MAX_OPTION_PAGE_SIZE + ".");
        }
        String term = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        String pattern = "%" + term.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        // A Slice fetches one extra row to learn whether another page exists, without counting every match
        Slice<ItemOption> slice = inventoryRepository.findOptions(businessId, pattern, PageRequest.of(page, size));
        return new ItemOptionPage(slice.getContent(), slice.hasNext());
    }

    private static LocalDate min(LocalDate a, LocalDate b) {
        return a.isBefore(b) ? a : b;
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private Long requireBusinessId(String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required.");
        }
        Long businessId = authRepository.findBusinessIdByUserEmail(email);
        if (businessId == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No business membership was found.");
        }
        return businessId;
    }
}
