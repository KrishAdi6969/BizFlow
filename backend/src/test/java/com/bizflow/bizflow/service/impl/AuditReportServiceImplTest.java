package com.bizflow.bizflow.service.impl;

import com.bizflow.bizflow.dto.CreateManualAuditReportRequest;
import com.bizflow.bizflow.repository.AuditReportRepository;
import com.bizflow.bizflow.repository.AuthRepository;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditReportServiceImplTest {
    private static final String EMAIL = "member@example.com";
    private static final long BUSINESS_ID = 7L;
    private static final long USER_ID = 4L;
    @Mock AuthRepository auth;
    @Mock AuditReportRepository reports;
    @InjectMocks AuditReportServiceImpl service;

    @Test
    void uploadsARealPdfAndPreservesItsOriginalBytes() throws IOException {
        stubMember();
        byte[] bytes = createPdf(true);

        var saved = service.upload(EMAIL, BUSINESS_ID, new MockMultipartFile("file", "folder/quarterly/report.PDF", "application/pdf", bytes));

        assertThat(saved.source()).isEqualTo("pdf");
        assertThat(saved.filename()).isEqualTo("report.PDF");
        assertThat(saved.title()).isEqualTo("report");
        verify(reports).insert(saved, BUSINESS_ID, USER_ID, bytes);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"notes.txt", ".pdf", " / .pdf"})
    void rejectsInvalidFilenames(String filename) {
        stubMember();
        MultipartFile file = mock(MultipartFile.class);
        when(file.getOriginalFilename()).thenReturn(filename);

        assertStatus(HttpStatus.BAD_REQUEST, () -> service.upload(EMAIL, BUSINESS_ID, file));
        verifyNoInteractions(reports);
    }

    @Test
    void rejectsEmptyMislabeledAndPagelessFiles() throws IOException {
        stubMember();
        assertBadPdf(new byte[0]);
        assertBadPdf("plain text".getBytes(StandardCharsets.UTF_8));
        assertBadPdf(createPdf(false));
        verifyNoInteractions(reports);
    }

    @Test
    void reportsAnUploadReadFailure() throws IOException {
        stubMember();
        MultipartFile file = mock(MultipartFile.class);
        when(file.getOriginalFilename()).thenReturn("report.pdf");
        when(file.getBytes()).thenThrow(new IOException("File unreadable"));

        assertStatus(HttpStatus.INTERNAL_SERVER_ERROR, () -> service.upload(EMAIL, BUSINESS_ID, file));
        verifyNoInteractions(reports);
    }

    @Test
    void createsManualReportsWithOptionalAmount() {
        stubMember();
        LocalDate date = LocalDate.of(2026, 4, 1);
        var saved = service.createManual(EMAIL, BUSINESS_ID,
                new CreateManualAuditReportRequest("Annual audit", date, "Alex", null, BigDecimal.TEN));
        var withoutAmount = service.createManual(EMAIL, BUSINESS_ID,
                new CreateManualAuditReportRequest("Quarterly audit", date, "Alex", null, null));

        assertThat(saved.source()).isEqualTo("manual");
        assertThat(saved.filename()).isNull();
        assertThat(saved.amount()).isEqualTo(new BigDecimal("10.00"));
        assertThat(withoutAmount.amount()).isNull();
        verify(reports).insert(saved, BUSINESS_ID, USER_ID);
        verify(reports).insert(withoutAmount, BUSINESS_ID, USER_ID);
    }

    @Test
    void listsAndDeletesReportsWithinTheMembersBusiness() {
        stubMember();
        when(reports.findByBusinessId(BUSINESS_ID)).thenReturn(java.util.List.of());
        when(reports.deleteByIdAndBusinessId("existing", BUSINESS_ID)).thenReturn(true);

        assertThat(service.list(EMAIL, BUSINESS_ID)).isEmpty();
        service.delete(EMAIL, BUSINESS_ID, "existing");
        assertStatus(HttpStatus.NOT_FOUND, () -> service.delete(EMAIL, BUSINESS_ID, "missing"));
        verify(reports).findByBusinessId(BUSINESS_ID);
    }

    @Test
    void rejectsRequestsFromAnotherBusiness() {
        assertStatus(HttpStatus.FORBIDDEN, () -> service.list(EMAIL, BUSINESS_ID));
        verifyNoInteractions(reports);
    }

    private void assertBadPdf(byte[] bytes) {
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.upload(EMAIL, BUSINESS_ID,
                new MockMultipartFile("file", "report.pdf", "application/pdf", bytes)));
    }

    private static byte[] createPdf(boolean hasPage) throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (hasPage) {
                document.addPage(new PDPage());
            }
            document.save(output);
            return output.toByteArray();
        }
    }

    private void stubMember() {
        when(auth.findUserIdByEmailAndBusinessId(EMAIL, BUSINESS_ID)).thenReturn(Optional.of(USER_ID));
    }

    private static void assertStatus(HttpStatus status, Runnable operation) {
        assertThatThrownBy(operation::run).isInstanceOfSatisfying(ResponseStatusException.class,
                error -> assertThat(error.getStatusCode()).isEqualTo(status));
    }
}
