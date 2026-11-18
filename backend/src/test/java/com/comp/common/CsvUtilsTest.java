package com.comp.common;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvUtilsTest {

    @Test
    void writesUtf8BomAndEscapesCsvValues() {
        byte[] bytes = CsvUtils.build(
                List.of("名称", "说明"),
                List.of(List.of("竞赛, A", "包含\"引号\"\n和换行"))
        );

        assertEquals((byte) 0xEF, bytes[0]);
        assertEquals((byte) 0xBB, bytes[1]);
        assertEquals((byte) 0xBF, bytes[2]);
        String csv = new String(bytes, StandardCharsets.UTF_8);
        assertTrue(csv.contains("\"竞赛, A\""));
        assertTrue(csv.contains("\"包含\"\"引号\"\"\n和换行\""));
    }

    @Test
    void prefixesSpreadsheetFormulaValues() {
        byte[] bytes = CsvUtils.build(
                List.of("姓名", "说明"),
                List.of(List.of("=HYPERLINK(\"https://example.com\")", "  +1+1"))
        );
        String csv = new String(bytes, StandardCharsets.UTF_8);

        assertTrue(csv.contains("'=HYPERLINK"));
        assertTrue(csv.contains("'  +1+1"));
    }
}
