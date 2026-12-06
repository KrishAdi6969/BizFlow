package com.bizflow.bizflow.service.analytics;

import com.bizflow.bizflow.service.analytics.AnalysisExportWriter.Row;
import com.bizflow.bizflow.service.analytics.AnalysisExportWriter.Section;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

final class AnalysisExportPdf implements AutoCloseable {
    private static final String FONT = "/org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf";
    private static final Color TEAL = new Color(15, 118, 110);
    private static final Color INK = new Color(31, 41, 55);
    private static final Color MUTED = new Color(71, 85, 105);
    private static final Color STRIPE = new Color(241, 245, 249);
    private static final Color BORDER = new Color(203, 213, 225);
    private static final float MARGIN = 34;
    private static final float WIDTH = PDRectangle.LETTER.getWidth() - 2 * MARGIN;
    private static final float BOTTOM = 54;
    private static final float BODY_SIZE = 11;
    private static final float LEADING = 14;
    private static final float CELL_PADDING = 8;
    private static final float BOTH_CELL_EDGES = CELL_PADDING + CELL_PADDING;
    private static final float TABLE_HEADER_HEIGHT = 26;
    private static final float TOP_RULE_HEIGHT = 4;
    private static final float REPORT_LABEL_BASELINE = 23;
    private static final float REPORT_TITLE_BASELINE = 53;
    private static final float REPORT_PERIOD_BASELINE = 73;
    private static final float CONTENT_TOP_OFFSET = 97;
    private static final float LABEL_SIZE = 10;
    private static final float TITLE_SIZE = 25;
    private static final float FOOTER_BASELINE = 28;
    private static final float FOOTER_RULE_Y = 42;
    private static final float FOOTER_RULE_HEIGHT = 0.7f;
    private static final float FOOTER_SIZE = 9;
    private static final float SECTION_HEADING_SIZE = 15;
    private static final float SECTION_HEADING_BASELINE = 15;
    private static final float SECTION_HEADING_HEIGHT = 25;
    private static final float SECTION_GAP = 24;
    private static final float EMPTY_ROW_HEIGHT = 32;
    private static final float EMPTY_MESSAGE_BASELINE = 12;
    private static final float EMPTY_SECTION_HEIGHT = 40;
    private static final float TABLE_HEADER_BASELINE = 17;
    private static final float ROW_RULE_HEIGHT = 0.5f;
    private static final float FONT_UNITS_PER_EM = 1000;
    private static final DateTimeFormatter PERIOD_DATE = DateTimeFormatter.ofPattern("MMM d, uuuu", Locale.ENGLISH);
    private static final List<Column> COLUMNS = List.of(
            new Column("Item / group", 124),
            new Column("Supplier / category", 107),
            new Column("Metric", 139),
            new Column("Date", 76),
            new Column("Value / unit", 98));

    private record Column(String label, float width) {
    }

    private final PDDocument document;
    private final PDFont body;
    private final PDFont bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
    private final String title;
    private final String period;
    private PDPageContentStream page;
    private float y;

    private AnalysisExportPdf(PDDocument document, PDFont body, String title, String period) {
        this.document = document;
        this.body = body;
        this.title = title;
        this.period = period;
    }

    static byte[] write(LocalDate start, LocalDate end, List<Section> sections) throws IOException {
        String title = sections.size() > 1 ? "Full intelligence" : sections.getFirst().title();
        String period = PERIOD_DATE.format(start) + " to " + PERIOD_DATE.format(end);
        var output = new ByteArrayOutputStream();
        try (var document = new PDDocument();
             var fontStream = AnalysisExportPdf.class.getResourceAsStream(FONT)) {
            document.getDocumentInformation().setTitle("BizFlow | " + title);
            var font = PDType0Font.load(document, Objects.requireNonNull(fontStream, "PDF font is missing"));
            try (var layout = new AnalysisExportPdf(document, font, title, period)) {
                layout.startPage();
                for (Section section : sections) {
                    layout.addSection(section);
                }
            }
            document.save(output);
            return output.toByteArray();
        }
    }

    private void startPage() throws IOException {
        close();
        var next = new PDPage(PDRectangle.LETTER);
        document.addPage(next);
        page = new PDPageContentStream(document, next);
        float top = next.getMediaBox().getHeight() - MARGIN;

        fill(new Bounds(MARGIN, top - TOP_RULE_HEIGHT, WIDTH, TOP_RULE_HEIGHT), TEAL);
        text("BIZFLOW  /  ANALYSIS REPORT", MARGIN, top - REPORT_LABEL_BASELINE, new TextStyle(bold, LABEL_SIZE, TEAL));
        text(title, MARGIN, top - REPORT_TITLE_BASELINE, new TextStyle(bold, TITLE_SIZE, INK));
        text("Reporting period: " + period, MARGIN, top - REPORT_PERIOD_BASELINE, new TextStyle(body, BODY_SIZE, MUTED));
        fill(new Bounds(MARGIN, FOOTER_RULE_Y, WIDTH, FOOTER_RULE_HEIGHT), BORDER);
        text("BizFlow", MARGIN, FOOTER_BASELINE, new TextStyle(bold, FOOTER_SIZE, MUTED));
        String pageNumber = "Page " + document.getNumberOfPages();
        float pageNumberX = MARGIN + WIDTH - width(bold, FOOTER_SIZE, pageNumber);
        text(pageNumber, pageNumberX, FOOTER_BASELINE, new TextStyle(body, FOOTER_SIZE, MUTED));
        y = top - CONTENT_TOP_OFFSET;
    }

    private void addSection(Section section) throws IOException {
        float firstRowHeight = section.rows().isEmpty() ? EMPTY_ROW_HEIGHT : height(cells(section.rows().getFirst()));
        if (y - SECTION_HEADING_HEIGHT - TABLE_HEADER_HEIGHT - firstRowHeight < BOTTOM) {
            startPage();
        }
        sectionHeading(section.title());
        if (section.rows().isEmpty()) {
            text("No data for this period.", MARGIN, y - EMPTY_MESSAGE_BASELINE, new TextStyle(body, BODY_SIZE, MUTED));
            y -= EMPTY_SECTION_HEIGHT;
            return;
        }
        tableHeader();
        boolean shaded = true;
        for (Row row : section.rows()) {
            var cells = cells(row);
            float height = height(cells);
            if (y - height < BOTTOM) {
                startPage();
                sectionHeading(section.title() + " (continued)");
                tableHeader();
            }
            tableRow(cells, height, shaded);
            shaded = !shaded;
        }
        y -= SECTION_GAP;
    }

    private void sectionHeading(String heading) throws IOException {
        text(heading, MARGIN, y - SECTION_HEADING_BASELINE, new TextStyle(bold, SECTION_HEADING_SIZE, INK));
        y -= SECTION_HEADING_HEIGHT;
    }

    private void tableHeader() throws IOException {
        fill(new Bounds(MARGIN, y - TABLE_HEADER_HEIGHT, WIDTH, TABLE_HEADER_HEIGHT), TEAL);
        float x = MARGIN;
        for (Column column : COLUMNS) {
            text(column.label(), x + CELL_PADDING, y - TABLE_HEADER_BASELINE, new TextStyle(bold, LABEL_SIZE, Color.WHITE));
            x += column.width();
        }
        y -= TABLE_HEADER_HEIGHT;
    }

    private void tableRow(List<List<String>> cells, float height, boolean shaded) throws IOException {
        if (shaded) {
            fill(new Bounds(MARGIN, y - height, WIDTH, height), STRIPE);
        }
        float x = MARGIN;
        for (int column = 0; column < COLUMNS.size(); column++) {
            float cellWidth = COLUMNS.get(column).width();
            List<String> lines = cells.get(column);
            for (int line = 0; line < lines.size(); line++) {
                String content = lines.get(line);
                float left = x + CELL_PADDING;
                if (column == COLUMNS.size() - 1) {
                    float textWidth = width(body, BODY_SIZE, content);
                    left = x + cellWidth - CELL_PADDING - textWidth;
                }
                text(content, left, y - CELL_PADDING - BODY_SIZE - line * LEADING, new TextStyle(body, BODY_SIZE, INK));
            }
            x += cellWidth;
        }
        y -= height;
        fill(new Bounds(MARGIN, y, WIDTH, ROW_RULE_HEIGHT), BORDER);
    }

    private List<List<String>> cells(Row row) throws IOException {
        String item = row.item().isBlank() ? row.group() : row.item();
        if (row.group().startsWith("Receipt #")) {
            item += " (" + row.group() + ")";
        } else if (row.itemId() != null) {
            item += " (#" + row.itemId() + ")";
        }
        String value = Objects.toString(row.value(), "Unavailable");
        if (row.value() != null && !row.unit().isBlank()) {
            value += " " + row.unit();
        }
        List<String> values = List.of(item, row.name(), row.metric(), Objects.toString(row.date(), ""), value);
        List<List<String>> cells = new ArrayList<>();
        for (int index = 0; index < COLUMNS.size(); index++) {
            cells.add(wrap(values.get(index), COLUMNS.get(index).width() - BOTH_CELL_EDGES));
        }
        return cells;
    }

    private float height(List<List<String>> cells) {
        return BOTH_CELL_EDGES + LEADING * cells.stream().mapToInt(List::size).max().orElse(1);
    }

    private List<String> wrap(String value, float availableWidth) throws IOException {
        var printable = new StringBuilder();
        for (int codePoint : value.codePoints().toArray()) {
            String glyph = Character.isISOControl(codePoint) ? " " : Character.toString(codePoint);
            try {
                body.encode(glyph);
                printable.append(glyph);
            } catch (IllegalArgumentException unsupportedGlyph) {
                printable.append('?');
            }
        }

        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : printable.toString().strip().split("\\s+")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (width(body, BODY_SIZE, candidate) <= availableWidth) {
                line.setLength(0);
                line.append(candidate);
                continue;
            }
            if (!line.isEmpty()) {
                lines.add(line.toString());
                line.setLength(0);
            }
            for (int codePoint : word.codePoints().toArray()) {
                String glyph = Character.toString(codePoint);
                if (width(body, BODY_SIZE, line + glyph) > availableWidth) {
                    lines.add(line.toString());
                    line.setLength(0);
                }
                line.append(glyph);
            }
        }
        lines.add(line.toString());
        return lines;
    }

    private static float width(PDFont font, float size, String text) throws IOException {
        return font.getStringWidth(text) * size / FONT_UNITS_PER_EM;
    }

    private record Bounds(float x, float y, float width, float height) {
    }

    private record TextStyle(PDFont font, float size, Color color) {
    }

    private void fill(Bounds box, Color color) throws IOException {
        page.setNonStrokingColor(color);
        page.addRect(box.x(), box.y(), box.width(), box.height());
        page.fill();
    }

    private void text(String value, float x, float y, TextStyle style) throws IOException {
        page.setNonStrokingColor(style.color());
        page.beginText();
        page.setFont(style.font(), style.size());
        page.newLineAtOffset(x, y);
        page.showText(value);
        page.endText();
    }

    @Override
    public void close() throws IOException {
        if (page != null) {
            var current = page;
            page = null;
            current.close();
        }
    }
}
