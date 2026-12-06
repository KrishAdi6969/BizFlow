package com.bizflow.bizflow.service.audit;

import com.bizflow.bizflow.dto.AuditReportSummary;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the manual-entry fields (title, audit date, auditor, findings, amount) out of the text of an audit PDF.
 * A field is recognised by a label at the start of a line, such as {@code Auditor: Jane Doe}; its value is the rest
 * of that line, or the next line when the label stands alone. Findings may continue over several lines, up to the
 * next label. Lines for other fields the form does not have ({@code Department: Finance}) are skipped, and end
 * findings or an empty label. A field that is missing or cannot be parsed is null.
 */
final class AuditPdfFieldExtractor {

    /** Fields as they appear on the manual entry form, with the same length limits. */
    record Fields(String title, LocalDate auditDate, String auditor, String findings, BigDecimal amount) {
        AuditReportSummary uploaded(String id, String title, String filename, Instant createdAt) {
            return new AuditReportSummary(id, title, "pdf", filename, createdAt, auditDate, auditor, findings, amount);
        }
    }

    private static final int TITLE_MAX = 100;
    private static final int AUDITOR_MAX = 100;
    private static final int FINDINGS_MAX = 2000;

    private record Field<T>(Function<String, T> parser, boolean multiline, List<String> names) {
        T read(Map<Field<?>, String> raw) {
            return parser.apply(raw.get(this));
        }
    }

    private static final Field<String> TITLE = new Field<>(text -> limit(text, TITLE_MAX), false,
            List.of("report title", "audit title", "report name", "title"));
    private static final Field<LocalDate> AUDIT_DATE = new Field<>(AuditPdfFieldExtractor::parseDate, false,
            List.of("audit date", "date of audit", "date"));
    private static final Field<String> AUDITOR = new Field<>(text -> limit(text, AUDITOR_MAX), false,
            List.of("auditor name", "auditor's name", "audited by", "auditor"));
    private static final Field<String> FINDINGS = new Field<>(text -> limit(text, FINDINGS_MAX), true,
            List.of("audit findings", "summary of findings", "findings", "observations"));
    private static final Field<BigDecimal> AMOUNT_FIELD = new Field<>(AuditPdfFieldExtractor::parseAmount, false,
            List.of("total amount", "audit amount", "amount", "total"));

    private record Label(Field<?> field, String text) {
    }

    // Manual entries and extracted amounts share the DECIMAL(15,2) storage limit.
    private static final int AMOUNT_SCALE = 2;
    private static final int AMOUNT_INTEGER_DIGITS = 13;

    /** Longest first, so "Audit date" wins over "Date" and "Total amount" over "Total". */
    private static final List<Label> LABELS = labels();

    private static final Pattern AMOUNT = Pattern.compile("\\d{1,3}(?:,\\d{3})+(?:\\.\\d+)?|\\d+(?:\\.\\d+)?");
    /** A line that starts with some other field's label, such as "Department:" or "Risk rating:", of up to 4 words. */
    private static final Pattern OTHER_LABEL =
            Pattern.compile("\\p{L}[\\p{L}'&/().]*(?:[ \\t]+[\\p{L}'&/().]+){0,3}[ \\t]*:.*");
    private static final Pattern ORDINAL = Pattern.compile("(\\d)(st|nd|rd|th)\\b", Pattern.CASE_INSENSITIVE);

    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            date("d/M/uuuu"), date("d-M-uuuu"), date("d.M.uuuu"),
            date("uuuu-M-d"), date("uuuu/M/d"),
            date("d MMMM uuuu"), date("d MMM uuuu"),
            date("MMMM d, uuuu"), date("MMM d, uuuu"), date("MMMM d uuuu"), date("MMM d uuuu"));

    private AuditPdfFieldExtractor() {
    }

    static Fields extract(String text) {
        Map<Field<?>, String> raw = new HashMap<>();
        String[] lines = text == null ? new String[0] : text.split("\\R");
        for (int i = 0; i < lines.length; i++) {
            LabelMatch match = matchLabel(lines[i]);
            if (match != null && !raw.containsKey(match.field())) {
                String value = readValue(lines, i + 1, match);
                if (!value.isEmpty()) {
                    raw.put(match.field(), value);
                }
            }
        }

        String title = TITLE.read(raw);
        LocalDate date = AUDIT_DATE.read(raw);
        String auditor = AUDITOR.read(raw);
        String findings = FINDINGS.read(raw);
        BigDecimal amount = AMOUNT_FIELD.read(raw);
        return new Fields(title, date, auditor, findings, amount);
    }

    private static String readValue(String[] lines, int start, LabelMatch match) {
        List<String> value = new ArrayList<>();
        if (!match.rest().isBlank()) {
            value.add(match.rest().strip());
        }
        boolean multiline = match.field().multiline();
        for (int i = start; i < lines.length && (value.isEmpty() || multiline); i++) {
            String line = lines[i];
            if (matchLabel(line) != null || isOtherLabel(line)) {
                break;
            }
            if (!line.isBlank()) {
                value.add(line.strip());
            } else if (!value.isEmpty()) {
                break;
            }
        }
        return String.join(multiline ? "\n" : " ", value);
    }

    private record LabelMatch(Field<?> field, String rest) {
    }

    /**
     * A line that starts with a label followed by a separator (":", "-" or a dash), or that consists of the label
     * alone. A label followed by other words is ordinary text ("Date of the next visit is ..." is not a date field).
     */
    private static LabelMatch matchLabel(String line) {
        String trimmed = line.strip();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        for (Label label : LABELS) {
            if (!lower.startsWith(label.text())) {
                continue;
            }
            String rest = trimmed.substring(label.text().length()).stripLeading();
            if (rest.isEmpty()) {
                return new LabelMatch(label.field(), "");
            }
            char separator = rest.charAt(0);
            if (":-\u2013\u2014".indexOf(separator) >= 0) {
                return new LabelMatch(label.field(), rest.substring(1));
            }
        }
        return null;
    }

    private static boolean isOtherLabel(String line) {
        return OTHER_LABEL.matcher(line.strip()).matches();
    }

    private static LocalDate parseDate(String value) {
        if (value == null) {
            return null;
        }
        String cleaned = ORDINAL.matcher(value.strip().replaceAll("[.,]$", "")).replaceAll("$1");
        for (DateTimeFormatter format : DATE_FORMATS) {
            try {
                return LocalDate.parse(cleaned, format);
            } catch (DateTimeParseException ignored) {
                continue;
            }
        }
        return null;
    }

    private static BigDecimal parseAmount(String value) {
        // A negative amount cannot be saved, as for manual entries
        if (value == null || value.strip().startsWith("-")) {
            return null;
        }
        Matcher matcher = AMOUNT.matcher(value);
        if (!matcher.find()) {
            return null;
        }
        String digits = matcher.group().replace(",", "");
        BigDecimal amount = new BigDecimal(digits).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        return amount.precision() - amount.scale() > AMOUNT_INTEGER_DIGITS ? null : amount;
    }

    private static String limit(String value, int max) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String stripped = value.strip();
        return stripped.length() <= max ? stripped : stripped.substring(0, max).strip();
    }

    private static DateTimeFormatter date(String pattern) {
        var builder = new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(pattern);
        return builder.toFormatter(Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT);
    }

    private static List<Label> labels() {
        List<Label> labels = new ArrayList<>();
        for (Field<?> field : List.of(TITLE, AUDIT_DATE, AUDITOR, FINDINGS, AMOUNT_FIELD)) {
            for (String name : field.names()) {
                labels.add(new Label(field, name));
            }
        }
        labels.sort(Comparator.comparingInt((Label label) -> label.text().length()).reversed());
        return List.copyOf(labels);
    }
}
