package com.bizflow.bizflow.service.analytics;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

final class AnalysisExportWriter {
    private static final String CSV_HEADER = "Report section,Start date,End date,Group,Item ID,Item,"
            + "Supplier or category,Date,Metric,Value,Unit\r\n";

    private AnalysisExportWriter() {
    }

    record Row(String group, Long itemId, String item, String name, LocalDate date,
               String metric, Object value, String unit) {
    }

    record RowSource(String group, Long itemId, String item, String name, LocalDate date) {
        RowSource on(LocalDate date) {
            return new RowSource(group, itemId, item, name, date);
        }
    }

    record Section(String title, List<Row> rows) {
        Section(String title) {
            this(title, new ArrayList<>());
        }

        void add(RowSource source, String metric, Object value, String unit) {
            var row = new Row(source.group(), source.itemId(), source.item(), source.name(), source.date(),
                    metric, value, unit);
            rows.add(row);
        }
    }

    static byte[] csv(LocalDate start, LocalDate end, List<Section> sections) {
        StringBuilder csv = new StringBuilder(CSV_HEADER);
        for (Section section : sections) {
            if (section.rows().isEmpty()) {
                appendCsv(csv, section.title(), start, end, "", null, "", "", null, "No data", null, "");
            }
            for (Row row : section.rows()) {
                appendFields(csv, section.title(), start, end);
                csv.append(',');
                appendReportRow(csv, row);
            }
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void appendReportRow(StringBuilder csv, Row row) {
        appendFields(csv, row.group(), row.itemId(), row.item(), row.name(), row.date());
        csv.append(',');
        appendCsv(csv, row.metric(), row.value(), row.unit());
    }

    private static void appendCsv(StringBuilder csv, Object... fields) {
        appendFields(csv, fields);
        csv.append("\r\n");
    }

    private static void appendFields(StringBuilder csv, Object... fields) {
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
    }

    static byte[] pdf(LocalDate start, LocalDate end, List<Section> sections) throws IOException {
        return AnalysisExportPdf.write(start, end, sections);
    }
}
