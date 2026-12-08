package com.bizflow.bizflow.service.analytics;

import com.bizflow.bizflow.service.analytics.ConsumptionAnalysisService.Selection;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.SliceImpl;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ConsumptionAnalysisServiceTest {
    private static final String EMAIL = "manager@example.com";
    private static final long BUSINESS = 7L;
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 25);
    // 14 days; 1 Nov 2026 is a Sunday
    private static final LocalDate FROM = LocalDate.of(2026, 11, 1);
    private static final LocalDate TO = LocalDate.of(2026, 11, 14);
    private static final LocalDate PREV_FROM = LocalDate.of(2026, 10, 18);
    private static final LocalDate PREV_TO = LocalDate.of(2026, 10, 31);

    private StockTransactionRepository transactions;
    private InventoryRepository inventory;
    private AuthRepository auth;
    private ConsumptionAnalysisService service;

    @BeforeEach
    void setUp() {
        transactions = mock(StockTransactionRepository.class);
        inventory = mock(InventoryRepository.class);
        auth = mock(AuthRepository.class);
        when(auth.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS);
        when(transactions.sumConsumedByItem(any(), any(), any(), any())).thenReturn(List.of());
        when(transactions.dailyConsumed(any(), any(), any(), any())).thenReturn(List.of());
        when(transactions.averageOnHand(any(), any(), any(), any())).thenReturn(List.of());
        Clock clock = Clock.fixed(TODAY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        service = new ConsumptionAnalysisService(transactions, inventory, auth, clock);
    }

    // ------------------------------------------------------------------
    // Validation and access
    // ------------------------------------------------------------------

    @Test
    void consumption_Should_Return401_When_NotSignedIn() {
        assertStatus(() -> service.consumption(null, new Selection(FROM, TO, null, ConsumptionGrouping.DAY)), HttpStatus.UNAUTHORIZED);
    }

    @Test
    void consumption_Should_Return403_When_UserHasNoBusiness() {
        when(auth.findBusinessIdByUserEmail("loner@example.com")).thenReturn(null);
        assertStatus(() -> service.consumption("loner@example.com", new Selection(FROM, TO, null, ConsumptionGrouping.DAY)),
                HttpStatus.FORBIDDEN);
    }

    @Test
    void consumption_Should_Return400_When_DatesMissing() {
        assertStatus(() -> service.consumption(EMAIL, new Selection(null, TO, null, ConsumptionGrouping.DAY)), HttpStatus.BAD_REQUEST);
        assertStatus(() -> service.consumption(EMAIL, new Selection(FROM, null, null, ConsumptionGrouping.DAY)), HttpStatus.BAD_REQUEST);
    }

    @Test
    void consumption_Should_Return400_When_FromIsAfterTo() {
        assertStatus(() -> service.consumption(EMAIL, new Selection(TO, FROM, null, ConsumptionGrouping.DAY)), HttpStatus.BAD_REQUEST);
    }

    @Test
    void consumption_Should_Return400_When_RangeEndsInTheFuture() {
        assertStatus(() -> service.consumption(EMAIL, new Selection(FROM, TODAY.plusDays(1), null, ConsumptionGrouping.DAY)),
                HttpStatus.BAD_REQUEST);
    }

    @Test
    void consumption_Should_AllowARangeEndingToday() {
        assertThat(service.consumption(EMAIL, new Selection(FROM, TODAY, null, ConsumptionGrouping.DAY)).to()).isEqualTo(TODAY);
    }

    @Test
    void consumption_Should_Return400_When_RangeIsLongerThan366Days() {
        assertStatus(() -> service.consumption(EMAIL, new Selection(TODAY.minusDays(366), TODAY, null, ConsumptionGrouping.MONTH)),
                HttpStatus.BAD_REQUEST);
        assertThat(service.consumption(EMAIL, new Selection(TODAY.minusDays(365), TODAY, null, ConsumptionGrouping.MONTH)))
                .isNotNull();
    }

    @Test
    void consumption_Should_Return404_When_ItemBelongsToAnotherBusiness() {
        when(inventory.findByIdAndBusinessId(99L, BUSINESS)).thenReturn(Optional.empty());
        assertStatus(() -> service.consumption(EMAIL, new Selection(FROM, TO, 99L, ConsumptionGrouping.DAY)), HttpStatus.NOT_FOUND);
    }

    @Test
    void consumption_Should_DefaultToWeeklyBuckets_When_NoGroupingGiven() {
        assertThat(service.consumption(EMAIL, new Selection(FROM, TO, null, null)).groupBy()).isEqualTo(ConsumptionGrouping.WEEK);
    }

    // ------------------------------------------------------------------
    // Totals, rate and comparison
    // ------------------------------------------------------------------

    @Test
    void consumption_Should_ReportThePreviousPeriodOfTheSameLength() {
        ConsumptionReport report = service.consumption(EMAIL, new Selection(FROM, TO, null, ConsumptionGrouping.DAY));

        assertThat(report.from()).isEqualTo(FROM);
        assertThat(report.to()).isEqualTo(TO);
        assertThat(report.previousFrom()).isEqualTo(PREV_FROM);
        assertThat(report.previousTo()).isEqualTo(PREV_TO);
    }

    @Test
    void consumption_Should_CalculateWeeklyRateAndChangeAgainstThePreviousPeriod() {
        current(total(1L, "Flour", "kg", "28"));
        previous(total(1L, "Flour", "kg", "20"));

        ItemConsumption flour = service.consumption(EMAIL, new Selection(FROM, TO, null, ConsumptionGrouping.DAY)).items().get(0);

        assertThat(flour.itemId()).isEqualTo(1L);
        assertThat(flour.name()).isEqualTo("Flour");
        assertThat(flour.unit()).isEqualTo("kg");
        assertThat(flour.total()).isEqualByComparingTo("28");
        assertThat(flour.perWeek()).isEqualByComparingTo("14.00");   // 28 over 14 days
        assertThat(flour.previousTotal()).isEqualByComparingTo("20");
        assertThat(flour.changePercent()).isEqualByComparingTo("40.0");
    }

    @Test
    void consumption_Should_RoundTheWeeklyRateToTwoDecimals() {
        LocalDate to = FROM.plusDays(2);
        when(transactions.sumConsumedByItem(BUSINESS, null, FROM, to))
                .thenReturn(List.of(total(1L, "Flour", "kg", "10")));

        // 10 kg over 3 days = 23.333... per week
        ItemConsumption flour = service.consumption(EMAIL, new Selection(FROM, to, null, ConsumptionGrouping.DAY))
                .items().get(0);

        assertThat(flour.perWeek()).isEqualByComparingTo("23.33");
    }

    @Test
    void consumption_Should_LeaveChangeEmpty_When_NothingWasConsumedInThePreviousPeriod() {
        current(total(1L, "Flour", "kg", "28"));

        ItemConsumption flour = service.consumption(EMAIL, new Selection(FROM, TO, null, ConsumptionGrouping.DAY)).items().get(0);

        assertThat(flour.previousTotal()).isEqualByComparingTo("0");
        assertThat(flour.changePercent()).isNull();
    }

    @Test
    void consumption_Should_IncludeItemsOnlyConsumedInThePreviousPeriod() {
        previous(total(2L, "Sugar", "kg", "5"));

        ItemConsumption sugar = service.consumption(EMAIL, new Selection(FROM, TO, null, ConsumptionGrouping.DAY)).items().get(0);

        assertThat(sugar.name()).isEqualTo("Sugar");
        assertThat(sugar.total()).isEqualByComparingTo("0");
        assertThat(sugar.perWeek()).isEqualByComparingTo("0");
        assertThat(sugar.changePercent()).isEqualByComparingTo("-100.0");
        assertThat(sugar.top()).isFalse();
    }

    // ------------------------------------------------------------------
    // Ranking: items use different units, so rank by turnover (consumed / average on hand)
    // ------------------------------------------------------------------

    @Test
    void consumption_Should_CalculateTurnoverAgainstAverageStockOnHand() {
        current(total(1L, "Flour", "kg", "28"));
        stock(average(1L, "14"));

        ItemConsumption flour = service.consumption(EMAIL, new Selection(FROM, TO, null, ConsumptionGrouping.DAY)).items().get(0);

        assertThat(flour.averageOnHand()).isEqualByComparingTo("14.00");
        assertThat(flour.turnover()).isEqualByComparingTo("2.00");
    }

    @Test
    void consumption_Should_LeaveTurnoverEmpty_When_ThereWasNoStockOnHand() {
        current(total(1L, "Flour", "kg", "28"));

        ItemConsumption flour = service.consumption(EMAIL, new Selection(FROM, TO, null, ConsumptionGrouping.DAY)).items().get(0);

        assertThat(flour.averageOnHand()).isEqualByComparingTo("0");
        assertThat(flour.turnover()).isNull();
    }

    @Test
    void consumption_Should_RankByTurnoverThenQuantityAndFlagTheTopThree() {
        current(total(1L, "Flour", "kg", "28"),      // 28 / 14  = 2.00
                total(2L, "Olive oil", "L", "6"),    // 6 / 2    = 3.00
                total(3L, "Salt", "kg", "50"),       // 50 / 500 = 0.10
                total(4L, "Yeast", "kg", "1"),       // no stock on hand: no turnover
                total(5L, "Napkins", "pack", "2"));  // 2 / 4    = 0.50
        stock(average(1L, "14"), average(2L, "2"), average(3L, "500"), average(5L, "4"));

        List<ItemConsumption> items = service.consumption(EMAIL, new Selection(FROM, TO, null, ConsumptionGrouping.DAY)).items();

        assertThat(items).extracting(ItemConsumption::name)
                .containsExactly("Olive oil", "Flour", "Napkins", "Salt", "Yeast");
        assertThat(items).extracting(ItemConsumption::top).containsExactly(true, true, true, false, false);
        assertThat(items.get(0).turnover()).isEqualByComparingTo("3.00");
        assertThat(items.get(4).turnover()).isNull();
    }

    @Test
    void consumption_Should_ReturnAtMost50ItemsAndSayHowManyThereWere() {
        List<ItemConsumptionTotal> many = new ArrayList<>();
        for (long id = 1; id <= 60; id++) {
            many.add(total(id, "Item " + id, "kg", String.valueOf(id)));
        }
        when(transactions.sumConsumedByItem(BUSINESS, null, FROM, TO)).thenReturn(many);

        ConsumptionReport report = service.consumption(EMAIL, new Selection(FROM, TO, null, ConsumptionGrouping.DAY));

        assertThat(report.items()).hasSize(50);
        assertThat(report.itemCount()).isEqualTo(60);
        assertThat(report.items().get(0).name()).isEqualTo("Item 60");
    }

    // ------------------------------------------------------------------
    // Item picker search
    // ------------------------------------------------------------------

    @Test
    void searchItems_Should_MatchNameContainingTheTermInAnyCase() {
        when(inventory.findOptions(eq(BUSINESS), eq("%flo%"), eq(PageRequest.of(0, 20)))).thenReturn(new SliceImpl<>(
                List.of(new ItemOption(1L, "Flour", "1", "kg")), PageRequest.of(0, 20), true));

        ItemOptionPage page = service.searchItems(EMAIL, "  FLO ", 0, 20);

        assertThat(page.items()).extracting(ItemOption::name).containsExactly("Flour");
        assertThat(page.hasMore()).isTrue();
    }

    @Test
    void searchItems_Should_ListEverything_When_TermIsBlank() {
        when(inventory.findOptions(any(), any(), any())).thenReturn(new SliceImpl<>(List.of()));

        service.searchItems(EMAIL, null, 2, 10);

        verify(inventory).findOptions(BUSINESS, "%%", PageRequest.of(2, 10));
    }

    @Test
    void searchItems_Should_TreatWildcardsLiterally() {
        when(inventory.findOptions(any(), any(), any())).thenReturn(new SliceImpl<>(List.of()));

        service.searchItems(EMAIL, "50%_off!", 0, 20);

        verify(inventory).findOptions(BUSINESS, "%50!%!_off!!%", PageRequest.of(0, 20));
    }

    @Test
    void searchItems_Should_Return400_When_PageOrSizeIsOutOfRange() {
        assertStatus(() -> service.searchItems(EMAIL, "", -1, 20), HttpStatus.BAD_REQUEST);
        assertStatus(() -> service.searchItems(EMAIL, "", 0, 0), HttpStatus.BAD_REQUEST);
        assertStatus(() -> service.searchItems(EMAIL, "", 0, 51), HttpStatus.BAD_REQUEST);
    }

    @Test
    void searchItems_Should_Return401_When_NotSignedIn() {
        assertStatus(() -> service.searchItems(null, "", 0, 20), HttpStatus.UNAUTHORIZED);
    }

    // ------------------------------------------------------------------
    // Single item and its series
    // ------------------------------------------------------------------

    @Test
    void consumption_Should_ReturnTheItemWithZeros_When_SelectedItemHasNoConsumption() {
        givenItem(1L, "Flour", "kg");

        ConsumptionReport report = service.consumption(EMAIL, new Selection(FROM, TO, 1L, ConsumptionGrouping.DAY));

        assertThat(report.items()).hasSize(1);
        ItemConsumption flour = report.items().get(0);
        assertThat(flour.name()).isEqualTo("Flour");
        assertThat(flour.unit()).isEqualTo("kg");
        assertThat(flour.total()).isEqualByComparingTo("0");
        assertThat(flour.top()).isFalse();
    }

    @Test
    void consumption_Should_LeaveSeriesEmpty_When_NoItemSelected() {
        current(total(1L, "Flour", "kg", "28"));

        assertThat(service.consumption(EMAIL, new Selection(FROM, TO, null, ConsumptionGrouping.DAY)).series()).isEmpty();
    }

    @Test
    void consumption_Should_FillEveryDayOfTheRange_When_GroupedByDay() {
        givenItem(1L, "Flour", "kg");
        when(transactions.dailyConsumed(BUSINESS, 1L, FROM, TO)).thenReturn(List.of(
                new DailyConsumption(LocalDate.of(2026, 11, 3), new BigDecimal("4")),
                new DailyConsumption(LocalDate.of(2026, 11, 14), new BigDecimal("2.5"))));

        List<ConsumptionPoint> series = service.consumption(EMAIL, new Selection(FROM, TO, 1L, ConsumptionGrouping.DAY)).series();

        assertThat(series).hasSize(14);
        assertThat(series.get(0).start()).isEqualTo(FROM);
        assertThat(series.get(0).end()).isEqualTo(FROM);
        assertThat(series.get(0).quantity()).isEqualByComparingTo("0");
        assertThat(series.get(2).quantity()).isEqualByComparingTo("4");
        assertThat(series.get(13).quantity()).isEqualByComparingTo("2.5");
    }

    @Test
    void consumption_Should_UseMondayWeeksClampedToTheRange_When_GroupedByWeek() {
        givenItem(1L, "Flour", "kg");
        when(transactions.dailyConsumed(BUSINESS, 1L, FROM, TO)).thenReturn(List.of(
                new DailyConsumption(LocalDate.of(2026, 11, 1), new BigDecimal("1")),   // Sunday
                new DailyConsumption(LocalDate.of(2026, 11, 2), new BigDecimal("2")),   // Monday
                new DailyConsumption(LocalDate.of(2026, 11, 8), new BigDecimal("3")),   // Sunday
                new DailyConsumption(LocalDate.of(2026, 11, 13), new BigDecimal("4"))));

        List<ConsumptionPoint> series = service.consumption(EMAIL, new Selection(FROM, TO, 1L, ConsumptionGrouping.WEEK)).series();

        assertThat(series).containsExactly(
                point("2026-11-01", "2026-11-01", "1"),
                point("2026-11-02", "2026-11-08", "5"),
                point("2026-11-09", "2026-11-14", "4"));
    }

    @Test
    void consumption_Should_UseCalendarMonthsClampedToTheRange_When_GroupedByMonth() {
        LocalDate from = LocalDate.of(2026, 10, 15);
        givenItem(1L, "Flour", "kg");
        when(transactions.dailyConsumed(BUSINESS, 1L, from, TO)).thenReturn(List.of(
                new DailyConsumption(LocalDate.of(2026, 10, 20), new BigDecimal("7"))));

        List<ConsumptionPoint> series = service.consumption(EMAIL, new Selection(from, TO, 1L, ConsumptionGrouping.MONTH)).series();

        assertThat(series).containsExactly(
                point("2026-10-15", "2026-10-31", "7"),
                point("2026-11-01", "2026-11-14", "0"));
    }

    // ------------------------------------------------------------------

    private void current(ItemConsumptionTotal... totals) {
        when(transactions.sumConsumedByItem(BUSINESS, null, FROM, TO)).thenReturn(List.of(totals));
    }

    private void previous(ItemConsumptionTotal... totals) {
        when(transactions.sumConsumedByItem(BUSINESS, null, PREV_FROM, PREV_TO)).thenReturn(List.of(totals));
    }

    private void stock(ItemAverageStock... averages) {
        when(transactions.averageOnHand(BUSINESS, null, FROM, TO)).thenReturn(List.of(averages));
    }

    private static ItemAverageStock average(Long itemId, String quantity) {
        return new ItemAverageStock(itemId, new BigDecimal(quantity));
    }

    private void givenItem(Long id, String name, String unit) {
        Inventory item = new Inventory();
        item.setId(id);
        item.setName(name);
        item.setUnit(unit);
        item.setBusinessId(BUSINESS);
        when(inventory.findByIdAndBusinessId(id, BUSINESS)).thenReturn(Optional.of(item));
    }

    private static ItemConsumptionTotal total(Long id, String name, String unit, String quantity) {
        return new ItemConsumptionTotal(id, name, unit, new BigDecimal(quantity));
    }

    private static ConsumptionPoint point(String start, String end, String quantity) {
        return new ConsumptionPoint(LocalDate.parse(start), LocalDate.parse(end), new BigDecimal(quantity));
    }

    private static void assertStatus(Runnable call, HttpStatus status) {
        assertThatThrownBy(call::run)
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(status));
    }
}
