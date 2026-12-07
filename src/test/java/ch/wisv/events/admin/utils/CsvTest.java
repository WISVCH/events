package ch.wisv.events.admin.utils;

import java.util.Arrays;
import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class CsvTest {

    @Test
    public void cellsAreQuotedWithQuotesDoubled() {
        assertEquals("\"Jan \"\"JJ\"\" Jansen\"", Csv.cell("Jan \"JJ\" Jansen"));
        assertEquals("\"\"", Csv.cell(null));
        assertEquals("\"3\"", Csv.cell(3));
    }

    @Test
    public void formulasAreShownAsText() {
        assertEquals("\"'=HYPERLINK(\"\"x\"\")\"", Csv.cell("=HYPERLINK(\"x\")"));
        assertEquals("\"'+31 6 1234\"", Csv.cell("+31 6 1234"));
        assertEquals("\"'-1\"", Csv.cell("-1"));
        assertEquals("\"'@SUM(A1)\"", Csv.cell("@SUM(A1)"));
    }

    @Test
    public void lineJoinsCellsWithSemicolons() {
        assertEquals("\"a\";\"b;c\"", Csv.line(Arrays.asList("a", "b;c")));
    }

    @Test
    public void fileNameOnlyKeepsSafeCharacters() {
        assertEquals("LunCH_lecture_Bit_not_checked_in.csv", Csv.fileName("LunCH lecture: Bit!", "not_checked_in.csv"));
        assertEquals("export_x.csv", Csv.fileName("\"\r\n", "x.csv"));
        assertEquals("export_x.csv", Csv.fileName(null, "x.csv"));
    }
}
