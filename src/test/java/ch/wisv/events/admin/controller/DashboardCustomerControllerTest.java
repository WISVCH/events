package ch.wisv.events.admin.controller;

import ch.wisv.events.ControllerTest;
import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.model.customer.Customer;
import static org.hamcrest.Matchers.any;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class DashboardCustomerControllerTest extends ControllerTest {

    @Test
    public void testIndex() throws Exception {
        Customer customer = this.createCustomer();
        customerRepository.saveAndFlush(customer);

        // Rows are no longer rendered server-side; the page loads them from /administrator/customers/data.
        mockMvc.perform(get("/administrator/customers"))
                .andExpect(status().is2xxSuccessful())
                .andExpect(view().name("admin/customers/index"))
                .andExpect(model().attributeDoesNotExist("customers"));
    }

    @Test
    public void testDataReturnsCustomersSortedByName() throws Exception {
        Customer bravo = this.createCustomerWith("Bravo", "b@example.com", "WISVCH.2", true);
        this.createCustomerWith("Alpha", "z@example.com", null, false);
        this.createCustomerWith("Charlie", "a@example.com", "WISVCH.3", false);

        mockMvc.perform(get("/administrator/customers/data").param("draw", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.draw").value(2))
                .andExpect(jsonPath("$.recordsTotal").value(3))
                .andExpect(jsonPath("$.recordsFiltered").value(3))
                .andExpect(jsonPath("$.data[0].name").value("Alpha"))
                .andExpect(jsonPath("$.data[0].sub").doesNotExist())
                .andExpect(jsonPath("$.data[0].verifiedChMember").value(false))
                .andExpect(jsonPath("$.data[1].name").value("Bravo"))
                .andExpect(jsonPath("$.data[1].key").value(bravo.getKey()))
                .andExpect(jsonPath("$.data[1].email").value("b@example.com"))
                .andExpect(jsonPath("$.data[1].sub").value("WISVCH.2"))
                .andExpect(jsonPath("$.data[1].verifiedChMember").value(true))
                .andExpect(jsonPath("$.data[2].name").value("Charlie"));
    }

    @Test
    public void testDataPagingAndSortByEmail() throws Exception {
        for (int i = 0; i < 5; i++) {
            this.createCustomerWith("Customer " + i, (char) ('e' - i) + "@example.com", "WISVCH.1" + i, true);
        }

        mockMvc.perform(get("/administrator/customers/data")
                        .param("start", "2").param("length", "2")
                        .param("order[0][column]", "1").param("order[0][dir]", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recordsFiltered").value(5))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].email").value("c@example.com"))
                .andExpect(jsonPath("$.data[1].email").value("b@example.com"));
    }

    @Test
    public void testDataSearchByNameEmailAndSub() throws Exception {
        this.createCustomerWith("Christiaan Huygens", "christiaan@example.com", "WISVCH.100", true);
        this.createCustomerWith("Ada Lovelace", "ada@example.org", "WISVCH.200", true);

        mockMvc.perform(get("/administrator/customers/data").param("search[value]", "HUYGENS"))
                .andExpect(jsonPath("$.recordsTotal").value(2))
                .andExpect(jsonPath("$.recordsFiltered").value(1))
                .andExpect(jsonPath("$.data[0].name").value("Christiaan Huygens"));

        mockMvc.perform(get("/administrator/customers/data").param("search[value]", "example.org"))
                .andExpect(jsonPath("$.recordsFiltered").value(1))
                .andExpect(jsonPath("$.data[0].name").value("Ada Lovelace"));

        mockMvc.perform(get("/administrator/customers/data").param("search[value]", "wisvch.200"))
                .andExpect(jsonPath("$.recordsFiltered").value(1))
                .andExpect(jsonPath("$.data[0].name").value("Ada Lovelace"));

        // every word must match, but each may match a different column
        mockMvc.perform(get("/administrator/customers/data").param("search[value]", "ada wisvch.100"))
                .andExpect(jsonPath("$.recordsFiltered").value(0));
        mockMvc.perform(get("/administrator/customers/data").param("search[value]", "christiaan 100"))
                .andExpect(jsonPath("$.recordsFiltered").value(1));
    }

    @Test
    public void testDataRejectsInvalidPaging() throws Exception {
        mockMvc.perform(get("/administrator/customers/data").param("length", "201"))
                .andExpect(status().isBadRequest());
    }

    private Customer createCustomerWith(String name, String email, String sub, boolean verified) {
        Customer customer = new Customer();
        customer.setName(name);
        customer.setEmail(email);
        customer.setSub(sub);
        customer.setVerifiedChMember(verified);
        return customerRepository.saveAndFlush(customer);
    }

    @Test
    public void testView() throws Exception {
        Customer customer = this.createCustomer();
        customerRepository.saveAndFlush(customer);

        mockMvc.perform(get("/administrator/customers/view/" + customer.getKey()))
                .andExpect(status().is2xxSuccessful())
                .andExpect(view().name("admin/customers/view"))
                .andExpect(model().attribute("customer", customer));
    }

    @Test
    public void testViewNotFound() throws Exception {
        Customer customer = this.createCustomer();
        customerRepository.saveAndFlush(customer);

        mockMvc.perform(get("/administrator/customers/view/not-found"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/customers"))
                .andExpect(flash().attribute("error", "Customer with key not-found not found!"));
    }

    @Test
    public void testCreateGet() throws Exception {
        mockMvc.perform(get("/administrator/customers/create"))
                .andExpect(status().is2xxSuccessful())
                .andExpect(view().name("admin/customers/customer"))
                .andExpect(model().attribute("customer", any(Customer.class)));
    }

    @Test
    public void testCreateGetModelAlreadySet() throws Exception {
        Customer customer = this.createCustomer();
        mockMvc.perform(
                get("/administrator/customers/create").flashAttr("customer", customer))
                .andExpect(status().is2xxSuccessful())
                .andExpect(view().name("admin/customers/customer"))
                .andExpect(model().attribute("customer", customer));
    }

    @Test
    public void testCreatePostMissingName() throws Exception {
        Customer customer = new Customer();

        mockMvc.perform(post("/administrator/customers/create")
                                .param("name", "")
                                .param("email", "piet@hein.nl")
                                .param("rfidToken", "RF123456")
                                .sessionAttr("customer", customer))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/customers/create"))
                .andExpect(flash().attribute("error", "Name is empty, but a required field, so please fill in this field!"));
    }

    @Test
    public void testCreatePostMissingEmail() throws Exception {
        Customer customer = new Customer();

        mockMvc.perform(post("/administrator/customers/create")
                                .param("name", "Piet Hein")
                                .param("email", "")
                                .param("rfidToken", "RF123456")
                                .sessionAttr("customer", customer))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/customers/create"))
                .andExpect(flash().attribute("error", "Email is empty, but a required field, so please fill in this field!"));
    }

    @Test
    public void testCreatePostDoubleEmail() throws Exception {
        Customer customer = this.createCustomer();
        customerRepository.saveAndFlush(customer);

        mockMvc.perform(post("/administrator/customers/create")
                                .param("name", "Piet Hein")
                                .param("email", customer.getEmail())
                                .param("rfidToken", "RF123458")
                                .sessionAttr("customer", new Customer()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/customers/create"))
                .andExpect(flash().attribute("error", "Email address is already used!"));
    }

    @Test
    public void testCreatePostDoubleRfidToken() throws Exception {
        Customer customer = this.createCustomer();
        customerRepository.saveAndFlush(customer);

        mockMvc.perform(post("/administrator/customers/create")
                                .param("name", "Piet Hein")
                                .param("email", "piet@hein.nl")
                                .param("rfidToken", customer.getRfidToken())
                                .sessionAttr("customer", new Customer()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/customers/create"))
                .andExpect(flash().attribute("error", "RFID token is already used!"));
    }

    @Test
    public void testCreatePost() throws Exception {
        Customer customer = new Customer();

        mockMvc.perform(post("/administrator/customers/create")
                                .param("name", "Piet Hein")
                                .param("email", "piet@hein.nl")
                                .param("rfidToken", "RF123456")
                                .sessionAttr("customer", customer))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/customers"))
                .andExpect(flash().attribute("success", "Customer with name Piet Hein  has been created!"));
    }

    @Test
    public void testEditGet() throws Exception {
        Customer customer = this.createCustomer();
        customerRepository.saveAndFlush(customer);

        mockMvc.perform(get("/administrator/customers/edit/" + customer.getKey()))
                .andExpect(status().is2xxSuccessful())
                .andExpect(view().name("admin/customers/customer"))
                .andExpect(model().attribute("customer", customer));
    }

    @Test
    public void testEditGetNotFound() throws Exception {
        Customer customer = this.createCustomer();
        customerRepository.saveAndFlush(customer);

        mockMvc.perform(get("/administrator/customers/edit/not-found"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/customers"))
                .andExpect(flash().attribute("error", "Customer with key not-found not found!"));
    }

    @Test
    public void testEditPost() throws Exception {
        Customer customer = this.createCustomer();
        customerRepository.saveAndFlush(customer);

        mockMvc.perform(post("/administrator/customers/edit/" + customer.getKey())
                                .param("name", "Piet Hein")
                                .param("email", "piet@hein.nl")
                                .param("rfidToken", "RF123456")
                                .sessionAttr("customer", customer))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/customers/view/" + customer.getKey()))
                .andExpect(flash().attribute("success", "Customer changes have been saved!"));
    }

    @Test
    public void testEditPostInvalidName() throws Exception {
        Customer customer = this.createCustomer();
        customerRepository.saveAndFlush(customer);

        mockMvc.perform(post("/administrator/customers/edit/" + customer.getKey())
                                .param("name", "")
                                .param("email", "piet@hein.nl")
                                .param("rfidToken", "RF123456")
                                .sessionAttr("customer", customer))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/customers/edit/" + customer.getKey()))
                .andExpect(flash().attribute("error", "Name is empty, but a required field, so please fill in this field!"))
                .andExpect(flash().attribute("customer", any(Customer.class)));
    }

    @Test
    public void testEditPostInvalidEmail() throws Exception {
        Customer customer = this.createCustomer();
        customerRepository.saveAndFlush(customer);

        mockMvc.perform(post("/administrator/customers/edit/" + customer.getKey())
                                .param("name", "Piet Hein")
                                .param("email", "")
                                .param("rfidToken", "RF123456")
                                .sessionAttr("customer", customer))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/customers/edit/" + customer.getKey()))
                .andExpect(flash().attribute("error", "Email is empty, but a required field, so please fill in this field!"))
                .andExpect(flash().attribute("customer", any(Customer.class)));
    }

    @Test
    public void testDeletePost() throws Exception {
        Customer customer = this.createCustomer();
        customerRepository.saveAndFlush(customer);

        mockMvc.perform(post("/administrator/customers/delete/" + customer.getKey()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/customers"))
                .andExpect(flash().attribute("success", "Customer with name " + customer.getName() + " has been deleted!"));
    }

    @Test
    public void testDeletePostNotFound() throws Exception {
        Customer customer = this.createCustomer();
        customerRepository.saveAndFlush(customer);

        mockMvc.perform(post("/administrator/customers/delete/not-found"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/customers"))
                .andExpect(flash().attribute("error", "Customer with key not-found not found!"));
    }

    @Test
    public void testDeleteGetIsNotAllowed() throws Exception {
        Customer customer = this.createCustomer();
        customerRepository.saveAndFlush(customer);

        mockMvc.perform(get("/administrator/customers/delete/" + customer.getKey()))
                .andExpect(status().isMethodNotAllowed());
    }
}
