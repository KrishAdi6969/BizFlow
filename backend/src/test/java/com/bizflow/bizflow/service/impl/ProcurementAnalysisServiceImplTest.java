package com.bizflow.bizflow.service.impl;

import com.bizflow.bizflow.dto.ProcurementPurchase;
import com.bizflow.bizflow.dto.ProcurementSpendingResponse;
import com.bizflow.bizflow.dto.ProcurementSpendingResponse.Breakdown;
import com.bizflow.bizflow.dto.ProcurementSpendingResponse.Bucket;
import com.bizflow.bizflow.enums.SpendingGroupBy;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.StockTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProcurementAnalysisServiceImplTest {
    private static final String EMAIL = "manager@example.com";
    private static final long BUSINESS_ID = 7L;
    // November 2026: 30 days, so the previous period is Oct 2 – Oct 31. Nov 1 is a Sunday.
    private static final LocalDate START = LocalDate.of(2026, 11, 1);
    private static final LocalDate END = LocalDate.of(2026, 11, 30);
    private static final LocalDate PREVIOUS_START = LocalDate.of(2026, 10, 2);
    private static final LocalDate PREVIOUS_END = LocalDate.of(2026, 10, 31);

    @Mock StockTransactionRepository transactionRepository;
    @Mock AuthRepository authRepository;
    private ProcurementAnalysisServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ProcurementAnalysisServiceImpl(transactionRepository, authRepository);
    }

    private void givenPurchases(ProcurementPurchase... purchases) {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        when(transactionRepository.findPurchases(BUSINESS_ID, PREVIOUS_START, END)).thenReturn(List.of(purchases));
    }

    private static ProcurementPurchase purchase(int month, int day, String supplier, String category, String amount) {
        return new ProcurementPurchase(LocalDate.of(2026, month, day), supplier, category, new BigDecimal(amount));
    }

    private void givenSamplePurchases() {
        givenPurchases(
                purchase(10, 5, "Supplier A", "Produce", "50"),     // previous period
                purchase(11, 3, "Supplier A", "Produce", "100"),
                purchase(11, 4, "Supplier B", "Dairy", "200"),
                purchase(11, 17, null, "  ", "25.5"));
    }

    @Test
    void totalsThePeriodAndComparesWithThePreviousEqualLengthPeriod() {
        givenSamplePurchases();

        ProcurementSpendingResponse response = service.spending(EMAIL, START, END, SpendingGroupBy.MONTH);

        assertThat(response.start()).isEqualTo(START);
        assertThat(response.end()).isEqualTo(END);
        assertThat(response.previousStart()).isEqualTo(PREVIOUS_START);
        assertThat(response.previousEnd()).isEqualTo(PREVIOUS_END);
        assertThat(response.groupBy()).isEqualTo(SpendingGroupBy.MONTH);
        assertThat(response.total()).isEqualByComparingTo("325.50");
        assertThat(response.previousTotal()).isEqualByComparingTo("50.00");
        assertThat(response.changePercent()).isEqualByComparingTo("551.0");
        assertThat(response.purchaseCount()).isEqualTo(3);
        verify(transactionRepository).findPurchases(BUSINESS_ID, PREVIOUS_START, END);
    }

    @Test
    void breaksDownBySupplierHighestFirstWithShareAndChange() {
        givenSamplePurchases();

        List<Breakdown> suppliers = service.spending(EMAIL, START, END, SpendingGroupBy.MONTH).suppliers();

        assertThat(suppliers).extracting(Breakdown::name)
                .containsExactly("Supplier B", "Supplier A", ProcurementAnalysisServiceImpl.UNKNOWN_SUPPLIER);
        assertThat(suppliers.get(0).total()).isEqualByComparingTo("200.00");
        assertThat(suppliers.get(0).share()).isEqualByComparingTo("0.6144");
        assertThat(suppliers.get(0).changePercent()).isNull(); // nothing bought from B last period
        assertThat(suppliers.get(1).previousTotal()).isEqualByComparingTo("50.00");
        assertThat(suppliers.get(1).changePercent()).isEqualByComparingTo("100.0");
        assertThat(suppliers.get(2).total()).isEqualByComparingTo("25.50");
    }

    @Test
    void breaksDownByCategoryAndGroupsBlankCategoriesAsUncategorized() {
        givenSamplePurchases();

        List<Breakdown> categories = service.spending(EMAIL, START, END, SpendingGroupBy.MONTH).categories();

        assertThat(categories).extracting(Breakdown::name)
                .containsExactly("Dairy", "Produce", ProcurementAnalysisServiceImpl.UNCATEGORIZED);
        assertThat(categories.get(1).changePercent()).isEqualByComparingTo("100.0");
        assertThat(categories.stream().map(Breakdown::share).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isCloseTo(BigDecimal.ONE, within(new BigDecimal("0.001")));
    }

    @Test
    void groupsByDayWithEveryDayIncluded() {
        givenSamplePurchases();

        List<Bucket> series = service.spending(EMAIL, START, END, SpendingGroupBy.DAY).series();

        assertThat(series).hasSize(30);
        assertThat(series.get(0)).isEqualTo(new Bucket(START, new BigDecimal("0.00")));
        assertThat(series.get(2).periodStart()).isEqualTo(LocalDate.of(2026, 11, 3));
        assertThat(series.get(2).total()).isEqualByComparingTo("100");
        assertThat(series.get(3).total()).isEqualByComparingTo("200");
        assertThat(series.get(16).total()).isEqualByComparingTo("25.5");
    }

    @Test
    void groupsByWeekStartingOnMonday() {
        givenSamplePurchases();

        List<Bucket> series = service.spending(EMAIL, START, END, SpendingGroupBy.WEEK).series();

        assertThat(series).extracting(Bucket::periodStart).containsExactly(
                LocalDate.of(2026, 10, 26), LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 9),
                LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 23), LocalDate.of(2026, 11, 30));
        // The Oct 26 week only covers Nov 1 of this range, so last period's Oct purchase is not in it
        assertThat(series).extracting(Bucket::total).usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("0"), new BigDecimal("300"), new BigDecimal("0"),
                        new BigDecimal("25.5"), new BigDecimal("0"), new BigDecimal("0"));
    }

    @Test
    void groupsByMonthFromTheFirstOfEachMonth() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        LocalDate start = LocalDate.of(2026, 9, 15);
        when(transactionRepository.findPurchases(eq(BUSINESS_ID), any(), eq(END))).thenReturn(List.of(
                purchase(9, 20, "Supplier A", "Produce", "10"),
                purchase(11, 2, "Supplier A", "Produce", "5")));

        List<Bucket> series = service.spending(EMAIL, start, END, SpendingGroupBy.MONTH).series();

        assertThat(series).extracting(Bucket::periodStart).containsExactly(
                LocalDate.of(2026, 9, 1), LocalDate.of(2026, 10, 1), LocalDate.of(2026, 11, 1));
        assertThat(series).extracting(Bucket::total).usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("10"), new BigDecimal("0"), new BigDecimal("5"));
    }

    @Test
    void noSpendingReturnsZerosWithoutAChangePercent() {
        givenPurchases();

        ProcurementSpendingResponse response = service.spending(EMAIL, START, END, SpendingGroupBy.MONTH);

        assertThat(response.total()).isEqualByComparingTo("0");
        assertThat(response.previousTotal()).isEqualByComparingTo("0");
        assertThat(response.changePercent()).isNull();
        assertThat(response.purchaseCount()).isZero();
        assertThat(response.suppliers()).isEmpty();
        assertThat(response.categories()).isEmpty();
        assertThat(response.series()).hasSize(1);
    }

    @Test
    void aSingleDayRangeIsComparedWithTheDayBefore() {
        LocalDate day = LocalDate.of(2026, 11, 3);
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        when(transactionRepository.findPurchases(BUSINESS_ID, day.minusDays(1), day)).thenReturn(List.of(
                purchase(11, 2, "Supplier A", "Produce", "80"),
                purchase(11, 3, "Supplier A", "Produce", "60")));

        ProcurementSpendingResponse response = service.spending(EMAIL, day, day, SpendingGroupBy.DAY);

        assertThat(response.previousStart()).isEqualTo(day.minusDays(1));
        assertThat(response.previousEnd()).isEqualTo(day.minusDays(1));
        assertThat(response.changePercent()).isEqualByComparingTo("-25.0");
    }

    @Test
    void rejectsAStartDateAfterTheEndDate() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);

        assertThatThrownBy(() -> service.spending(EMAIL, END, START, SpendingGroupBy.DAY))
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> {
                    assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(e.getReason()).isEqualTo("Start date must be on or before the end date.");
                });
        verifyNoInteractions(transactionRepository);
    }

    @Test
    void rejectsARangeLongerThanTheLimit() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        LocalDate tooEarly = END.minusDays(ProcurementAnalysisServiceImpl.MAX_RANGE_DAYS);

        assertThatThrownBy(() -> service.spending(EMAIL, tooEarly, END, SpendingGroupBy.MONTH))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(transactionRepository);
    }

    @Test
    void acceptsARangeExactlyAtTheLimit() {
        LocalDate start = END.minusDays(ProcurementAnalysisServiceImpl.MAX_RANGE_DAYS - 1L);
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        when(transactionRepository.findPurchases(eq(BUSINESS_ID), any(), eq(END))).thenReturn(List.of());

        assertThat(service.spending(EMAIL, start, END, SpendingGroupBy.DAY).series())
                .hasSize(ProcurementAnalysisServiceImpl.MAX_RANGE_DAYS);
    }

    @Test
    void requiresASignedInUser() {
        assertThatThrownBy(() -> service.spending(null, START, END, SpendingGroupBy.MONTH))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        verifyNoInteractions(authRepository, transactionRepository);
    }

    @Test
    void requiresABusinessMembership() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(null);

        assertThatThrownBy(() -> service.spending(EMAIL, START, END, SpendingGroupBy.MONTH))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
        verifyNoInteractions(transactionRepository);
    }
}
