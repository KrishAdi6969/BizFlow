package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.service.AnalysisExportService;
import com.bizflow.bizflow.service.AnalysisExportService.Format;
import com.bizflow.bizflow.service.AnalysisExportService.Report;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.security.Principal;
import java.time.YearMonth;
import java.util.Locale;

@RestController
@RequestMapping("/api/v1/analysis/export")
@RequiredArgsConstructor
public class AnalysisExportController {
    private final AnalysisExportService exports;

    @GetMapping
    public ResponseEntity<byte[]> download(
            Principal principal, @RequestParam Report report,
            @RequestParam @DateTimeFormat(pattern = "uuuu-MM") YearMonth period,
            @RequestParam Format format) throws IOException {
        byte[] content = exports.export(principal == null ? null : principal.getName(), report, period, format);
        String extension = format.name().toLowerCase(Locale.ROOT);
        String fileName = "bizflow-" + report.name().toLowerCase(Locale.ROOT).replace('_', '-') + "-" + period + "." + extension;
        return ResponseEntity.ok()
                .contentType(format == Format.PDF ? MediaType.APPLICATION_PDF : MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(fileName).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(content);
    }
}
