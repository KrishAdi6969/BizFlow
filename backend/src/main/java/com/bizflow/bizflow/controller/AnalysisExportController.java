package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.service.analytics.AnalysisExportService;
import com.bizflow.bizflow.service.analytics.AnalysisExportService.Format;
import com.bizflow.bizflow.service.analytics.AnalysisExportService.Report;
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
        String fileName = "bizflow-" + report.fileLabel() + "-" + period + "." + format.extension();
        var attachment = ContentDisposition.attachment().filename(fileName).build();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(format.mediaType()));
        headers.setContentDisposition(attachment);
        headers.setCacheControl("no-store");
        return ResponseEntity.ok().headers(headers).body(content);
    }
}
