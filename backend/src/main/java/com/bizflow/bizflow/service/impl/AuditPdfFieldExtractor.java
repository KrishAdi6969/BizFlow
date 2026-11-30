package com.bizflow.bizflow.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    }

    private enum Field { TITLE, AUDIT_DATE, AUDITOR, FINDINGS, AMOUNT }

    private record Label(Field field, String text) {
    }

    private static final int TITLE_MAX = 100;
    private static final int AUDITOR_MAX = 100;
    private static final int FINDINGS_MAX = 2000;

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
        Map<Field, String> raw = new EnumMap<>(Field.class);
        String[] lines = text == null ? new String[0] : text.split("\\R");
        for (int i = 0; i < lines.length; i++) {
            LabelMatch match = matchLabel(lines[i]);
            if (match == null || raw.containsKey(match.field())) {
                continue;
            }
            List<String> value = new ArrayList<>();
            if (!match.rest().isBlank()) {
                value.add(match.rest().strip());
            }
            // A label alone on its line takes its value from the following lines; findings may span several
            int j = i + 1;
            while (j < lines.length && matchLabel(lines[j]) == null && !isOtherLabel(lines[j])
                    && (value.isEmpty() || match.field() == Field.FINDINGS)) {
                if (!lines[j].isBlank()) {
                    value.add(lines[j].strip());
                } else if (!value.isEmpty()) {
                    break;
                }
                j++;
            }
            if (!value.isEmpty()) {
                raw.put(match.field(), String.join(match.field() == Field.FINDINGS ? "\n" : " ", value));
            }
        }

        return new Fields(
                limit(raw.get(Field.TITLE), TITLE_MAX),
                parseDate(raw.get(Field.AUDIT_DATE)),
                limit(raw.get(Field.AUDITOR), AUDITOR_MAX),
                limit(raw.get(Field.FINDINGS), FINDINGS_MAX),
                parseAmount(raw.get(Field.AMOUNT)));
    }

    private record LabelMatch(Field field, String rest) {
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
            if (separator == ':' || separator == '-' || separator == '–' || separator == '—') {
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
                // try the next format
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
        BigDecimal amount = new BigDecimal(matcher.group().replace(",", "")).setScale(2, RoundingMode.HALF_UP);
        // DECIMAL(15,2), as for manual entries
        return amount.precision() - amount.scale() > 13 ? null : amount;
    }

    private static String limit(String value, int max) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String stripped = value.strip();
        return stripped.length() <= max ? stripped : stripped.substring(0, max).strip();
    }

    private static DateTimeFormatter date(String pattern) {
        return new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(pattern)
                .toFormatter(Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT);
    }

    private static List<Label> labels() {
        Map<Field, List<String>> names = Map.of(
                Field.TITLE, List.of("report title", "audit title", "report name", "title"),
                Field.AUDIT_DATE, List.of("audit date", "date of audit", "date"),
                Field.AUDITOR, List.of("auditor name", "auditor's name", "audited by", "auditor"),
                Field.FINDINGS, List.of("audit findings", "summary of findings", "findings", "observations"),
                Field.AMOUNT, List.of("total amount", "audit amount", "amount", "total"));
        List<Label> labels = new ArrayList<>();
        names.forEach((field, texts) -> texts.forEach(text -> labels.add(new Label(field, text))));
        labels.sort(Comparator.comparingInt((Label label) -> label.text().length()).reversed());
        return List.copyOf(labels);
    }
}
