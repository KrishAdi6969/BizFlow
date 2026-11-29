package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.AuditReportSummary;
import com.bizflow.bizflow.dto.CreateManualAuditReportRequest;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface AuditReportService {
    /** PDF and manual reports of the business, newest first. */
    List<AuditReportSummary> list(String email, long businessId);

    AuditReportSummary upload(String email, long businessId, MultipartFile file);

    /** Saves a manually entered report for the business. */
    AuditReportSummary createManual(String email, long businessId, CreateManualAuditReportRequest request);

    /** Deletes a report of the business; 404 if it does not exist or belongs to another business. */
    void delete(String email, long businessId, String id);
}
