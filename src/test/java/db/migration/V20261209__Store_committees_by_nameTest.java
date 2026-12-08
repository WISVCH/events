package db.migration;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.ExpectedException;

import static org.junit.Assert.assertEquals;

public class V20261209__Store_committees_by_nameTest {

    @Rule
    public ExpectedException thrown = ExpectedException.none();

    @Test
    public void testNameForOrdinal() {
        assertEquals("AKCIE", V20261209__Store_committees_by_name.nameForOrdinal(0));
        assertEquals("BEHEER", V20261209__Store_committees_by_name.nameForOrdinal(3));
        assertEquals("W3CIE", V20261209__Store_committees_by_name.nameForOrdinal(24));
        assertEquals("WIFI", V20261209__Store_committees_by_name.nameForOrdinal(26));
        assertEquals("BESTUUR", V20261209__Store_committees_by_name.nameForOrdinal(27));
        assertEquals("PUZZLEPIECIE", V20261209__Store_committees_by_name.nameForOrdinal(39));
    }

    @Test
    public void testNameForOrdinalTooHigh() {
        thrown.expect(IllegalStateException.class);
        V20261209__Store_committees_by_name.nameForOrdinal(40);
    }

    @Test
    public void testNameForOrdinalNegative() {
        thrown.expect(IllegalStateException.class);
        V20261209__Store_committees_by_name.nameForOrdinal(-1);
    }
}
