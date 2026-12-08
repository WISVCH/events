package ch.wisv.events.admin.controller;

import ch.wisv.events.utils.Formats;
import ch.wisv.events.ControllerTest;
import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.event.EventStatus;
import ch.wisv.events.core.model.product.Product;
import com.google.common.collect.ImmutableList;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertEquals;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class DashboardEventControllerTest extends ControllerTest {

    @Test
    public void testIndex() throws Exception {
        this.createEvent();

        // Rows are no longer rendered server-side; the page loads them from /administrator/events/data.
        mockMvc.perform(get("/administrator/events"))
                .andExpect(status().is2xxSuccessful())
                .andExpect(view().name("admin/events/index"))
                .andExpect(model().attributeDoesNotExist("events"));
    }

    @Test
    public void testDataSumsSoldAndReservedOverProducts() throws Exception {
        Event event = this.createEventAt("With products", LocalDateTime.now().plusDays(1), "BEHEER");
        this.linkProduct(event, 3, 1);
        this.linkProduct(event, 5, 2);
        this.createEventAt("Without products", LocalDateTime.now().plusDays(2), "BEHEER");

        mockMvc.perform(get("/administrator/events/data").param("draw", "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.draw").value(7))
                .andExpect(jsonPath("$.recordsTotal").value(2))
                .andExpect(jsonPath("$.recordsFiltered").value(2))
                // default order: start descending
                .andExpect(jsonPath("$.data[0].title").value("Without products"))
                .andExpect(jsonPath("$.data[0].sold").value(0))
                .andExpect(jsonPath("$.data[0].soldProgress").value(0.0))
                .andExpect(jsonPath("$.data[1].title").value("With products"))
                .andExpect(jsonPath("$.data[1].key").value(event.getKey()))
                .andExpect(jsonPath("$.data[1].sold").value(8))
                .andExpect(jsonPath("$.data[1].target").value(100))
                .andExpect(jsonPath("$.data[1].soldProgress").value(8.0))
                .andExpect(jsonPath("$.data[1].reservedProgress").value(3.0))
                .andExpect(jsonPath("$.data[1].status").value("Not published"))
                .andExpect(jsonPath("$.data[1].organizedBy").value("Beheer"))
                .andExpect(jsonPath("$.data[1].start").value(Formats.FMT.dateTime(event.getStart())));
    }

    @Test
    public void testDataPagingAndSortByStart() throws Exception {
        LocalDateTime base = LocalDateTime.now().plusDays(1);
        for (int i = 0; i < 5; i++) {
            this.createEventAt("Event " + i, base.plusDays(i), "BEHEER");
        }

        mockMvc.perform(get("/administrator/events/data")
                        .param("start", "2").param("length", "2")
                        .param("order[0][column]", "1").param("order[0][dir]", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recordsTotal").value(5))
                .andExpect(jsonPath("$.recordsFiltered").value(5))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].title").value("Event 2"))
                .andExpect(jsonPath("$.data[1].title").value("Event 3"));
    }

    @Test
    public void testDataUpcomingAndPastPeriods() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        this.createEventAt("Ended yesterday", now.minusDays(1), "BEHEER");
        this.createEventAt("Next month", now.plusMonths(1), "BEHEER");
        this.createEventAt("Running now", now.minusMinutes(30), "BEHEER");
        this.createEventAt("Tomorrow", now.plusDays(1), "BEHEER");

        // Upcoming: not ended yet, including the running event, soonest first (as the page asks for it).
        mockMvc.perform(get("/administrator/events/data").param("period", "upcoming")
                        .param("order[0][column]", "1").param("order[0][dir]", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recordsFiltered").value(3))
                .andExpect(jsonPath("$.data[0].title").value("Running now"))
                .andExpect(jsonPath("$.data[0].timing").value("Now"))
                .andExpect(jsonPath("$.data[1].title").value("Tomorrow"))
                .andExpect(jsonPath("$.data[1].timing").value("Within a week"))
                .andExpect(jsonPath("$.data[2].title").value("Next month"))
                .andExpect(jsonPath("$.data[2].timing").value(""));

        // Past: only ended events, without a timing label.
        mockMvc.perform(get("/administrator/events/data").param("period", "past"))
                .andExpect(jsonPath("$.recordsFiltered").value(1))
                .andExpect(jsonPath("$.data[0].title").value("Ended yesterday"))
                .andExpect(jsonPath("$.data[0].timing").value(""));

        // All (also the fallback for unknown values): everything.
        mockMvc.perform(get("/administrator/events/data").param("period", "all"))
                .andExpect(jsonPath("$.recordsFiltered").value(4));
        mockMvc.perform(get("/administrator/events/data").param("period", "nonsense"))
                .andExpect(jsonPath("$.recordsFiltered").value(4));

        // The period and a search combine.
        mockMvc.perform(get("/administrator/events/data").param("period", "upcoming").param("search[value]", "month"))
                .andExpect(jsonPath("$.recordsFiltered").value(1))
                .andExpect(jsonPath("$.data[0].title").value("Next month"));
    }

    @Test
    public void testDataSortByTitle() throws Exception {
        LocalDateTime base = LocalDateTime.now().plusDays(1);
        this.createEventAt("Bravo", base, "BEHEER");
        this.createEventAt("Alpha", base.plusDays(1), "BEHEER");
        this.createEventAt("Charlie", base.plusDays(2), "BEHEER");

        mockMvc.perform(get("/administrator/events/data")
                        .param("order[0][column]", "0").param("order[0][dir]", "asc"))
                .andExpect(jsonPath("$.data[0].title").value("Alpha"))
                .andExpect(jsonPath("$.data[1].title").value("Bravo"))
                .andExpect(jsonPath("$.data[2].title").value("Charlie"));
    }

    @Test
    public void testDataSearchByTitleOrganizerAndStatus() throws Exception {
        LocalDateTime base = LocalDateTime.now().plusDays(1);
        // Title deliberately does not contain the organizer name, so the organizer search is tested on its own.
        this.createEventAt("Tasting evening", base, "CHOCO");
        this.createEventAt("Symposium", base.plusDays(1), "BEHEER");

        // title, case-insensitive
        mockMvc.perform(get("/administrator/events/data").param("search[value]", "SYMPO"))
                .andExpect(jsonPath("$.recordsTotal").value(2))
                .andExpect(jsonPath("$.recordsFiltered").value(1))
                .andExpect(jsonPath("$.data[0].title").value("Symposium"));

        // organizer display name
        mockMvc.perform(get("/administrator/events/data").param("search[value]", "choco"))
                .andExpect(jsonPath("$.recordsFiltered").value(1))
                .andExpect(jsonPath("$.data[0].title").value("Tasting evening"));

        // status (both test events are NOT_PUBLISHED)
        mockMvc.perform(get("/administrator/events/data").param("search[value]", "not published"))
                .andExpect(jsonPath("$.recordsFiltered").value(2));

        // LIKE wildcards in the search text are matched literally
        mockMvc.perform(get("/administrator/events/data").param("search[value]", "%"))
                .andExpect(jsonPath("$.recordsFiltered").value(0));
    }

    @Test
    public void testDataSearchMultipleWordsMustAllMatch() throws Exception {
        LocalDateTime base = LocalDateTime.now().plusDays(1);
        this.createEventAt("Tasting evening", base, "CHOCO");
        this.createEventAt("Tasting afternoon", base.plusDays(1), "BEHEER");
        this.createEventAt("Lecture evening", base.plusDays(2), "CHOCO");

        // Every word must match some column: "choco" (organizer) AND "evening" (title) excludes "Tasting afternoon".
        mockMvc.perform(get("/administrator/events/data").param("search[value]", "choco evening"))
                .andExpect(jsonPath("$.recordsFiltered").value(2));
        mockMvc.perform(get("/administrator/events/data").param("search[value]", "  tasting   CHOCO "))
                .andExpect(jsonPath("$.recordsFiltered").value(1))
                .andExpect(jsonPath("$.data[0].title").value("Tasting evening"));

        // a quoted phrase is one term
        mockMvc.perform(get("/administrator/events/data").param("search[value]", "\"tasting evening\""))
                .andExpect(jsonPath("$.recordsFiltered").value(1))
                .andExpect(jsonPath("$.data[0].title").value("Tasting evening"));
    }

    @Test
    public void testDataSearchByStartDate() throws Exception {
        this.createEventAt("March event", LocalDateTime.of(2031, 3, 14, 19, 30), "BEHEER");
        this.createEventAt("April event", LocalDateTime.of(2031, 4, 2, 19, 30), "BEHEER");

        mockMvc.perform(get("/administrator/events/data").param("search[value]", "2031-03"))
                .andExpect(jsonPath("$.recordsFiltered").value(1))
                .andExpect(jsonPath("$.data[0].title").value("March event"));

        // the format the table shows (LocalDateTime#toString)
        mockMvc.perform(get("/administrator/events/data").param("search[value]", "2031-04-02T19:30"))
                .andExpect(jsonPath("$.recordsFiltered").value(1))
                .andExpect(jsonPath("$.data[0].title").value("April event"));

        mockMvc.perform(get("/administrator/events/data").param("search[value]", "2031"))
                .andExpect(jsonPath("$.recordsFiltered").value(2));
    }

    @Test
    public void testDataRejectsInvalidPaging() throws Exception {
        mockMvc.perform(get("/administrator/events/data").param("length", "-1"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/administrator/events/data").param("length", "500"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/administrator/events/data").param("start", "-50"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/administrator/events/data").param("start", "25").param("length", "50"))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void testDataProgressMatchesEventForZeroTarget() throws Exception {
        Event event = this.createEventAt("Zero target", LocalDateTime.now().plusDays(1), "BEHEER");
        event.setTarget(0);
        eventRepository.saveAndFlush(event);
        this.linkProduct(event, 4, 0);

        mockMvc.perform(get("/administrator/events/data"))
                .andExpect(jsonPath("$.data[0].soldProgress").value(event.calcSoldProgress()))
                .andExpect(jsonPath("$.data[0].reservedProgress").value(event.calcReservedProcess()));
    }

    private Event createEventAt(String title, LocalDateTime start, String organizedBy) {
        Event event = this.createEvent();
        event.setTitle(title);
        // Postgres keeps microseconds, LocalDateTime.now() on Linux has nanoseconds: truncate so the value that is read
        // back from the database equals the one in memory.
        LocalDateTime truncated = start.truncatedTo(ChronoUnit.SECONDS);
        event.setStart(truncated);
        event.setEnding(truncated.plusHours(1));
        event.setOrganizedBy(organizedBy);
        return eventRepository.saveAndFlush(event);
    }

    private void linkProduct(Event event, int sold, int reserved) {
        Product product = this.createProduct();
        product.setSold(sold);
        product.setReserved(reserved);
        event.addProduct(product);
        productRepository.saveAndFlush(product);
        eventRepository.saveAndFlush(event);
    }

    @Test
    public void testView() throws Exception {
        Event event = this.createEvent();

        mockMvc.perform(get("/administrator/events/view/" + event.getKey()))
                .andExpect(status().is2xxSuccessful())
                .andExpect(view().name("admin/events/view"))
                .andExpect(model().attribute("event", event))
                .andExpect(model().attributeExists("attendance", "revenue"))
                .andExpect(content().string(containsString("nav-tabs")));
    }

    @Test
    public void testViewLinkOnlyEventOffersLink() throws Exception {
        Event event = this.createEvent();
        event.setPublished(EventStatus.UNLISTED);
        eventRepository.saveAndFlush(event);

        mockMvc.perform(get("/administrator/events/view/" + event.getKey()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Link only")))
                .andExpect(content().string(containsString("Copy link")))
                .andExpect(content().string(containsString("View in webshop")));
    }

    @Test
    public void testViewNotPublishedEventHasPreviewLinkOnly() throws Exception {
        Event event = this.createEvent();

        mockMvc.perform(get("/administrator/events/view/" + event.getKey()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Buyers cannot open this event")))
                .andExpect(content().string(not(containsString("Copy link"))))
                .andExpect(content().string(not(containsString("View in webshop"))))
                .andExpect(content().string(containsString("Preview in webshop")));
    }

    @Test
    public void testCreateGetHasNoEventTabs() throws Exception {
        // A new event has no pages to link to yet.
        mockMvc.perform(get("/administrator/events/create/"))
                .andExpect(status().is2xxSuccessful())
                .andExpect(content().string(not(containsString("nav-tabs"))));
    }

    @Test
    public void testViewShowsSafeDescription() throws Exception {
        Event event = this.createEvent();
        event.setDescription("<p><strong>Bring a coat</strong></p><script>alert('x')</script><p onclick=\"alert('y')\">Hi</p>");
        eventRepository.saveAndFlush(event);

        mockMvc.perform(get("/administrator/events/view/" + event.getKey()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<strong>Bring a coat</strong>")))
                .andExpect(content().string(not(containsString("alert("))));
    }

    @Test
    public void testViewNotFound() throws Exception {
        mockMvc.perform(get("/administrator/events/view/not-found"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events"))
                .andExpect(flash().attribute("error", "Event with key not-found not found!"));
    }

    @Test
    public void testCreateGet() throws Exception {
        mockMvc.perform(get("/administrator/events/create/"))
                .andExpect(status().is2xxSuccessful())
                .andExpect(view().name("admin/events/event"))
                .andExpect(model().attributeExists("event"));
    }

    @Test
    public void testCreateGetAlreadySet() throws Exception {
        Event event = this.createEvent();
        mockMvc.perform(get("/administrator/events/create/").flashAttr("event", event))
                .andExpect(status().is2xxSuccessful())
                .andExpect(view().name("admin/events/event"))
                .andExpect(model().attribute("event", event));
    }

    @Test
    public void testCreatePost() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/create/")
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Events")
                                .param("shortDescription", "Short description")
                                .param("description", "Description")
                                .param("start", "2018-01-01T10:00")
                                .param("ending", "2018-01-01T11:00")
                                .param("target", "100")
                                .param("maxSold", "100")
                                .sessionAttr("event", new Event()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events"))
                .andExpect(flash().attribute("success", "Event Events has been created!"));
    }

    @Test
    public void testCreatePostIgnoresSubmittedKey() throws Exception {
        Event existing = this.createEvent();

        this.postCreateForm("Double", existing.getKey());

        List<Event> created = eventRepository.findAll().stream()
                .filter(event -> event.getTitle().equals("Double"))
                .collect(Collectors.toList());
        assertEquals(1, created.size());
        assertNotEquals(existing.getKey(), created.get(0).getKey());
        assertEquals(existing, eventService.getByKey(existing.getKey()));
    }

    @Test
    public void testCreatePostTwiceWithSameKey() throws Exception {
        String formKey = new Event().getKey();

        this.postCreateForm("Double", formKey);
        this.postCreateForm("Double", formKey);

        List<Event> created = eventRepository.findAll().stream()
                .filter(event -> event.getTitle().equals("Double"))
                .collect(Collectors.toList());
        assertEquals(2, created.size());
        assertNotEquals(created.get(0).getKey(), created.get(1).getKey());
        assertTrue(created.stream().noneMatch(event -> event.getKey().equals(formKey)));

        for (Event event : created) {
            mockMvc.perform(get("/administrator/events/view/" + event.getKey()))
                    .andExpect(status().is2xxSuccessful())
                    .andExpect(view().name("admin/events/view"))
                    .andExpect(model().attribute("event", event));
        }
    }

    @Test(expected = DataIntegrityViolationException.class)
    public void testEventKeyIsUnique() {
        Event existing = this.createEvent();

        Event duplicate = new Event();
        duplicate.setTitle("Duplicate");
        duplicate.setShortDescription("Short description");
        duplicate.setDescription("Description");
        duplicate.setStart(LocalDateTime.now());
        duplicate.setEnding(LocalDateTime.now().plusHours(1));
        duplicate.setTarget(10);
        duplicate.setKey(existing.getKey());

        eventRepository.saveAndFlush(duplicate);
    }

    private void postCreateForm(String title, String key) throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/create/")
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("key", key)
                                .param("title", title)
                                .param("shortDescription", "Short description")
                                .param("description", "Description")
                                .param("start", "2018-01-01T10:00")
                                .param("ending", "2018-01-01T11:00")
                                .param("target", "100")
                                .param("maxSold", "100"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events"))
                .andExpect(flash().attribute("success", "Event " + title + " has been created!"));
    }

    @Test
    public void testCreatePostMissingTitle() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/create/")
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("shortDescription", "Short description")
                                .param("description", "Description")
                                .param("start", "2018-01-01T10:00")
                                .param("ending", "2018-01-01T11:00")
                                .param("target", "100")
                                .param("maxSold", "100")
                                .sessionAttr("event", new Event()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events/create"))
                .andExpect(flash().attribute("error", "Title is required, and therefore should be filled in!"));
    }

    @Test
    public void testCreatePostMissingShortDescription() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/create/")
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Events")
                                .param("description", "Description")
                                .param("start", "2018-01-01T10:00")
                                .param("ending", "2018-01-01T11:00")
                                .param("target", "100")
                                .param("maxSold", "100")
                                .sessionAttr("event", new Event()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events/create"))
                .andExpect(flash().attribute("error", "Short description is required, and therefore should be filled in!"));
    }

    @Test
    public void testCreatePostMissingDescription() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/create/")
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Events")
                                .param("shortDescription", "Short description")
                                .param("start", "2018-01-01T10:00")
                                .param("ending", "2018-01-01T11:00")
                                .param("target", "100")
                                .param("maxSold", "100")
                                .sessionAttr("event", new Event()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events/create"))
                .andExpect(flash().attribute("error", "Description is required, and therefore should be filled in!"));
    }

    @Test
    public void testCreatePostMissingStart() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/create/")
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Events")
                                .param("shortDescription", "Short description")
                                .param("description", "Description")
                                .param("ending", "2018-01-01T11:00")
                                .param("target", "100")
                                .param("maxSold", "100")
                                .sessionAttr("event", new Event()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events/create"))
                .andExpect(flash().attribute("error", "Starting time is required, and therefore should be filled in!"));
    }

    @Test
    public void testCreatePostMissingEnd() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/create/")
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Events")
                                .param("shortDescription", "Short description")
                                .param("description", "Description")
                                .param("start", "2018-01-01T10:00")
                                .param("target", "100")
                                .param("maxSold", "100")
                                .sessionAttr("event", new Event()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events/create"))
                .andExpect(flash().attribute("error", "Ending time is required, and therefore should be filled in!"));
    }

    @Test
    public void testCreatePostMissingTarget() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/create/")
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Events")
                                .param("shortDescription", "Short description")
                                .param("description", "Description")
                                .param("start", "2018-01-01T10:00")
                                .param("ending", "2018-01-01T11:00")
                                .param("maxSold", "100")
                                .sessionAttr("event", new Event()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events/create"))
                .andExpect(flash().attribute("error", "Target is required, and therefore should be filled in!"));
    }

    @Test
    public void testCreatePostMissingMaxSoldLowerThenTarget() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/create/")
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Events")
                                .param("shortDescription", "Short description")
                                .param("description", "Description")
                                .param("start", "2018-01-01T10:00")
                                .param("ending", "2018-01-01T11:00")
                                .param("target", "100")
                                .param("maxSold", "80")
                                .sessionAttr("event", new Event()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events/create"))
                .andExpect(flash().attribute("error", "Limit should be greater or equal to the target!"));
    }

    @Test
    public void testCreatePostMissingEndBeforeStart() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/create/")
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Events")
                                .param("shortDescription", "Short description")
                                .param("description", "Description")
                                .param("start", "2018-01-01T10:00")
                                .param("ending", "2018-01-01T09:00")
                                .param("target", "100")
                                .param("maxSold", "100")
                                .sessionAttr("event", new Event()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events/create"))
                .andExpect(flash().attribute("error", "Starting time should be before the ending time"));
    }

    @Test
    public void testEditGet() throws Exception {
        Event event = this.createEvent();

        mockMvc.perform(get("/administrator/events/edit/" + event.getKey()))
                .andExpect(status().is2xxSuccessful())
                .andExpect(view().name("admin/events/event"))
                .andExpect(model().attribute("event", event))
                // The editor gets its icon file explicitly: it can't find it next to a script URL with a content hash.
                .andExpect(content().string(containsString("svgPath: \"\\/webjars\\/trumbowyg\\/dist\\/ui\\/icons")));
    }

    @Test
    public void testEditGetNotFound() throws Exception {
        mockMvc.perform(get("/administrator/events/edit/not-found"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events"))
                .andExpect(flash().attribute("error", "Event with key not-found not found!"));
    }

    @Test
    public void testEditPost() throws Exception {
        Event event = this.createEvent();

        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/edit/" + event.getKey())
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Symposium")
                                .param("shortDescription", "Short description of Symposium")
                                .param("description", "Description of Symposium")
                                .param("start", "2018-01-01T10:00")
                                .param("ending", "2018-01-01T11:00")
                                .param("target", "100")
                                .param("maxSold", "100")
                                .sessionAttr("event", new Event()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events/view/" + event.getKey()))
                .andExpect(flash().attribute("success", "Event changes saved!"));

        Event test = eventService.getByKey(event.getKey());
        assertEquals("Symposium", test.getTitle());
        assertEquals("Short description of Symposium", test.getShortDescription());
        assertEquals("Description of Symposium", test.getDescription());
        assertEquals(LocalDateTime.of(2018,1,1,10,0), test.getStart());
        assertEquals(LocalDateTime.of(2018,1,1,11,0), test.getEnding());
        assertEquals(Integer.valueOf(100), test.getMaxSold());
        assertEquals(Integer.valueOf(100), test.getTarget());
    }

    @Test
    public void testEditPostLinkOnly() throws Exception {
        Event event = this.createEvent();

        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/edit/" + event.getKey())
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Symposium")
                                .param("shortDescription", "Short description of Symposium")
                                .param("description", "Description of Symposium")
                                .param("start", "2018-01-01T10:00")
                                .param("ending", "2018-01-01T11:00")
                                .param("target", "100")
                                .param("maxSold", "100")
                                .param("published", "UNLISTED")
                                .sessionAttr("event", new Event()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("success", "Event changes saved!"));

        assertEquals(EventStatus.UNLISTED, eventService.getByKey(event.getKey()).getPublished());
    }

    @Test
    public void testEditPostMissingTitle() throws Exception {
        Event event = this.createEvent();

        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/edit/" + event.getKey())
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "")
                                .param("shortDescription", "Short description of Symposium")
                                .param("description", "Description of Symposium")
                                .param("start", "2018-01-01T10:00")
                                .param("ending", "2018-01-01T11:00")
                                .param("target", "100")
                                .param("maxSold", "100")
                                .sessionAttr("event", new Event()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events/edit/" + event.getKey()))
                .andExpect(flash().attribute("error", "Title is required, and therefore should be filled in!"));
    }

    @Test
    public void testEditPostMissingShortDescription() throws Exception {
        Event event = this.createEvent();

        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/edit/" + event.getKey())
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Events")
                                .param("description", "Description")
                                .param("start", "2018-01-01T10:00")
                                .param("ending", "2018-01-01T11:00")
                                .param("target", "100")
                                .param("maxSold", "100")
                                .sessionAttr("event", new Event()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events/edit/" + event.getKey()))
                .andExpect(flash().attribute("error", "Short description is required, and therefore should be filled in!"));
    }

    @Test
    public void testEditPostMissingDescription() throws Exception {
        Event event = this.createEvent();

        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/edit/" + event.getKey())
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Events")
                                .param("shortDescription", "Short description")
                                .param("start", "2018-01-01T10:00")
                                .param("ending", "2018-01-01T11:00")
                                .param("target", "100")
                                .param("maxSold", "100")
                                .sessionAttr("event", new Event()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events/edit/" + event.getKey()))
                .andExpect(flash().attribute("error", "Description is required, and therefore should be filled in!"));
    }

    @Test
    public void testEditPostMissingStart() throws Exception {
        Event event = this.createEvent();

        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/edit/" + event.getKey())
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Events")
                                .param("shortDescription", "Short description")
                                .param("description", "Description")
                                .param("ending", "2018-01-01T11:00")
                                .param("target", "100")
                                .param("maxSold", "100")
                                .sessionAttr("event", new Event()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events/edit/" + event.getKey()))
                .andExpect(flash().attribute("error", "Starting time is required, and therefore should be filled in!"));
    }

    @Test
    public void testEditPostMissingEnd() throws Exception {
        Event event = this.createEvent();

        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/edit/" + event.getKey())
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Events")
                                .param("shortDescription", "Short description")
                                .param("description", "Description")
                                .param("start", "2018-01-01T10:00")
                                .param("target", "100")
                                .param("maxSold", "100")
                                .sessionAttr("event", new Event()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events/edit/" + event.getKey()))
                .andExpect(flash().attribute("error", "Ending time is required, and therefore should be filled in!"));
    }

    @Test
    public void testEditPostMissingTarget() throws Exception {
        Event event = this.createEvent();

        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/edit/" + event.getKey())
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Events")
                                .param("shortDescription", "Short description")
                                .param("description", "Description")
                                .param("start", "2018-01-01T10:00")
                                .param("ending", "2018-01-01T11:00")
                                .param("maxSold", "100")
                                .sessionAttr("event", new Event()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events/edit/" + event.getKey()))
                .andExpect(flash().attribute("error", "Target is required, and therefore should be filled in!"));
    }

    @Test
    public void testEditPostMissingMaxSoldLowerThenTarget() throws Exception {
        Event event = this.createEvent();

        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/edit/" + event.getKey())
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Events")
                                .param("shortDescription", "Short description")
                                .param("description", "Description")
                                .param("start", "2018-01-01T10:00")
                                .param("ending", "2018-01-01T11:00")
                                .param("target", "100")
                                .param("maxSold", "80")
                                .sessionAttr("event", new Event()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events/edit/" + event.getKey()))
                .andExpect(flash().attribute("error", "Limit should be greater or equal to the target!"));
    }

    @Test
    public void testOverview() throws Exception {
        Event event = this.createEvent();

        mockMvc.perform(get("/administrator/events/overview/" + event.getKey()))
                .andExpect(status().is2xxSuccessful())
                .andExpect(view().name("admin/events/overview"))
                .andExpect(model().attribute("event", event))
                .andExpect(model().attributeExists("tickets"));
    }

    @Test
    public void testOverviewNotFound() throws Exception {
        mockMvc.perform(get("/administrator/events/overview/not-found"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events"))
                .andExpect(flash().attribute("error", "Event with key not-found not found!"));
    }

    @Test
    public void testDelete() throws Exception {
        Event event = this.createEvent();

        mockMvc.perform(get("/administrator/events/delete/" + event.getKey()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events"))
                .andExpect(flash().attribute("success", "Event " + event.getTitle() + " has been deleted!"));
    }

    @Test
    public void testDeleteNotFound() throws Exception {
        mockMvc.perform(get("/administrator/events/delete/not-found"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events"))
                .andExpect(flash().attribute("error", "Event with key not-found not found!"));
    }

    @Test
    public void testCreateGetDefaultsReminderTo24Hours() throws Exception {
        mockMvc.perform(get("/administrator/events/create"))
                .andExpect(status().is2xxSuccessful())
                .andExpect(content().string(containsString("<option value=\"24\" selected=\"selected\">24 hours before</option>")))
                .andExpect(content().string(containsString("<option value=\"\">No reminder</option>")));
    }

    @Test
    public void testCreatePostSavesReminderHoursBefore() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/create/")
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Reminder event")
                                .param("shortDescription", "Short description")
                                .param("description", "Description")
                                .param("start", "2018-01-01T10:00")
                                .param("ending", "2018-01-01T11:00")
                                .param("target", "100")
                                .param("reminderHoursBefore", "6")
                                // Never taken from the form.
                                .param("reminderSentAt", "2018-01-01T09:00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events"));

        Event created = eventRepository.findAll().stream()
                .filter(event -> event.getTitle().equals("Reminder event"))
                .findFirst().orElseThrow();
        assertEquals(Integer.valueOf(6), created.getReminderHoursBefore());
        assertNull(created.getReminderSentAt());
    }

    @Test
    public void testEditPostSavesReminderHoursBefore() throws Exception {
        Event event = this.createEvent();
        LocalDateTime sentAt = LocalDateTime.of(2017, 12, 31, 10, 0);
        event.setReminderSentAt(sentAt);
        eventRepository.saveAndFlush(event);

        this.postEditFormWithReminder(event, "48");
        assertEquals(Integer.valueOf(48), eventService.getByKey(event.getKey()).getReminderHoursBefore());

        mockMvc.perform(get("/administrator/events/edit/" + event.getKey()))
                .andExpect(status().is2xxSuccessful())
                .andExpect(content().string(containsString("<option value=\"48\" selected=\"selected\">48 hours before</option>")));

        // "No reminder" posts an empty value.
        this.postEditFormWithReminder(event, "");
        Event updated = eventService.getByKey(event.getKey());
        assertNull(updated.getReminderHoursBefore());
        // The moment the reminder was sent is kept: the form does not manage it.
        assertEquals(sentAt, updated.getReminderSentAt());
    }

    @Test
    public void testEditPostRejectsUnofferedReminder() throws Exception {
        Event event = this.createEvent();

        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/edit/" + event.getKey())
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Symposium")
                                .param("shortDescription", "Short description of Symposium")
                                .param("description", "Description of Symposium")
                                .param("start", "2018-01-01T10:00")
                                .param("ending", "2018-01-01T11:00")
                                .param("target", "100")
                                .param("reminderHoursBefore", "-5"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events/edit/" + event.getKey()))
                .andExpect(flash().attribute("error", "Reminder should be one of the offered options."));
    }

    private void postEditFormWithReminder(Event event, String reminderHoursBefore) throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/edit/" + event.getKey())
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Symposium")
                                .param("shortDescription", "Short description of Symposium")
                                .param("description", "Description of Symposium")
                                .param("start", "2018-01-01T10:00")
                                .param("ending", "2018-01-01T11:00")
                                .param("target", "100")
                                .param("reminderHoursBefore", reminderHoursBefore)
                                .param("reminderSentAt", ""))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events/view/" + event.getKey()))
                .andExpect(flash().attribute("success", "Event changes saved!"));
    }
}