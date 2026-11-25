package com.bizflow.bizflow.service;

import com.bizflow.bizflow.entity.Business;
import com.bizflow.bizflow.entity.Staff;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.BusinessRepository;
import com.bizflow.bizflow.repository.StaffRepository;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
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
import java.nio.charset.StandardCharsets;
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
    void rejectsInvalidContentsEvenWithPdfNameAndContentType() {
        Member owner = createMember();
        var invalidFile = new MockMultipartFile("file", "invalid.pdf", "application/pdf",
                "plain text".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> reports.upload(owner.email(), owner.businessId(), invalidFile))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThat(reports.list(owner.email(), owner.businessId())).isEmpty();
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

    private byte[] createPdf() throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            document.addPage(new PDPage());
            document.save(output);
            return output.toByteArray();
        }
    }

    private record Member(String email, long businessId) {
    }
}
