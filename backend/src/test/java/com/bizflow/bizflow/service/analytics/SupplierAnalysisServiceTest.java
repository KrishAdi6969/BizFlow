package com.bizflow.bizflow.service.analytics;

import com.bizflow.bizflow.entity.Inventory;
import com.bizflow.bizflow.entity.StockTransaction;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.InventoryRepository;
import com.bizflow.bizflow.repository.StockTransactionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SupplierAnalysisServiceTest {
    private static final LocalDate START = LocalDate.of(2026, 8, 1);
    private static final LocalDate END = LocalDate.of(2026, 11, 30);
    private final AuthRepository auth = mock(AuthRepository.class);
    private final InventoryRepository inventory = mock(InventoryRepository.class);
    private final StockTransactionRepository transactions = mock(StockTransactionRepository.class);
    private final SupplierAnalysisService service = new SupplierAnalysisService(auth, inventory, transactions);

    @Test
    void comparesLatestPricesAndWeightedMonthlyPricesForOneItem() {
        var item = new Inventory();
        item.setName("Flour");
        item.setUnit("kg");
        when(auth.findBusinessIdByUserEmail("manager")).thenReturn(7L);
        when(inventory.findByIdAndBusinessId(20L, 7L)).thenReturn(Optional.of(item));
        when(transactions.findSupplierReceipts(7L, 20L, START, END)).thenReturn(List.of(
                receipt("Supplier A", "2026-11-05", "5", null),
                receipt("Supplier B", "2026-11-01", "10", "4.00"),
                receipt("Supplier A", "2026-10-23", "30", "3.00"),
                receipt(" Supplier A ", "2026-10-08", "10", "2.00"),
                receipt("Supplier A", "2026-08-08", "10", "2.25"),
                receipt(" ", "2026-08-07", "10", "2.00")));

        var result = service.compare("manager", 20L, START, END);

        assertThat(result.itemName()).isEqualTo("Flour");
        assertThat(result.suppliers()).extracting(supplier -> supplier.name())
                .containsExactly("Supplier A", "Supplier B");
        var supplier = result.suppliers().getFirst();
        assertThat(supplier.latestUnitCost()).isEqualByComparingTo("3.00");
        assertThat(supplier.latestReceiptDate()).isEqualTo(LocalDate.of(2026, 11, 5));
        assertThat(supplier.quantityReceived()).isEqualByComparingTo("55");
        assertThat(supplier.priceTrend()).extracting(point -> point.monthStart())
                .containsExactly(LocalDate.of(2026, 8, 1), LocalDate.of(2026, 10, 1));
        assertThat(supplier.priceTrend().get(1).weightedUnitCost()).isEqualByComparingTo("2.75");
        assertThat(supplier.dailyPriceTrend()).extracting(point -> point.date())
                .containsExactly(LocalDate.of(2026, 8, 8), LocalDate.of(2026, 10, 8), LocalDate.of(2026, 10, 23));
        assertThat(supplier.dailyPriceTrend().get(1).weightedUnitCost()).isEqualByComparingTo("2.00");
    }

    @Test
    void rejectsAnItemOutsideTheUsersBusinessBeforeLoadingReceipts() {
        when(auth.findBusinessIdByUserEmail("manager")).thenReturn(7L);
        when(inventory.findByIdAndBusinessId(20L, 7L)).thenReturn(Optional.empty());

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.compare("manager", 20L, START, END))
                .satisfies(error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verifyNoInteractions(transactions);
    }

    private static StockTransaction receipt(String supplier, String date, String quantity, String price) {
        var receipt = new StockTransaction();
        receipt.setSupplier(supplier);
        receipt.setTransactionDate(LocalDate.parse(date));
        receipt.setQuantityChange(new BigDecimal(quantity));
        receipt.setUnitCost(price == null ? null : new BigDecimal(price));
        return receipt;
    }
}
