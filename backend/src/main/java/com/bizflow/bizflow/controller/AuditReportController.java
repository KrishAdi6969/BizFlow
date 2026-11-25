package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.AuditReportSummary;
import com.bizflow.bizflow.service.AuditReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/audit/reports")
@RequiredArgsConstructor
public class AuditReportController {
    private final AuditReportService auditReportService;

    @GetMapping
    public List<AuditReportSummary> list(Principal principal, @RequestHeader("BUSINESS_ID") long businessId) {
        return auditReportService.list(principal.getName(), businessId);
    }

    @PostMapping(path = "/pdf", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public AuditReportSummary upload(Principal principal, @RequestHeader("BUSINESS_ID") long businessId,
                                     @RequestPart("file") MultipartFile file) {
        return auditReportService.upload(principal.getName(), businessId, file);
    }
}
