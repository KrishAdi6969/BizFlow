package com.bizflow.bizflow.service;

import com.bizflow.bizflow.service.audit.AuditReportService;
import com.bizflow.bizflow.dto.CreateManualAuditReportRequest;
import com.bizflow.bizflow.entity.Business;
import com.bizflow.bizflow.entity.Staff;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.BusinessRepository;
import com.bizflow.bizflow.repository.StaffRepository;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class AuditReportPersistenceTest {
    @Autowired AuditReportService reports;
    @Autowired AuthRepository users;
    @Autowired BusinessRepository businesses;
    @Autowired StaffRepository staff;
    @Autowired JdbcTemplate jdbc;

    @Test
    void savesOriginalPdfBytesAndListsReportsOnlyForTheirBusiness() throws IOException {
        Member owner = createMember();
        Member other = createMember();
        byte[] contents = createPdf();

        var saved = reports.upload(owner.email(), owner.businessId(),
                new MockMultipartFile("file", "audit_q4.pdf", "application/pdf", contents));

        assertThat(saved.filename()).isEqualTo("audit_q4.pdf");
        byte[] storedContents = jdbc.queryForObject("SELECT contents FROM audit_report_file WHERE report_id = ?",
                (rs, row) -> rs.getBytes(1), saved.id());
        assertThat(storedContents).isEqualTo(contents);
        assertThat(reports.list(owner.email(), owner.businessId())).containsExactly(saved);
        assertThat(reports.list(other.email(), other.businessId())).isEmpty();
        assertThatThrownBy(() -> reports.list(other.email(), owner.businessId()))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void savesFieldsExtractedFromThePdfText() throws IOException {
        Member owner = createMember();
        byte[] contents = createPdf("Report title: Q3 Stock Audit", "Audit date: 30/09/2026", "Auditor: Jane Doe",
                "Findings: Two pallets not recorded.", "Amount: 1,250.00");

        var saved = reports.upload(owner.email(), owner.businessId(),
                new MockMultipartFile("file", "scan_0042.pdf", "application/pdf", contents));

        assertThat(saved.source()).isEqualTo("pdf");
        assertThat(saved.title()).isEqualTo("Q3 Stock Audit");
        assertThat(saved.auditDate()).isEqualTo(LocalDate.of(2026, 9, 30));
        assertThat(saved.auditor()).isEqualTo("Jane Doe");
        assertThat(saved.findings()).isEqualTo("Two pallets not recorded.");
        assertThat(saved.amount()).isEqualByComparingTo("1250.00");
        assertThat(reports.list(owner.email(), owner.businessId())).containsExactly(saved);
    }

    @Test
    void keepsFilenameAsTitleWhenThePdfHasNoFields() throws IOException {
        Member owner = createMember();

        var saved = reports.upload(owner.email(), owner.businessId(),
                new MockMultipartFile("file", "audit_q4.pdf", "application/pdf", createPdf()));

        assertThat(saved.title()).isEqualTo("audit_q4");
        assertThat(saved.auditDate()).isNull();
        assertThat(saved.auditor()).isNull();
        assertThat(saved.findings()).isNull();
        assertThat(saved.amount()).isNull();
    }

    @Test
    void rejectsInvalidContentsEvenWithPdfNameAndContentType() {
        Member owner = createMember();
        var invalidFile = new MockMultipartFile("file", "invalid.pdf", "application/pdf",
                "plain text".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> reports.upload(owner.email(), owner.businessId(), invalidFile))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThat(reports.list(owner.email(), owner.businessId())).isEmpty();
    }

    @Test
    void savesManualReportsAlongsidePdfsAndListsOnlyOwnBusinessNewestFirst() throws IOException {
        Member owner = createMember();
        Member other = createMember();
        var pdf = reports.upload(owner.email(), owner.businessId(),
                new MockMultipartFile("file", "audit_q1.pdf", "application/pdf", createPdf()));
        var first = reports.createManual(owner.email(), owner.businessId(), new CreateManualAuditReportRequest(
                "Q2 audit", LocalDate.of(2026, 6, 30), "KPMG", "All good", new BigDecimal("1500.5")));
        var second = reports.createManual(owner.email(), owner.businessId(), new CreateManualAuditReportRequest(
                "Q3 audit", LocalDate.of(2026, 9, 30), "Deloitte", null, null));
        reports.createManual(other.email(), other.businessId(), new CreateManualAuditReportRequest(
                "Other business", LocalDate.of(2026, 9, 1), "EY", null, null));

        assertThat(first.source()).isEqualTo("manual");
        assertThat(first.filename()).isNull();
        assertThat(first.amount()).isEqualByComparingTo("1500.50");
        assertThat(reports.list(owner.email(), owner.businessId())).containsExactly(second, first, pdf);
    }

    @Test
    void deletesOwnReportButNotAnotherBusinessesReport() throws IOException {
        Member owner = createMember();
        Member other = createMember();
        var manual = reports.createManual(owner.email(), owner.businessId(), new CreateManualAuditReportRequest(
                "Q3 audit", LocalDate.of(2026, 9, 30), "KPMG", null, null));
        var pdf = reports.upload(owner.email(), owner.businessId(),
                new MockMultipartFile("file", "audit_q4.pdf", "application/pdf", createPdf()));

        assertThatThrownBy(() -> reports.delete(other.email(), other.businessId(), manual.id()))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        assertThat(reports.list(owner.email(), owner.businessId())).hasSize(2);

        reports.delete(owner.email(), owner.businessId(), manual.id());
        reports.delete(owner.email(), owner.businessId(), pdf.id());
        assertThat(reports.list(owner.email(), owner.businessId())).isEmpty();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_report_file WHERE report_id = ?",
                Integer.class, pdf.id())).isZero();
        assertThatThrownBy(() -> reports.delete(owner.email(), owner.businessId(), manual.id()))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    private Member createMember() {
        User user = new User();
        user.setEmail("audit-" + UUID.randomUUID() + "@example.com");
        user.setPassword("unused-test-password");
        user.setEnabled(true);
        user.setAccountLocked(false);
        user = users.saveAndFlush(user);
        Business business = businesses.saveAndFlush(Business.builder().name("Audit integration test").build());
        Staff member = Staff.builder().firstName("Test").lastName("User").userId(user.getId()).build();
        member.setBusinessId(business.getId());
        staff.saveAndFlush(member);
        return new Member(user.getEmail(), business.getId());
    }

    private byte[] createPdf(String... lines) throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            if (lines.length > 0) {
                try (PDPageContentStream text = new PDPageContentStream(document, page)) {
                    text.beginText();
                    text.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    text.setLeading(16);
                    text.newLineAtOffset(72, 700);
                    for (String line : lines) {
                        text.showText(line);
                        text.newLine();
                    }
                    text.endText();
                }
            }
            document.save(output);
            return output.toByteArray();
        }
    }

    private record Member(String email, long businessId) {
    }
}
