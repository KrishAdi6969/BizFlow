package com.bizflow.bizflow.service.impl;

import com.bizflow.bizflow.dto.AuditReportSummary;
import com.bizflow.bizflow.dto.CreateManualAuditReportRequest;
import com.bizflow.bizflow.repository.AuditReportRepository;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.service.AuditReportService;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuditReportServiceImpl implements AuditReportService {
    private static final String PDF_SOURCE = "pdf";
    private static final String MANUAL_SOURCE = "manual";
    /** Audit details are on the first pages; this bounds the work for very long uploads. */
    private static final int MAX_EXTRACTED_PAGES = 20;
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
        byte[] contents = readBytes(file);
        AuditPdfFieldExtractor.Fields fields = AuditPdfFieldExtractor.extract(readText(contents));
        // The title printed in the PDF, if any; otherwise the filename without ".pdf"
        String title = fields.title() != null ? fields.title() : filename.substring(0, filename.length() - 4);
        AuditReportSummary report = new AuditReportSummary(newId(), title, PDF_SOURCE, filename, now(),
                fields.auditDate(), fields.auditor(), fields.findings(), fields.amount());
        auditReportRepository.insert(report, businessId, userId, contents);
        return report;
    }

    @Override
    @Transactional
    public AuditReportSummary createManual(String email, long businessId, CreateManualAuditReportRequest request) {
        long userId = requireMember(email, businessId);
        AuditReportSummary report = new AuditReportSummary(newId(), request.title(), MANUAL_SOURCE, null, now(),
                request.auditDate(), request.auditor(), request.findings(),
                request.amount() == null ? null : request.amount().setScale(2, RoundingMode.UNNECESSARY));
        auditReportRepository.insert(report, businessId, userId);
        return report;
    }

    @Override
    @Transactional
    public void delete(String email, long businessId, String id) {
        requireMember(email, businessId);
        // Another business's report is reported as not found, so its existence is not revealed
        if (!auditReportRepository.deleteByIdAndBusinessId(id, businessId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit report not found.");
        }
    }

    private static String newId() {
        return UUID.randomUUID().toString();
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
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

    private byte[] readBytes(MultipartFile file) {
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The PDF file is empty.");
        }
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to read the upload.", ex);
        }
    }

    /** Checks the upload is a readable PDF with at least one page and returns its text. */
    private String readText(byte[] contents) {
        try (PDDocument document = Loader.loadPDF(contents)) {
            if (document.getNumberOfPages() == 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The PDF must contain at least one page.");
            }
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            stripper.setEndPage(MAX_EXTRACTED_PAGES);
            return stripper.getText(document);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload a readable PDF file.", ex);
        }
    }
}
