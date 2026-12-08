package com.bizflow.bizflow.service.analytics;

import com.bizflow.bizflow.dto.ItemForecast;
import com.bizflow.bizflow.dto.ItemUsageStats;
import com.bizflow.bizflow.entity.Inventory;
import com.bizflow.bizflow.enums.ForecastStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class InventoryForecasterTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 29);
    private static final int HORIZON = 14;

    private static Inventory item(long id, String name, String onHand, String minLevel) {
        Inventory item = new Inventory();
        item.setId(id);
        item.setName(name);
        item.setUnit("kg");
        item.setSku("1");
        item.setQuantity(new BigDecimal(onHand));
        item.setMinLevel(new BigDecimal(minLevel));
        return item;
    }

    private static ItemUsageStats usage(long id, String consumed, long removals, LocalDate firstMovement) {
        return new ItemUsageStats(id, new BigDecimal(consumed), removals, firstMovement);
    }

    @Test
    void estimatesTheDepletionDateFromAverageDailyUsage() {
        // 90 kg used over the full 90-day window = 1 kg/day; 10 kg left lasts 10 days
        ItemForecast f = InventoryForecaster.forecast(item(1, "Flour", "10", "5"),
                usage(1, "90", 12, LocalDate.of(2026, 1, 1)), TODAY, HORIZON);

        assertThat(f.historyDays()).isEqualTo(90);
        assertThat(f.dailyUsage()).isEqualByComparingTo("1.00");
        assertThat(f.daysLeft()).isEqualByComparingTo("10.0");
        assertThat(f.depletionDate()).isEqualTo(LocalDate.of(2026, 12, 9));
        assertThat(f.status()).isEqualTo(ForecastStatus.RUNS_OUT_SOON);
        assertThat(f.atRisk()).isTrue();
        // 14 days × 1 kg + 5 kg minimum − 10 kg on hand
        assertThat(f.suggestedReorder()).isEqualByComparingTo("9");
    }

    @Test
    void averagesOnlyOverTheDaysSinceTheFirstRecordedMovement() {
        // History started 10 days ago: 30 kg / 10 days = 3 kg/day
        ItemForecast f = InventoryForecaster.forecast(item(1, "Flour", "30", "0"),
                usage(1, "30", 3, TODAY.minusDays(9)), TODAY, HORIZON);

        assertThat(f.historyDays()).isEqualTo(10);
        assertThat(f.dailyUsage()).isEqualByComparingTo("3.00");
        assertThat(f.daysLeft()).isEqualByComparingTo("10.0");
    }

    @Test
    void itemsLastingBeyondTheWarningPeriodAreNotAtRisk() {
        ItemForecast f = InventoryForecaster.forecast(item(1, "Salt", "100", "5"),
                usage(1, "90", 5, LocalDate.of(2026, 1, 1)), TODAY, HORIZON);

        assertThat(f.status()).isEqualTo(ForecastStatus.OK);
        assertThat(f.daysLeft()).isEqualByComparingTo("100.0");
        assertThat(f.atRisk()).isFalse();
        assertThat(f.suggestedReorder()).isNull();
    }

    @Test
    void theWarningPeriodDecidesWhatIsHighlighted() {
        Inventory salt = item(1, "Salt", "20", "0");
        ItemUsageStats oneKgADay = usage(1, "90", 5, LocalDate.of(2026, 1, 1));

        assertThat(InventoryForecaster.forecast(salt, oneKgADay, TODAY, 14).atRisk()).isFalse();
        assertThat(InventoryForecaster.forecast(salt, oneKgADay, TODAY, 30).atRisk()).isTrue();
    }

    @Test
    void tooShortAHistoryIsInsufficientData() {
        ItemForecast f = InventoryForecaster.forecast(item(1, "Flour", "10", "0"),
                usage(1, "30", 5, TODAY.minusDays(5)), TODAY, HORIZON);

        assertThat(f.status()).isEqualTo(ForecastStatus.INSUFFICIENT_DATA);
        assertThat(f.dailyUsage()).isNull();
        assertThat(f.depletionDate()).isNull();
        assertThat(f.atRisk()).isFalse();
    }

    @Test
    void tooFewRemovalsIsInsufficientData() {
        ItemForecast f = InventoryForecaster.forecast(item(1, "Flour", "10", "0"),
                usage(1, "30", 2, LocalDate.of(2026, 1, 1)), TODAY, HORIZON);

        assertThat(f.status()).isEqualTo(ForecastStatus.INSUFFICIENT_DATA);
    }

    @Test
    void anItemWithNoMovementsIsInsufficientData() {
        ItemForecast f = InventoryForecaster.forecast(item(1, "Flour", "10", "0"), null, TODAY, HORIZON);

        assertThat(f.status()).isEqualTo(ForecastStatus.INSUFFICIENT_DATA);
        assertThat(f.historyDays()).isZero();
    }

    @Test
    void enoughHistoryWithoutUseIsNotExpectedToRunOut() {
        ItemForecast f = InventoryForecaster.forecast(item(1, "Vanilla", "4", "1"),
                usage(1, "0", 0, LocalDate.of(2026, 1, 1)), TODAY, HORIZON);

        assertThat(f.status()).isEqualTo(ForecastStatus.NOT_USED);
        assertThat(f.dailyUsage()).isEqualByComparingTo("0");
        assertThat(f.depletionDate()).isNull();
        assertThat(f.atRisk()).isFalse();
    }

    @Test
    void outOfStockIsAtRiskEvenWithoutHistory() {
        ItemForecast f = InventoryForecaster.forecast(item(1, "Yeast", "0", "3"), null, TODAY, HORIZON);

        assertThat(f.status()).isEqualTo(ForecastStatus.OUT_OF_STOCK);
        assertThat(f.depletionDate()).isEqualTo(TODAY);
        assertThat(f.atRisk()).isTrue();
        assertThat(f.suggestedReorder()).isEqualByComparingTo("3");
    }

    @Test
    void listsTheMostUrgentFirst() {
        LocalDate longAgo = LocalDate.of(2026, 1, 1);
        List<ItemForecast> items = InventoryForecaster.forecast(
                List.of(item(1, "Salt", "100", "0"), item(2, "Sugar", "5", "0"), item(3, "Yeast", "0", "0"),
                        item(4, "Flour", "3", "0"), item(5, "Cocoa", "9", "0"), item(6, "Vanilla", "2", "0")),
                Map.of(1L, usage(1, "90", 5, longAgo), 2L, usage(2, "90", 5, longAgo),
                        4L, usage(4, "90", 5, longAgo), 6L, usage(6, "0", 0, longAgo)),
                TODAY, HORIZON);

        assertThat(items).extracting(ItemForecast::name)
                .containsExactly("Yeast", "Flour", "Sugar", "Salt", "Vanilla", "Cocoa");
    }
}
