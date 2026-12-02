package com.fitnessclub.fitnessclubbackend.client;

import java.util.ArrayList;
import java.util.List;

/**
 * Отвечает только за рисование таблицы в консоли: считает ширину колонок по самому длинному значению.
 * Рамка из обычных символов + - |, чтобы она одинаково выглядела в любой кодировке консоли.
 */
public class ConsoleTable {

    private final String[] headers;
    private final List<String[]> rows = new ArrayList<>();

    public ConsoleTable(String... headers) {
        this.headers = headers;
    }

    public void addRow(String... cells) {
        rows.add(cells);
    }

    public boolean isEmpty() {
        return rows.isEmpty();
    }

    public void print() {
        int[] widths = new int[headers.length];
        for (int i = 0; i < widths.length; i++) {
            widths[i] = headers[i].length();
            for (String[] row : rows) {
                widths[i] = Math.max(widths[i], cell(row, i).length());
            }
        }
        String border = buildBorder(widths);
        System.out.println(border);
        System.out.println(buildRow(headers, widths));
        System.out.println(border);
        for (String[] row : rows) {
            System.out.println(buildRow(row, widths));
        }
        System.out.println(border);
    }

    private String buildBorder(int[] widths) {
        StringBuilder line = new StringBuilder("+");
        for (int width : widths) {
            line.append("-".repeat(width + 2)).append("+");
        }
        return line.toString();
    }

    private String buildRow(String[] cells, int[] widths) {
        StringBuilder line = new StringBuilder("|");
        for (int i = 0; i < widths.length; i++) {
            String text = cell(cells, i);
            line.append(" ").append(text).append(" ".repeat(widths[i] - text.length())).append(" |");
        }
        return line.toString();
    }

    // Если в строке меньше ячеек, чем колонок, недостающие считаются пустыми
    private String cell(String[] row, int index) {
        return index < row.length ? row[index] : "";
    }
}