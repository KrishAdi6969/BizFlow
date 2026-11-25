package com.bizflow.bizflow.service.impl;

import com.bizflow.bizflow.dto.AuditReportSummary;
import com.bizflow.bizflow.repository.AuditReportRepository;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.service.AuditReportService;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuditReportServiceImpl implements AuditReportService {
    private static final String PDF_SOURCE = "pdf";
    private final AuthRepository authRepository;
    private final AuditReportRepository auditReportRepository;

    @Override
    @Transactional(readOnly = true)
    public List<AuditReportSummary> list(String email, long businessId) {
        requireMember(email, businessId);
        return auditReportRepository.findByBusinessId(businessId);
    }

    @Override
    @Transactional
    public AuditReportSummary upload(String email, long businessId, MultipartFile file) {
        long userId = requireMember(email, businessId);
        String filename = pdfFilename(file.getOriginalFilename());
        byte[] contents = readPdf(file);
        String id = UUID.randomUUID().toString();
        String title = filename.substring(0, filename.length() - 4);
        Instant createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        AuditReportSummary report = new AuditReportSummary(id, title, PDF_SOURCE, filename, createdAt);
        auditReportRepository.insert(report, businessId, userId, contents);
        return report;
    }

    private long requireMember(String email, long businessId) {
        return authRepository.findUserIdByEmailAndBusinessId(email, businessId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "No membership was found for this business."));
    }

    private String pdfFilename(String originalFilename) {
        if (originalFilename == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A PDF filename is required.");
        }

        String path = originalFilename.replace('\\', '/');
        String filename = path.substring(path.lastIndexOf('/') + 1).strip();
        if (filename.length() <= 4 || filename.length() > 255
                || !filename.toLowerCase(Locale.ROOT).endsWith(".pdf")
                || filename.substring(0, filename.length() - 4).isBlank()
                || filename.codePoints().anyMatch(Character::isISOControl)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid PDF filename is required.");
        }
        return filename;
    }

    private byte[] readPdf(MultipartFile file) {
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The PDF file is empty.");
        }

        byte[] contents;
        try {
            contents = file.getBytes();
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to read the upload.", ex);
        }

        try (PDDocument document = Loader.loadPDF(contents)) {
            if (document.getNumberOfPages() > 0) {
                return contents;
            }
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload a readable PDF file.", ex);
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The PDF must contain at least one page.");
    }
}
