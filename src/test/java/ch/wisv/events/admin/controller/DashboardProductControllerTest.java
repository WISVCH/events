package ch.wisv.events.admin.controller;

import ch.wisv.events.ControllerTest;
import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.product.Product;
import static org.hamcrest.Matchers.any;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class DashboardProductControllerTest extends ControllerTest {

    @Test
    public void testIndex() throws Exception {
        Product product = this.createProduct();
        productRepository.saveAndFlush(product);

        // Rows are no longer rendered server-side; the page loads them from /administrator/products/data.
        mockMvc.perform(get("/administrator/products"))
                .andExpect(status().is2xxSuccessful())
                .andExpect(view().name("admin/products/index"))
                .andExpect(model().attributeDoesNotExist("products"));
    }

    @Test
    public void testDataChildProductsShareParentStock() throws Exception {
        Product parent = this.createProductWith("Parent", 2.5d, 3, 0, 10);
        Product child = this.createProductWith("Child one", 2.5d, 2, 1, 99);
        child.setParentProduct(parent);
        productRepository.saveAndFlush(child);
        Product otherChild = this.createProductWith("Child two", 2.5d, 1, 0, null);
        otherChild.setParentProduct(parent);
        productRepository.saveAndFlush(otherChild);

        // default order: title ascending. Every product of the pool shows the parent's numbers: 3 + 2 + 1 of 10.
        mockMvc.perform(get("/administrator/products/data").param("draw", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.draw").value(4))
                .andExpect(jsonPath("$.recordsTotal").value(3))
                .andExpect(jsonPath("$.recordsFiltered").value(3))
                .andExpect(jsonPath("$.data[0].title").value("Child one"))
                .andExpect(jsonPath("$.data[0].key").value(child.getKey()))
                .andExpect(jsonPath("$.data[0].totalSold").value(6))
                .andExpect(jsonPath("$.data[0].reserved").value(1))
                .andExpect(jsonPath("$.data[0].maxSold").value("10"))
                .andExpect(jsonPath("$.data[0].progress").value(60.0))
                .andExpect(jsonPath("$.data[0].progressLabel").value("60.0%"))
                .andExpect(jsonPath("$.data[1].title").value("Child two"))
                .andExpect(jsonPath("$.data[1].totalSold").value(6))
                .andExpect(jsonPath("$.data[1].maxSold").value("10"))
                .andExpect(jsonPath("$.data[2].title").value("Parent"))
                .andExpect(jsonPath("$.data[2].totalSold").value(6))
                .andExpect(jsonPath("$.data[2].reserved").value(0))
                .andExpect(jsonPath("$.data[2].maxSold").value("10"))
                .andExpect(jsonPath("$.data[2].progress").value(60.0));
    }

    @Test
    public void testDataFormatsLikeTheOldTable() throws Exception {
        this.createProductWith("Unlimited", 1234.5d, 7, 0, null);
        this.createProductWith("Not sold", 0d, 0, 0, 20);
        this.createProductWith("Over sold", 3d, 30, 0, 20);

        mockMvc.perform(get("/administrator/products/data"))
                .andExpect(jsonPath("$.data[0].title").value("Not sold"))
                .andExpect(jsonPath("$.data[0].cost").value("€ 0,00"))
                .andExpect(jsonPath("$.data[0].progress").value(0.0))
                .andExpect(jsonPath("$.data[1].title").value("Over sold"))
                .andExpect(jsonPath("$.data[1].progress").value(150.0))
                .andExpect(jsonPath("$.data[2].title").value("Unlimited"))
                .andExpect(jsonPath("$.data[2].cost").value("€ 1.234,50"))
                .andExpect(jsonPath("$.data[2].maxSold").value("No limit"))
                .andExpect(jsonPath("$.data[2].progress").value(100.0))
                .andExpect(jsonPath("$.data[2].progressLabel").value("100.0%"));
    }

    @Test
    public void testDataPagingAndSortByCost() throws Exception {
        for (int i = 0; i < 5; i++) {
            this.createProductWith("Product " + i, (double) (5 - i), 0, 0, null);
        }

        mockMvc.perform(get("/administrator/products/data")
                        .param("start", "2").param("length", "2")
                        .param("order[0][column]", "2").param("order[0][dir]", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recordsTotal").value(5))
                .andExpect(jsonPath("$.recordsFiltered").value(5))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].title").value("Product 2"))
                .andExpect(jsonPath("$.data[1].title").value("Product 1"));
    }

    @Test
    public void testDataSearchTitleWordsMustAllMatch() throws Exception {
        this.createProductWith("Gala ticket member", 10d, 0, 0, null);
        this.createProductWith("Gala ticket guest", 15d, 0, 0, null);
        this.createProductWith("Symposium 100%", 0d, 0, 0, null);

        mockMvc.perform(get("/administrator/products/data").param("search[value]", "GUEST gala"))
                .andExpect(jsonPath("$.recordsTotal").value(3))
                .andExpect(jsonPath("$.recordsFiltered").value(1))
                .andExpect(jsonPath("$.data[0].title").value("Gala ticket guest"));

        mockMvc.perform(get("/administrator/products/data").param("search[value]", "\"ticket member\""))
                .andExpect(jsonPath("$.recordsFiltered").value(1))
                .andExpect(jsonPath("$.data[0].title").value("Gala ticket member"));

        // LIKE wildcards are searched literally
        mockMvc.perform(get("/administrator/products/data").param("search[value]", "%"))
                .andExpect(jsonPath("$.recordsFiltered").value(1))
                .andExpect(jsonPath("$.data[0].title").value("Symposium 100%"));
    }

    @Test
    public void testDataRejectsInvalidPaging() throws Exception {
        mockMvc.perform(get("/administrator/products/data").param("length", "0"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/administrator/products/data").param("start", "10").param("length", "50"))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void testDataUpcomingAndPastByEventDate() throws Exception {
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        Event past = this.createEventBetween("Old gala", now.minusDays(10), now.minusDays(10).plusHours(4));
        Event soon = this.createEventBetween("Lunch lecture", now.plusDays(2), now.plusDays(2).plusHours(1));
        Event later = this.createEventBetween("Symposium", now.plusMonths(2), now.plusMonths(2).plusHours(8));
        this.createProductForEvent("Gala ticket", past);
        this.createProductForEvent("Lunch ticket", soon);
        this.createProductForEvent("Symposium ticket", later);
        this.createProductWith("Loose product", 1d, 0, 0, null);

        // Upcoming: products of events that have not ended, soonest event first (as the page asks for it).
        mockMvc.perform(get("/administrator/products/data").param("period", "upcoming")
                        .param("order[0][column]", "1").param("order[0][dir]", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recordsFiltered").value(2))
                .andExpect(jsonPath("$.data[0].title").value("Lunch ticket"))
                .andExpect(jsonPath("$.data[0].eventTitle").value("Lunch lecture"))
                .andExpect(jsonPath("$.data[0].eventTiming").value("Within a week"))
                .andExpect(jsonPath("$.data[1].title").value("Symposium ticket"));

        // Past: products of ended events.
        mockMvc.perform(get("/administrator/products/data").param("period", "past"))
                .andExpect(jsonPath("$.recordsFiltered").value(1))
                .andExpect(jsonPath("$.data[0].title").value("Gala ticket"));

        // All: also the product without an event.
        mockMvc.perform(get("/administrator/products/data").param("period", "all"))
                .andExpect(jsonPath("$.recordsFiltered").value(4));
    }

    private Event createEventBetween(String title, LocalDateTime start, LocalDateTime ending) {
        Event event = this.createEvent();
        event.setTitle(title);
        event.setStart(start);
        event.setEnding(ending);
        return eventRepository.saveAndFlush(event);
    }

    private Product createProductForEvent(String title, Event event) {
        Product product = this.createProductWith(title, 5d, 0, 0, null);
        product.setEvent(event);
        return productRepository.saveAndFlush(product);
    }

    private Product createProductWith(String title, double cost, int sold, int reserved, Integer maxSold) {
        Product product = this.createProduct();
        product.setTitle(title);
        product.setCost(cost);
        product.setMaxSold(maxSold);
        productRepository.saveAndFlush(product);
        this.setProductCounters(product, sold, reserved);
        return product;
    }

    @Test
    public void testView() throws Exception {
        Product product = this.createProduct();
        productRepository.saveAndFlush(product);

        mockMvc.perform(get("/administrator/products/view/" + product.getKey()))
                .andExpect(status().is2xxSuccessful())
                .andExpect(view().name("admin/products/view"))
                .andExpect(model().attribute("product", product));
    }

    @Test
    public void testProductPagesShowTabsAndEvent() throws Exception {
        Event event = this.createEvent();
        Product product = this.createProduct();
        product.setEvent(event);
        // As loaded from the database (the edit page checks whether it has child products).
        product.setChildProducts(new java.util.ArrayList<>());
        productRepository.saveAndFlush(product);

        // Details, edit and sold tickets share a header with tabs and a link to the product's event.
        for (String page : new String[] {"view", "edit", "overview"}) {
            mockMvc.perform(get("/administrator/products/" + page + "/" + product.getKey()))
                    .andExpect(status().is2xxSuccessful())
                    .andExpect(content().string(containsString("Sold tickets")))
                    .andExpect(content().string(containsString("/administrator/events/view/" + event.getKey())));
        }
    }

    @Test
    public void testViewNotFound() throws Exception {
        Product product = this.createProduct();
        productRepository.saveAndFlush(product);

        mockMvc.perform(get("/administrator/products/view/not-found"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/products"))
                .andExpect(flash().attribute("error", "Product with key not-found not found!"));
    }

    @Test
    public void testCreateGet() throws Exception {
        mockMvc.perform(get("/administrator/products/create"))
                .andExpect(status().is2xxSuccessful())
                .andExpect(view().name("admin/products/product"))
                .andExpect(model().attribute("product", any(Product.class)));
    }

    @Test
    public void testCreateGetModelAlreadySet() throws Exception {
        Product product = this.createProduct();

        mockMvc.perform(
                get("/administrator/products/create").flashAttr("product", product))
                .andExpect(status().is2xxSuccessful())
                .andExpect(view().name("admin/products/product"))
                .andExpect(model().attribute("product", product));
    }

    @Test
    public void testCreatePostMissingTitle() throws Exception {
        Product product = new Product();

        mockMvc.perform(post("/administrator/products/create")
                                .param("title", "")
                                .param("sellStart", "2018-01-02T16:00")
                                .param("sellEnd", "2018-01-02T17:00")
                                .param("cost", "1.50")
                                .param("vatRate", "VAT_HIGH")
                                .param("maxSoldPerCustomer", "1")
                                .sessionAttr("product", product))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/products/create"))
                .andExpect(flash().attribute("error", "Title is required, and therefore should be filled in!"));
    }

    @Test
    public void testCreatePostMissingSellStart() throws Exception {
        Product product = new Product();

        mockMvc.perform(post("/administrator/products/create")
                                .param("title", "Product")
                                .param("sellEnd", "2018-01-02T17:00")
                                .param("cost", "1.50")
                                .param("vatRate", "VAT_HIGH")
                                .param("maxSoldPerCustomer", "1")
                                .sessionAttr("product", product))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/products/create"))
                .andExpect(flash().attribute("error", "Starting date for selling should be before the ending time"));
    }

    @Test
    public void testCreatePostMissingSellEndBeforeSellStart() throws Exception {
        Product product = new Product();

        mockMvc.perform(post("/administrator/products/create")
                                .param("title", "Product")
                                .param("sellStart", "2018-01-02T18:00")
                                .param("sellEnd", "2018-01-02T17:00")
                                .param("cost", "1.50")
                                .param("vatRate", "VAT_HIGH")
                                .param("maxSoldPerCustomer", "1")
                                .sessionAttr("product", product))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/products/create"))
                .andExpect(flash().attribute("error", "Starting date for selling should be before the ending time"));
    }

    @Test
    public void testCreatePostMissingCost() throws Exception {
        Product product = new Product();

        mockMvc.perform(post("/administrator/products/create")
                                .param("title", "Product")
                                .param("sellStart", "2018-01-02T16:00")
                                .param("sellEnd", "2018-01-02T17:00")
                                .param("cost", "")
                                .param("vatRate", "VAT_HIGH")
                                .param("maxSoldPerCustomer", "1")
                                .sessionAttr("product", product))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/products/create"))
                .andExpect(flash().attribute("error", "Price is required, and therefore should be filled in!"));
    }

    @Test
    public void testCreatePostMissingVatRate() throws Exception {
        Product product = new Product();

        mockMvc.perform(post("/administrator/products/create")
                        .param("title", "Product")
                        .param("sellStart", "2018-01-02T16:00")
                        .param("sellEnd", "2018-01-02T17:00")
                        .param("cost", "1.50")
                        .param("vatRate", "")
                        .param("maxSoldPerCustomer", "1")
                        .sessionAttr("product", product))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/products/create"))
                .andExpect(flash().attribute("error", "VAT rate is required, and therefore should be filled in!"));
    }

    @Test
    public void testCreatePostMissingMaxSoldPerCustomerToHigh() throws Exception {
        Product product = new Product();

        mockMvc.perform(post("/administrator/products/create")
                                .param("title", "Product")
                                .param("sellStart", "2018-01-02T16:00")
                                .param("sellEnd", "2018-01-02T17:00")
                                .param("cost", "1.50")
                                .param("vatRate", "VAT_HIGH")
                                .param("maxSoldPerCustomer", "26")
                                .sessionAttr("product", product))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/products/create"))
                .andExpect(flash().attribute("error", "Max sold per customer should be between 1 and 25!"));
    }

    @Test
    public void testCreatePostMissingMaxSoldPerCustomerToLow() throws Exception {
        Product product = new Product();

        mockMvc.perform(post("/administrator/products/create")
                                .param("title", "Product")
                                .param("sellStart", "2018-01-02T16:00")
                                .param("sellEnd", "2018-01-02T17:00")
                                .param("cost", "1.50")
                                .param("vatRate", "VAT_HIGH")
                                .param("maxSoldPerCustomer", "0")
                                .sessionAttr("product", product))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/products/create"))
                .andExpect(flash().attribute("error", "Max sold per customer should be between 1 and 25!"));
    }

    @Test
    public void testCreatePost() throws Exception {
        Product product = new Product();

        mockMvc.perform(post("/administrator/products/create")
                                .param("title", "Product")
                                .param("sellStart", "2018-01-02T16:00")
                                .param("sellEnd", "2018-01-02T17:00")
                                .param("cost", "1.50")
                                .param("vatRate", "VAT_HIGH")
                                .param("maxSoldPerCustomer", "1")
                                .sessionAttr("product", product))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/administrator/products/view/*"))
                .andExpect(flash().attribute("success", "Product with title Product has been created!"));
    }

    @Test
    public void testEditGet() throws Exception {
        Product product = this.createProduct();
        productRepository.saveAndFlush(product);

        mockMvc.perform(get("/administrator/products/edit/" + product.getKey()))
                .andExpect(status().is2xxSuccessful())
                .andExpect(view().name("admin/products/product"))
                .andExpect(model().attribute("product", product));
    }

    @Test
    public void testEditGetNotFound() throws Exception {
        Product product = this.createProduct();
        productRepository.saveAndFlush(product);

        mockMvc.perform(get("/administrator/products/edit/not-found"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/products"))
                .andExpect(flash().attribute("error", "Product with key not-found not found!"));
    }

    @Test
    public void testEditPostMissingTitle() throws Exception {
        Product product = this.createProduct();
        productRepository.saveAndFlush(product);

        mockMvc.perform(post("/administrator/products/edit/" + product.getKey())
                                .param("title", "")
                                .param("sellStart", "2018-01-02T16:00")
                                .param("sellEnd", "2018-01-02T17:00")
                                .param("cost", "1.50")
                                .param("maxSoldPerCustomer", "1")
                                .sessionAttr("product", product))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/products/edit/" + product.getKey()))
                .andExpect(flash().attribute("error", "Title is required, and therefore should be filled in!"));
    }

    @Test
    public void testEditPostMissingSellStart() throws Exception {
        Product product = this.createProduct();
        productRepository.saveAndFlush(product);

        mockMvc.perform(post("/administrator/products/edit/" + product.getKey())
                                .param("title", "Product")
                                .param("sellEnd", "2018-01-02T17:00")
                                .param("cost", "1.50")
                                .param("maxSoldPerCustomer", "1")
                                .sessionAttr("product", product))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/products/edit/" + product.getKey()))
                .andExpect(flash().attribute("error", "Starting date for selling is required, and therefore should be filled in!"));
    }

    @Test
    public void testEditPostMissingSellEndBeforeSellStart() throws Exception {
        Product product = this.createProduct();
        productRepository.saveAndFlush(product);

        mockMvc.perform(post("/administrator/products/edit/" + product.getKey())
                                .param("title", "Product")
                                .param("sellStart", "2018-01-02T18:00")
                                .param("sellEnd", "2018-01-02T17:00")
                                .param("cost", "1.50")
                                .param("maxSoldPerCustomer", "1")
                                .sessionAttr("product", product))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/products/edit/" + product.getKey()))
                .andExpect(flash().attribute("error", "Starting date for selling should be before the ending time"));
    }

    @Test
    public void testEditPostMissingCost() throws Exception {
        Product product = this.createProduct();
        productRepository.saveAndFlush(product);

        mockMvc.perform(post("/administrator/products/edit/" + product.getKey())
                                .param("title", "Product")
                                .param("sellStart", "2018-01-02T16:00")
                                .param("sellEnd", "2018-01-02T17:00")
                                .param("cost", "")
                                .param("maxSoldPerCustomer", "1")
                                .sessionAttr("product", product))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/products/edit/" + product.getKey()))
                .andExpect(flash().attribute("error", "Price is required, and therefore should be filled in!"));
    }

    @Test
    public void testEditPostMissingMaxSoldPerCustomerToHigh() throws Exception {
        Product product = this.createProduct();
        productRepository.saveAndFlush(product);

        mockMvc.perform(post("/administrator/products/edit/" + product.getKey())
                                .param("title", "Product")
                                .param("sellStart", "2018-01-02T16:00")
                                .param("sellEnd", "2018-01-02T17:00")
                                .param("cost", "1.50")
                                .param("maxSoldPerCustomer", "26")
                                .sessionAttr("product", product))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/products/edit/" + product.getKey()))
                .andExpect(flash().attribute("error", "Max sold per customer should be between 1 and 25!"));
    }

    @Test
    public void testEditPostMissingMaxSoldPerCustomerToLow() throws Exception {
        Product product = this.createProduct();
        productRepository.saveAndFlush(product);

        mockMvc.perform(post("/administrator/products/edit/" + product.getKey())
                                .param("title", "Product")
                                .param("sellStart", "2018-01-02T16:00")
                                .param("sellEnd", "2018-01-02T17:00")
                                .param("cost", "1.50")
                                .param("maxSoldPerCustomer", "0")
                                .sessionAttr("product", product))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/products/edit/" + product.getKey()))
                .andExpect(flash().attribute("error", "Max sold per customer should be between 1 and 25!"));
    }

    @Test
    public void testEditPost() throws Exception {
        Product product = this.createProduct();
        productRepository.saveAndFlush(product);

        mockMvc.perform(post("/administrator/products/edit/" + product.getKey())
                                .param("title", "Product")
                                .param("sellStart", "2018-01-02T16:00")
                                .param("sellEnd", "2018-01-02T17:00")
                                .param("cost", "1.50")
                                .param("maxSoldPerCustomer", "1")
                                .sessionAttr("product", product))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/products/view/" + product.getKey()))
                .andExpect(flash().attribute("success", "Product changes have been saved!"));
    }

    @Test
    public void testEditFromEventReturnsToTheEvent() throws Exception {
        Product product = this.createProduct();
        productRepository.saveAndFlush(product);
        Event event = this.createEvent();

        mockMvc.perform(get("/administrator/products/edit/" + product.getKey()).param("returnTo", event.getKey()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("returnToEvent", event));

        mockMvc.perform(post("/administrator/products/edit/" + product.getKey())
                                .param("title", "Product")
                                .param("sellStart", "2018-01-02T16:00")
                                .param("sellEnd", "2018-01-02T17:00")
                                .param("cost", "1.50")
                                .param("maxSoldPerCustomer", "1")
                                .param("returnTo", event.getKey()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events/edit/" + event.getKey()))
                .andExpect(flash().attribute("success", "Ticket \"Product\" has been saved."));
    }

    @Test
    public void testEditIgnoresUnknownReturnTo() throws Exception {
        Product product = this.createProduct();
        productRepository.saveAndFlush(product);

        // Only an existing event's key is followed, so returnTo can't send people elsewhere.
        mockMvc.perform(post("/administrator/products/edit/" + product.getKey())
                                .param("title", "Product")
                                .param("sellStart", "2018-01-02T16:00")
                                .param("sellEnd", "2018-01-02T17:00")
                                .param("cost", "1.50")
                                .param("maxSoldPerCustomer", "1")
                                .param("returnTo", "//evil.example"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/products/view/" + product.getKey()));
    }

    @Test
    public void testDeletePost() throws Exception {
        Product product = this.createProduct();
        productRepository.saveAndFlush(product);

        mockMvc.perform(post("/administrator/products/delete/" + product.getKey()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/products"))
                .andExpect(flash().attribute("success", "Product Product product has been deleted!"));
    }

    @Test
    public void testDeletePostNotFound() throws Exception {
        mockMvc.perform(post("/administrator/products/delete/not-found"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/products"))
                .andExpect(flash().attribute("error", "Product with key not-found not found!"));
    }

    @Test
    public void testDeletePostLinkedProduct() throws Exception {
        Product product = this.createProduct();
        product.setLinked(true);
        productRepository.saveAndFlush(product);

        mockMvc.perform(post("/administrator/products/delete/" + product.getKey()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/products/view/" + product.getKey()))
                .andExpect(flash().attribute("error", "Product Product product is still part of an event or another "
                        + "product. Remove it there first, then delete it."));
    }

    @Test
    public void testDeleteGetIsNotAllowed() throws Exception {
        Product product = this.createProduct();
        productRepository.saveAndFlush(product);

        mockMvc.perform(get("/administrator/products/delete/" + product.getKey()))
                .andExpect(status().isMethodNotAllowed());
    }


    @Test
    public void testOverviewGet() throws Exception {
        Product product = this.createProduct();
        productRepository.saveAndFlush(product);

        mockMvc.perform(get("/administrator/products/overview/" + product.getKey()))
                .andExpect(status().is2xxSuccessful())
                .andExpect(view().name("admin/products/overview"))
                .andExpect(model().attributeExists("tickets"))
                .andExpect(model().attribute("product", product));
    }

    @Test
    public void testOverviewGetNotFound() throws Exception {
        mockMvc.perform(get("/administrator/products/overview/not-found"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/products"))
                .andExpect(flash().attribute("error", "Product with key not-found not found!"));
    }
}