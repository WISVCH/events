package ch.wisv.events.utils;

import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;

/**
 * Makes HTML written in the admin editor (event descriptions) safe to show on public pages. Text formatting, lists,
 * headings, links and images are kept; scripts, styles, event handlers and other markup are removed.
 */
@Component
public class HtmlSanitizer {

    private static final Safelist SAFELIST = Safelist.relaxed();

    /**
     * Clean HTML for display.
     *
     * @param html HTML from the editor, may be null
     * @return safe HTML, empty when there is nothing to show
     */
    public String safe(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        return Jsoup.clean(html, SAFELIST);
    }
}
