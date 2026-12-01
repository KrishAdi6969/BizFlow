package com.bizflow.bizflow.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

final class AnalysisExportWriter {
    private AnalysisExportWriter() {
    }

    record Row(String group, Long itemId, String item, String name, LocalDate date,
               String metric, Object value, String unit) {
    }

    record Section(String title, List<Row> rows) {
        Section(String title) {
            this(title, new ArrayList<>());
        }

        void add(String group, Long itemId, String item, String name, LocalDate date,
                 String metric, Object value, String unit) {
            rows.add(new Row(group, itemId, item, name, date, metric, value, unit));
        }
    }

    static byte[] csv(LocalDate start, LocalDate end, List<Section> sections) {
        StringBuilder csv = new StringBuilder("Report section,Start date,End date,Group,Item ID,Item,Supplier or category,Date,Metric,Value,Unit\r\n");
        for (Section section : sections) {
            if (section.rows().isEmpty()) {
                appendCsv(csv, section.title(), start, end, "", null, "", "", null, "No data", null, "");
            }
            for (Row row : section.rows()) {
                appendCsv(csv, section.title(), start, end, row.group(), row.itemId(), row.item(),
                        row.name(), row.date(), row.metric(), row.value(), row.unit());
            }
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void appendCsv(StringBuilder csv, Object... fields) {
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) {
                csv.append(',');
            }
            Object field = fields[i];
            String text = Objects.toString(field, "");
            if (field instanceof String && text.stripLeading().matches("(?s)^[=+@-].*")) {
                text = "'" + text;
            }
            csv.append('"').append(text.replace("\"", "\"\"")).append('"');
        }
        csv.append("\r\n");
    }

    static byte[] pdf(LocalDate start, LocalDate end, List<Section> sections) throws IOException {
        return AnalysisExportPdf.write(start, end, sections);
    }
}
