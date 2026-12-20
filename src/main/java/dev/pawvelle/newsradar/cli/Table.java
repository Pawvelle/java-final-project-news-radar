package dev.pawvelle.newsradar.cli;

import dev.pawvelle.newsradar.util.DisplayWidth;

import java.util.ArrayList;
import java.util.List;

public final class Table {
    private Table() {
    }

    public static String render(List<String> headers,
                                List<List<String>> rows,
                                boolean[] rightAlign,
                                int maxWidth,
                                int flexColumn) {
        return render(headers, rows, rightAlign, maxWidth, flexColumn, -1, List.of(), "", "", null);
    }

    public static String render(List<String> headers,
                                List<List<String>> rows,
                                boolean[] rightAlign,
                                int maxWidth,
                                int flexColumn,
                                int highlightColumn,
                                List<String> keywords,
                                String open,
                                String close,
                                String[] columnPaint) {
        int columns = headers.size();
        int[] widths = new int[columns];
        for (int index = 0; index < columns; index++) {
            widths[index] = Math.max(1, DisplayWidth.width(headers.get(index)));
        }
        List<List<String>> safeRows = rows == null ? List.of() : rows;
        for (List<String> row : safeRows) {
            for (int index = 0; index < columns; index++) {
                widths[index] = Math.max(widths[index], DisplayWidth.width(cell(row, index)));
            }
        }
        fit(headers, widths, Math.max(columns * 4, maxWidth), flexColumn);
        StringBuilder builder = new StringBuilder();
        appendRow(builder, headers, widths, rightAlign, false, -1, List.of(), "", "", null);
        builder.append('\n');
        for (int index = 0; index < columns; index++) {
            if (index > 0) {
                builder.append("─┼─");
            }
            builder.append("─".repeat(widths[index]));
        }
        for (List<String> row : safeRows) {
            builder.append('\n');
            List<String> values = new ArrayList<>();
            for (int index = 0; index < columns; index++) {
                values.add(cell(row, index));
            }
            appendRow(builder, values, widths, rightAlign, true, highlightColumn, keywords, open, close, columnPaint);
        }
        return builder.toString();
    }

    private static void fit(List<String> headers, int[] widths, int maxWidth, int flexColumn) {
        int separator = Math.max(0, widths.length - 1) * 3;
        int total = separator;
        for (int width : widths) {
            total += width;
        }
        int overflow = total - maxWidth;
        if (overflow <= 0) {
            return;
        }
        int flex = Math.max(0, Math.min(widths.length - 1, flexColumn));
        overflow -= shrink(widths, flex, headers.get(flex), overflow);
        for (int index = widths.length - 1; index >= 0 && overflow > 0; index--) {
            overflow -= shrink(widths, index, headers.get(index), overflow);
        }
    }

    private static int shrink(int[] widths, int index, String header, int overflow) {
        int minimum = Math.min(widths[index], Math.max(DisplayWidth.width(header), 4));
        int reducible = Math.max(0, widths[index] - minimum);
        int cut = Math.min(reducible, overflow);
        widths[index] -= cut;
        return cut;
    }

    private static void appendRow(StringBuilder builder,
                                  List<String> values,
                                  int[] widths,
                                  boolean[] rightAlign,
                                  boolean alignData,
                                  int highlightColumn,
                                  List<String> keywords,
                                  String open,
                                  String close,
                                  String[] columnPaint) {
        for (int index = 0; index < widths.length; index++) {
            if (index > 0) {
                builder.append(" | ");
            }
            String visible = DisplayWidth.truncate(cell(values, index), widths[index]);
            if (index == highlightColumn) {
                visible = Highlighter.highlight(visible, keywords, open, close);
            } else if (columnPaint != null && index < columnPaint.length
                    && columnPaint[index] != null && !columnPaint[index].isEmpty()) {
                visible = columnPaint[index] + visible + close;
            }
            boolean right = alignData && rightAlign != null && index < rightAlign.length && rightAlign[index];
            builder.append(right ? DisplayWidth.padLeft(visible, widths[index]) : DisplayWidth.padRight(visible, widths[index]));
        }
    }

    private static String cell(List<String> row, int index) {
        if (row == null || index >= row.size() || row.get(index) == null) {
            return "";
        }
        return row.get(index);
    }
}
