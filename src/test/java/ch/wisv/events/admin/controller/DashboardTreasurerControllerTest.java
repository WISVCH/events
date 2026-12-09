package ch.wisv.events.admin.controller;

import ch.wisv.events.ControllerTest;
import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.model.customer.Customer;
import ch.wisv.events.core.model.order.Order;
import ch.wisv.events.core.model.order.OrderStatus;
import ch.wisv.events.core.model.product.Product;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;

import org.apache.commons.lang3.tuple.ImmutableTriple;
import org.apache.commons.lang3.tuple.Triple;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class DashboardTreasurerControllerTest extends ControllerTest {

    @Test
    public void testIndexOffersEachExport() throws Exception {
        mockMvc.perform(get("/administrator/treasurer"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/treasurer/hub"))
                .andExpect(content().string(containsString("href=\"/administrator/exact\"")))
                .andExpect(content().string(containsString("href=\"/administrator/salesexport/\"")))
                .andExpect(content().string(containsString("href=\"/administrator/treasurer/overview\"")));
    }

    @Test
    public void testExportPagesShowTreasurerTabs() throws Exception {
        for (String page : new String[] {"/administrator/exact", "/administrator/exact/settings",
                "/administrator/salesexport/", "/administrator/treasurer/overview"}) {
            mockMvc.perform(get(page))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("Monthly overview")))
                    .andExpect(content().string(containsString("nav-link active")));
        }
    }

    @Test
    public void testOverview() throws Exception {
        Product product = this.createProduct();
        Customer customer = this.createCustomer();
        Order order = this.createOrder(customer, ImmutableList.of(product), OrderStatus.PENDING, "test");
        orderService.updateOrderStatus(order, OrderStatus.PAID);

        Order order1 = this.createOrder(customer, ImmutableList.of(product), OrderStatus.PENDING, "test");
        orderService.updateOrderStatus(order1, OrderStatus.PAID);

        Map<LocalDate, Map<String, Triple<Double, Integer, String>>> map = new TreeMap<>();
        LocalDate date = order.getPaidAt().toLocalDate();
        map.put(LocalDate.of(date.getYear(), date.getMonthValue(), 1), ImmutableMap.of(product.title,
                new ImmutableTriple<>(product.cost, 2, product.vatRate.name())));

        mockMvc.perform(get("/administrator/treasurer/overview"))
                .andExpect(status().is2xxSuccessful())
                .andExpect(view().name("admin/treasurer/index"))
                .andExpect(model().attribute("productMap", map));
    }
}