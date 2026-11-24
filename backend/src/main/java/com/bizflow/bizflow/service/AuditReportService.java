package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.AuditReportSummary;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface AuditReportService {
    List<AuditReportSummary> list(String email, long businessId);

    AuditReportSummary upload(String email, long businessId, MultipartFile file);
}
