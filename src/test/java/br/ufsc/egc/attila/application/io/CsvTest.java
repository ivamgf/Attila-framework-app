package br.ufsc.egc.attila.application.io;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class CsvTest {

    @Test
    void escapesSeparatorQuotesAndNewLines() {
        assertEquals("simples", Csv.escape("simples", ';'));
        assertEquals("\"a;b\"", Csv.escape("a;b", ';'));
        assertEquals("\"diz \"\"oi\"\"\"", Csv.escape("diz \"oi\"", ';'));
        assertEquals("\"l1\nl2\"", Csv.escape("l1\nl2", ';'));
        assertEquals("", Csv.escape(null, ';'));
        assertEquals("a,b", Csv.escape("a,b", ';'));
    }

    @Test
    void roundTrip() {
        List<String> row = List.of("Título; com separador", "aspas \"x\"", "multi\nlinha", "");
        String text = Csv.line(List.of("c1", "c2", "c3", "c4"), ';') + "\r\n" + Csv.line(row, ';') + "\r\n";
        List<List<String>> parsed = Csv.parse(text);
        assertEquals(2, parsed.size());
        assertEquals(row, parsed.get(1));
    }

    @Test
    void detectsCommaSeparatorAndRemovesBom() {
        List<List<String>> rows = Csv.parse("\uFEFFtitle,virtual_world\nA,B\n");
        assertEquals(List.of("title", "virtual_world"), rows.get(0));
        assertEquals(List.of("A", "B"), rows.get(1));
    }

    @Test
    void ignoresBlankLinesAndLastLineWithoutBreak() {
        List<List<String>> rows = Csv.parse("a;b\n;\n\nc;d");
        assertEquals(2, rows.size());
        assertEquals(List.of("c", "d"), rows.get(1));
    }
}
