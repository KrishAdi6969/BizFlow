package com.bizflow.bizflow.service.audit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class AuditPdfFieldExtractorTest {

    @Test
    void extractsLabelledFields() {
        var fields = AuditPdfFieldExtractor.extract("""
                ACME Ltd - Internal audit
                Report title: Q3 Stock Audit
                Audit date: 30/09/2026
                Auditor: Jane Doe, KPMG
                Findings: Two pallets of flour were not recorded.
                Freezer log missing for 12 September.
                Total amount: $1,250.5
                Page 1 of 1
                """);

        assertThat(fields.title()).isEqualTo("Q3 Stock Audit");
        assertThat(fields.auditDate()).isEqualTo(LocalDate.of(2026, 9, 30));
        assertThat(fields.auditor()).isEqualTo("Jane Doe, KPMG");
        assertThat(fields.findings())
                .isEqualTo("Two pallets of flour were not recorded.\nFreezer log missing for 12 September.");
        assertThat(fields.amount()).isEqualByComparingTo("1250.50");
    }

    @Test
    void skipsFieldsTheFormDoesNotHave() {
        var fields = AuditPdfFieldExtractor.extract("""
                Reference No: IA-2026-0457
                Report title
                Department: Finance & Operations
                Audit date: 15/10/2026
                Audit period: 01/07/2026 to 30/09/2026
                Auditor: Priya Raman
                Risk rating: Medium
                Findings:
                1. Three supplier invoices were paid twice - see appendix.
                2. Stock count variance of 2.4% in the cold store.
                Recommendations: Enable duplicate invoice checks.
                Amount: $12,450.75
                Date of next audit: 15/04/2027
                """);

        assertThat(fields).isEqualTo(new AuditPdfFieldExtractor.Fields(null, LocalDate.of(2026, 10, 15),
                "Priya Raman",
                "1. Three supplier invoices were paid twice - see appendix.\n"
                        + "2. Stock count variance of 2.4% in the cold store.",
                new java.math.BigDecimal("12450.75")));
    }

    @Test
    void takesTheValueFromTheNextLineWhenTheLabelStandsAlone() {
        var fields = AuditPdfFieldExtractor.extract("""
                AUDITOR
                Deloitte
                DATE
                5 March 2026
                """);

        assertThat(fields.auditor()).isEqualTo("Deloitte");
        assertThat(fields.auditDate()).isEqualTo(LocalDate.of(2026, 3, 5));
    }

    @Test
    void ignoresLabelsInRunningTextAndLeavesMissingFieldsNull() {
        var fields = AuditPdfFieldExtractor.extract("""
                The auditor visited twice.
                Date of the next visit is to be confirmed.
                """);

        assertThat(fields).isEqualTo(new AuditPdfFieldExtractor.Fields(null, null, null, null, null));
        assertThat(AuditPdfFieldExtractor.extract(""))
                .isEqualTo(new AuditPdfFieldExtractor.Fields(null, null, null, null, null));
    }

    @Test
    void dropsValuesThatCannotBeSaved() {
        var fields = AuditPdfFieldExtractor.extract("""
                Audit date: 31/02/2026
                Amount: -40
                Auditor: %s
                """.formatted("x".repeat(150)));

        assertThat(fields.auditDate()).isNull();
        assertThat(fields.amount()).isNull();
        assertThat(fields.auditor()).hasSize(100);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "30/09/2026|2026-09-30", "2026-09-30|2026-09-30", "30.09.2026|2026-09-30",
            "30 Sep 2026|2026-09-30", "September 30, 2026|2026-09-30", "30th September 2026|2026-09-30"})
    void parsesCommonDateFormats(String printed, LocalDate expected) {
        assertThat(AuditPdfFieldExtractor.extract("Audit date: " + printed).auditDate()).isEqualTo(expected);
    }
}
