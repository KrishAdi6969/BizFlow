package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.AuditReportSummary;
import com.bizflow.bizflow.dto.CreateManualAuditReportRequest;
import com.bizflow.bizflow.response.ErrorResponse;
import com.bizflow.bizflow.service.audit.AuditReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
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
    @Operation(summary = "List audit reports", description = "Roles required: BUSINESS_MANAGER. PDF and manual reports, newest first.")
    public List<AuditReportSummary> list(Principal principal, @RequestHeader("BUSINESS_ID") long businessId) {
        return auditReportService.list(principal.getName(), businessId);
    }

    @PostMapping(path = "/pdf", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Upload an audit report PDF", description = "Roles required: BUSINESS_MANAGER.")
    public AuditReportSummary upload(Principal principal, @RequestHeader("BUSINESS_ID") long businessId,
                                     @RequestPart("file") MultipartFile file) {
        return auditReportService.upload(principal.getName(), businessId, file);
    }

    @PostMapping(path = "/manual", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Save manually entered audit details", description = "Roles required: BUSINESS_MANAGER.")
    @ApiResponse(responseCode = "201", description = "Report saved")
    @ApiResponse(responseCode = "400", description = "Missing or invalid fields; `errors` holds field-level messages "
            + "and nothing is saved", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public AuditReportSummary createManual(Principal principal, @RequestHeader("BUSINESS_ID") long businessId,
                                           @Valid @RequestBody CreateManualAuditReportRequest request) {
        return auditReportService.createManual(principal.getName(), businessId, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete an audit report", description = "Roles required: BUSINESS_MANAGER.")
    @ApiResponse(responseCode = "204", description = "Report deleted")
    @ApiResponse(responseCode = "404", description = "No report with this id in the caller's business",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public void delete(Principal principal, @RequestHeader("BUSINESS_ID") long businessId, @PathVariable String id) {
        auditReportService.delete(principal.getName(), businessId, id);
    }
}
