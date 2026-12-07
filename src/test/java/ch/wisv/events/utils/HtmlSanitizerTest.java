package ch.wisv.events.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class HtmlSanitizerTest {

    private final HtmlSanitizer sanitizer = new HtmlSanitizer();

    @Test
    public void testKeepsFormattingListsAndLinks() {
        String html = sanitizer.safe("<p><strong>Ready</strong> to <em>golf</em>?</p><ul><li>18:00 dinner</li></ul>"
                + "<a href=\"https://wisv.ch/masterdinner\">This link</a>");

        assertTrue(html.contains("<strong>Ready</strong>"));
        assertTrue(html.contains("<em>golf</em>"));
        assertTrue(html.contains("<li>18:00 dinner</li>"));
        assertTrue(html.contains("<a href=\"https://wisv.ch/masterdinner\">This link</a>"));
    }

    @Test
    public void testRemovesScriptsAndEventHandlers() {
        String html = sanitizer.safe("<p onclick=\"steal()\">Hi</p><script>steal()</script>"
                + "<a href=\"javascript:steal()\">x</a><img src=\"x\" onerror=\"steal()\">");

        assertFalse(html.contains("script"));
        assertFalse(html.contains("onclick"));
        assertFalse(html.contains("onerror"));
        assertFalse(html.contains("javascript:"));
        assertTrue(html.contains("Hi"));
    }

    @Test
    public void testEmptyInput() {
        assertEquals("", sanitizer.safe(null));
        assertEquals("", sanitizer.safe("  "));
    }
}
