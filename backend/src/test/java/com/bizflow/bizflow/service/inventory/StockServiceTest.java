package com.bizflow.bizflow.service.inventory;

import com.bizflow.bizflow.dto.StockHistoryFilter;
import com.bizflow.bizflow.dto.AdjustStockRequest;
import com.bizflow.bizflow.dto.ReceiveStockRequest;
import com.bizflow.bizflow.dto.RemoveStockRequest;
import com.bizflow.bizflow.dto.StockHistoryEntry;
import com.bizflow.bizflow.entity.Inventory;
import com.bizflow.bizflow.entity.StockTransaction;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.enums.AdjustmentReason;
import com.bizflow.bizflow.enums.RemovalReason;
import com.bizflow.bizflow.enums.StockTransactionType;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.InventoryRepository;
import com.bizflow.bizflow.repository.StockTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StockServiceTest {
    private static final String EMAIL = "manager@example.com";
    private static final long BUSINESS_ID = 7L;
    private static final long USER_ID = 3L;
    private static final long ITEM_ID = 42L;
    private static final LocalDate RECEIVED_ON = LocalDate.of(2026, 10, 6);
    private static final Instant CREATED_AT = Instant.parse("2026-10-06T14:00:00Z");

    @Mock InventoryRepository inventoryRepository;
    @Mock StockTransactionRepository transactionRepository;
    @Mock AuthRepository authRepository;
    @Mock InventoryAlertNotifier alertNotifier;
    private StockService service;

    @BeforeEach
    void setUp() {
        service = new StockService(inventoryRepository, transactionRepository, authRepository, alertNotifier);
    }

    @Test
    void receivingStockAddsTheQuantityAndRecordsTheDateAndUser() {
        givenActiveMember();
        Inventory flour = item("3");
        when(inventoryRepository.findForUpdate(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.of(flour));
        when(transactionRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            StockTransaction saved = invocation.getArgument(0);
            saved.setId(100L);
            saved.setCreatedAt(Timestamp.from(CREATED_AT));
            return saved;
        });

        var response = service.receive(EMAIL, ITEM_ID,
                new ReceiveStockRequest(new BigDecimal("20"), " Supplier A ", RECEIVED_ON, new BigDecimal("2.5")));

        assertThat(flour.getQuantity()).isEqualByComparingTo("23");

        ArgumentCaptor<StockTransaction> captor = ArgumentCaptor.forClass(StockTransaction.class);
        verify(transactionRepository).saveAndFlush(captor.capture());
        StockTransaction recorded = captor.getValue();
        assertThat(recorded.getBusinessId()).isEqualTo(BUSINESS_ID);
        assertThat(recorded.getItem()).isSameAs(flour);
        assertThat(recorded.getUserId()).isEqualTo(USER_ID);
        assertThat(recorded.getType()).isEqualTo(StockTransactionType.RECEIVE);
        assertThat(recorded.getQuantityChange()).isEqualByComparingTo("20");
        assertThat(recorded.getQuantityBefore()).isEqualByComparingTo("3");
        assertThat(recorded.getQuantityAfter()).isEqualByComparingTo("23");
        assertThat(recorded.getSupplier()).isEqualTo("Supplier A");
        assertThat(recorded.getUnitCost()).isEqualTo(new BigDecimal("2.50"));
        assertThat(recorded.getTransactionDate()).isEqualTo(RECEIVED_ON);

        assertThat(response.id()).isEqualTo(100L);
        assertThat(response.itemId()).isEqualTo(ITEM_ID);
        assertThat(response.itemName()).isEqualTo("Flour");
        assertThat(response.unit()).isEqualTo("kg");
        assertThat(response.type()).isEqualTo(StockTransactionType.RECEIVE);
        assertThat(response.quantityAfter()).isEqualByComparingTo("23");
        assertThat(response.userId()).isEqualTo(USER_ID);
        assertThat(response.createdAt()).isEqualTo(CREATED_AT);
    }

    @Test
    void blankSupplierIsStoredAsNull() {
        givenActiveMember();
        when(inventoryRepository.findForUpdate(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.of(item("0")));
        when(transactionRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.receive(EMAIL, ITEM_ID,
                new ReceiveStockRequest(new BigDecimal("1"), "   ", RECEIVED_ON, new BigDecimal("1.00")));

        assertThat(response.supplier()).isNull();
    }

    @Test
    void itemOutsideTheUsersBusinessIsNotFoundAndNothingIsRecorded() {
        givenActiveMember();
        when(inventoryRepository.findForUpdate(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.receive(EMAIL, ITEM_ID, validRequest()))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(transactionRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsAQuantityOnHandTheDatabaseCannotStore() {
        givenActiveMember();
        Inventory item = item("999999999");
        when(inventoryRepository.findForUpdate(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.of(item));

        assertThatThrownBy(() -> service.receive(EMAIL, ITEM_ID, validRequest()))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThat(item.getQuantity()).isEqualByComparingTo("999999999");
        verify(transactionRepository, never()).saveAndFlush(any());
    }

    @Test
    void userWithoutABusinessIsForbidden() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(null);

        assertThatThrownBy(() -> service.receive(EMAIL, ITEM_ID, validRequest()))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
        verifyNoInteractions(inventoryRepository, transactionRepository);
    }

    @Test
    void missingPrincipalIsUnauthorized() {
        assertThatThrownBy(() -> service.receive(null, ITEM_ID, validRequest()))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        verifyNoInteractions(inventoryRepository, transactionRepository);
    }

    @Test
    void removingStockDeductsTheQuantityAndRecordsTheTransaction() {
        givenActiveMember();
        Inventory flour = item("10");
        when(inventoryRepository.findForUpdate(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.of(flour));
        when(transactionRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.remove(EMAIL, ITEM_ID,
                new RemoveStockRequest(new BigDecimal("4"), RemovalReason.USED, " Morning bake "));

        assertThat(flour.getQuantity()).isEqualByComparingTo("6");

        ArgumentCaptor<StockTransaction> captor = ArgumentCaptor.forClass(StockTransaction.class);
        verify(transactionRepository).saveAndFlush(captor.capture());
        StockTransaction recorded = captor.getValue();
        assertThat(recorded.getType()).isEqualTo(StockTransactionType.REMOVE);
        assertThat(recorded.getBusinessId()).isEqualTo(BUSINESS_ID);
        assertThat(recorded.getUserId()).isEqualTo(USER_ID);
        assertThat(recorded.getQuantityChange()).isEqualByComparingTo("-4");
        assertThat(recorded.getQuantityBefore()).isEqualByComparingTo("10");
        assertThat(recorded.getQuantityAfter()).isEqualByComparingTo("6");
        assertThat(recorded.getReason()).isEqualTo("USED");
        assertThat(recorded.getNote()).isEqualTo("Morning bake");
        assertThat(recorded.getTransactionDate()).isEqualTo(LocalDate.now());
        assertThat(recorded.getSupplier()).isNull();
        assertThat(recorded.getUnitCost()).isNull();

        assertThat(response.reason()).isEqualTo("USED");
        assertThat(response.quantityAfter()).isEqualByComparingTo("6");
    }

    @Test
    void removingAllAvailableStockLeavesZero() {
        givenActiveMember();
        Inventory flour = item("3");
        when(inventoryRepository.findForUpdate(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.of(flour));
        when(transactionRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.remove(EMAIL, ITEM_ID, new RemoveStockRequest(new BigDecimal("3"), RemovalReason.SOLD, null));

        assertThat(flour.getQuantity()).isEqualByComparingTo("0");
        assertThat(response.note()).isNull();
    }

    @Test
    void cannotRemoveMoreThanTheAvailableStock() {
        givenActiveMember();
        Inventory flour = item("3");
        when(inventoryRepository.findForUpdate(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.of(flour));

        assertThatThrownBy(() -> service.remove(EMAIL, ITEM_ID,
                new RemoveStockRequest(new BigDecimal("3.001"), RemovalReason.WASTED, null)))
                .isInstanceOfSatisfying(ResponseStatusException.class, ex -> {
                    assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(ex.getReason()).contains("available (3)");
                });
        assertThat(flour.getQuantity()).isEqualByComparingTo("3");
        verify(transactionRepository, never()).saveAndFlush(any());
    }

    @Test
    void removingStockFromAnotherBusinessesItemIsNotFound() {
        givenActiveMember();
        when(inventoryRepository.findForUpdate(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.remove(EMAIL, ITEM_ID,
                new RemoveStockRequest(BigDecimal.ONE, RemovalReason.USED, null)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(transactionRepository, never()).saveAndFlush(any());
    }

    @Test
    void adjustingStockSetsTheCountedQuantityAndRecordsPreviousAndNewQuantities() {
        givenActiveMember();
        Inventory oil = item("12");
        when(inventoryRepository.findForUpdate(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.of(oil));
        when(transactionRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.adjust(EMAIL, ITEM_ID,
                new AdjustStockRequest(new BigDecimal("11"), AdjustmentReason.COUNT_CORRECTION, " Shelf recount "));

        assertThat(oil.getQuantity()).isEqualByComparingTo("11");

        ArgumentCaptor<StockTransaction> captor = ArgumentCaptor.forClass(StockTransaction.class);
        verify(transactionRepository).saveAndFlush(captor.capture());
        StockTransaction recorded = captor.getValue();
        assertThat(recorded.getType()).isEqualTo(StockTransactionType.ADJUST);
        assertThat(recorded.getBusinessId()).isEqualTo(BUSINESS_ID);
        assertThat(recorded.getUserId()).isEqualTo(USER_ID);
        assertThat(recorded.getQuantityBefore()).isEqualByComparingTo("12");
        assertThat(recorded.getQuantityAfter()).isEqualByComparingTo("11");
        assertThat(recorded.getQuantityChange()).isEqualByComparingTo("-1");
        assertThat(recorded.getReason()).isEqualTo("COUNT_CORRECTION");
        assertThat(recorded.getNote()).isEqualTo("Shelf recount");
        assertThat(recorded.getTransactionDate()).isEqualTo(LocalDate.now());

        assertThat(response.quantityBefore()).isEqualByComparingTo("12");
        assertThat(response.quantityAfter()).isEqualByComparingTo("11");
        assertThat(response.reason()).isEqualTo("COUNT_CORRECTION");
    }

    @Test
    void adjustingUpwardsRecordsAPositiveChange() {
        givenActiveMember();
        Inventory oil = item("2");
        when(inventoryRepository.findForUpdate(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.of(oil));
        when(transactionRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.adjust(EMAIL, ITEM_ID,
                new AdjustStockRequest(new BigDecimal("5"), AdjustmentReason.FOUND, null));

        assertThat(oil.getQuantity()).isEqualByComparingTo("5");
        assertThat(response.quantityChange()).isEqualByComparingTo("3");
    }

    @Test
    void countedQuantityCanBeZero() {
        givenActiveMember();
        Inventory oil = item("4");
        when(inventoryRepository.findForUpdate(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.of(oil));
        when(transactionRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.adjust(EMAIL, ITEM_ID, new AdjustStockRequest(BigDecimal.ZERO, AdjustmentReason.EXPIRED, null));

        assertThat(oil.getQuantity()).isEqualByComparingTo("0");
    }

    @Test
    void countThatMatchesTheCurrentQuantityIsRejected() {
        givenActiveMember();
        Inventory oil = item("12");
        when(inventoryRepository.findForUpdate(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.of(oil));

        assertThatThrownBy(() -> service.adjust(EMAIL, ITEM_ID,
                new AdjustStockRequest(new BigDecimal("12.000"), AdjustmentReason.COUNT_CORRECTION, null)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(transactionRepository, never()).saveAndFlush(any());
    }

    @Test
    void otherReasonNeedsANote() {
        givenActiveMember();
        Inventory oil = item("12");
        when(inventoryRepository.findForUpdate(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.of(oil));

        assertThatThrownBy(() -> service.adjust(EMAIL, ITEM_ID,
                new AdjustStockRequest(new BigDecimal("10"), AdjustmentReason.OTHER, "  ")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThat(oil.getQuantity()).isEqualByComparingTo("12");
        verify(transactionRepository, never()).saveAndFlush(any());
    }

    @Test
    void adjustingAnotherBusinessesItemIsNotFound() {
        givenActiveMember();
        when(inventoryRepository.findForUpdate(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.adjust(EMAIL, ITEM_ID,
                new AdjustStockRequest(BigDecimal.ONE, AdjustmentReason.COUNT_CORRECTION, null)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(transactionRepository, never()).saveAndFlush(any());
    }

    @Test
    void itemHistoryIsReadFromTheUsersBusinessForTheRequestedPage() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        when(inventoryRepository.findByIdAndBusinessId(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.of(item("3")));
        List<StockHistoryEntry> entries = List.of(mock(StockHistoryEntry.class));
        when(transactionRepository.findHistory(BUSINESS_ID, ITEM_ID, StockTransactionType.REMOVE, PageRequest.of(1, 20)))
                .thenReturn(entries);

        assertThat(service.history(EMAIL, new StockHistoryFilter(ITEM_ID, StockTransactionType.REMOVE, 1, 20))).isSameAs(entries);
    }

    @Test
    void businessWideHistoryDoesNotNeedAnItem() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        when(transactionRepository.findHistory(BUSINESS_ID, null, null, PageRequest.of(0, 50))).thenReturn(List.of());

        assertThat(service.history(EMAIL, new StockHistoryFilter(null, null, 0, 50))).isEmpty();
        verifyNoInteractions(inventoryRepository);
    }

    @Test
    void historyOfAnotherBusinessesItemIsNotFound() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        when(inventoryRepository.findByIdAndBusinessId(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.history(EMAIL, new StockHistoryFilter(ITEM_ID, null, 0, 50)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verifyNoInteractions(transactionRepository);
    }

    @ParameterizedTest(name = "page={0}, size={1}")
    @CsvSource({"-1, 50", "0, 0", "0, 101"})
    void rejectsPagesOutsideTheAllowedRange(int page, int size) {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);

        assertThatThrownBy(() -> service.history(EMAIL, new StockHistoryFilter(null, null, page, size)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(transactionRepository);
    }

    @Test
    void historyNeedsABusinessMembership() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(null);

        assertThatThrownBy(() -> service.history(EMAIL, new StockHistoryFilter(null, null, 0, 50)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
        verifyNoInteractions(transactionRepository);
    }

    @Test
    void addingANewItemStartsItsHistoryWithTheOpeningQuantity() {
        givenActiveUser();
        Inventory rice = item("10");

        service.recordNewItem(EMAIL, rice);

        ArgumentCaptor<StockTransaction> captor = ArgumentCaptor.forClass(StockTransaction.class);
        verify(transactionRepository).saveAndFlush(captor.capture());
        StockTransaction opening = captor.getValue();
        assertThat(opening.getType()).isEqualTo(StockTransactionType.OPENING);
        assertThat(opening.getBusinessId()).isEqualTo(BUSINESS_ID);
        assertThat(opening.getUserId()).isEqualTo(USER_ID);
        assertThat(opening.getItem()).isSameAs(rice);
        assertThat(opening.getQuantityBefore()).isEqualByComparingTo("0");
        assertThat(opening.getQuantityChange()).isEqualByComparingTo("10");
        assertThat(opening.getQuantityAfter()).isEqualByComparingTo("10");
        assertThat(opening.getTransactionDate()).isEqualTo(LocalDate.now());
        assertThat(opening.getSupplier()).isNull();
        assertThat(opening.getUnitCost()).isNull();
        assertThat(opening.getReason()).isNull();
        assertThat(rice.getQuantity()).isEqualByComparingTo("10");
    }

    @Test
    void anItemAddedWithNoStockStillStartsItsHistory() {
        givenActiveUser();

        service.recordNewItem(EMAIL, item("0"));

        ArgumentCaptor<StockTransaction> captor = ArgumentCaptor.forClass(StockTransaction.class);
        verify(transactionRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getQuantityChange()).isEqualByComparingTo("0");
        assertThat(captor.getValue().getQuantityAfter()).isEqualByComparingTo("0");
    }

    private void givenActiveUser() {
        User user = new User();
        user.setId(USER_ID);
        when(authRepository.findUserByEmailAndEnabled(EMAIL, true)).thenReturn(Optional.of(user));
    }

    private void givenActiveMember() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        User user = new User();
        user.setId(USER_ID);
        when(authRepository.findUserByEmailAndEnabled(EMAIL, true)).thenReturn(Optional.of(user));
    }

    private Inventory item(String quantity) {
        Inventory item = new Inventory();
        item.setId(ITEM_ID);
        item.setBusinessId(BUSINESS_ID);
        item.setName("Flour");
        item.setUnit("kg");
        item.setQuantity(new BigDecimal(quantity));
        return item;
    }

    private ReceiveStockRequest validRequest() {
        return new ReceiveStockRequest(new BigDecimal("20"), "Supplier A", RECEIVED_ON, new BigDecimal("2.50"));
    }
}
