package com.comp.common;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public final class CsvUtils {

    private static final byte[] UTF8_BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private CsvUtils() {
    }

    public static byte[] build(List<String> headers, List<List<?>> rows) {
        StringBuilder csv = new StringBuilder();
        appendRow(csv, headers);
        for (List<?> row : rows) appendRow(csv, row);
        byte[] content = csv.toString().getBytes(StandardCharsets.UTF_8);
        byte[] result = new byte[UTF8_BOM.length + content.length];
        System.arraycopy(UTF8_BOM, 0, result, 0, UTF8_BOM.length);
        System.arraycopy(content, 0, result, UTF8_BOM.length, content.length);
        return result;
    }

    public static String value(Object value) {
        if (value == null) return "";
        if (value instanceof LocalDateTime dateTime) return DATE_TIME.format(dateTime);
        return String.valueOf(value);
    }

    private static void appendRow(StringBuilder csv, List<?> row) {
        for (int i = 0; i < row.size(); i++) {
            if (i > 0) csv.append(',');
            csv.append(escape(value(row.get(i))));
        }
        csv.append("\r\n");
    }

    private static String escape(String value) {
        value = protectFormula(value);
        if (value.indexOf(',') < 0 && value.indexOf('"') < 0
                && value.indexOf('\r') < 0 && value.indexOf('\n') < 0) {
            return value;
        }
        return '"' + value.replace("\"", "\"\"") + '"';
    }

    private static String protectFormula(String value) {
        if (value.isEmpty()) return value;
        int index = 0;
        while (index < value.length() && Character.isWhitespace(value.charAt(index))) {
            index++;
        }
        if (index >= value.length()) return value;
        char first = value.charAt(index);
        return switch (first) {
            case '=', '+', '-', '@' -> "'" + value;
            default -> (first == '\t' || first == '\r') ? "'" + value : value;
        };
    }
}
