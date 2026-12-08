package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.customer.Customer;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.event.EventCategory;
import ch.wisv.events.core.model.event.EventStatus;
import ch.wisv.events.core.model.webhook.Webhook;
import ch.wisv.events.utils.LdapGroup;
import jakarta.persistence.EntityManager;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit4.SpringRunner;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * Committees (LdapGroup) must be stored by name, so reordering or inserting enum values cannot change them.
 */
@RunWith(SpringRunner.class)
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@TestPropertySource(properties = "spring.flyway.enabled=false")
public class CommitteeStorageTest {

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private WebhookRepository webhookRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    public void testEventOrganizedByIsStoredByName() {
        Event event = new Event();
        event.setTitle("Committee event");
        event.setShortDescription("Short");
        event.setDescription("Description");
        event.setLocation("Delft");
        event.setStart(LocalDateTime.now().plusDays(1));
        event.setEnding(LocalDateTime.now().plusDays(2));
        event.setTarget(10);
        event.setPublished(EventStatus.PUBLISHED);
        event.setOrganizedBy(LdapGroup.BEHEER);
        event.setCategories(List.of(EventCategory.SOCIAL));
        event = eventRepository.saveAndFlush(event);

        Object stored = entityManager
                .createNativeQuery("SELECT organized_by FROM event WHERE id = :id")
                .setParameter("id", event.getId())
                .getSingleResult();

        assertEquals("BEHEER", stored);
    }

    @Test
    public void testCustomerLdapGroupsAreStoredByName() {
        Customer customer = new Customer("sub-committee", "Christiaan", "committee@example.com", null);
        customer.setLdapGroups(new ArrayList<>(List.of(LdapGroup.BEHEER, LdapGroup.PUZZLEPIECIE)));
        customer = customerRepository.saveAndFlush(customer);

        @SuppressWarnings("unchecked")
        List<Object> stored = entityManager
                .createNativeQuery("SELECT ldap_groups FROM customer_ldap_groups WHERE customer_id = :id ORDER BY ldap_groups")
                .setParameter("id", customer.getId())
                .getResultList();

        assertEquals(List.of("BEHEER", "PUZZLEPIECIE"), stored);
    }

    @Test
    public void testWebhookLdapGroupIsStoredByName() {
        Webhook webhook = new Webhook();
        webhook.setPayloadUrl("https://example.com/hook");
        webhook.setLdapGroup(LdapGroup.WIFI);
        webhook = webhookRepository.saveAndFlush(webhook);

        Object stored = entityManager
                .createNativeQuery("SELECT ldap_group FROM webhook WHERE id = :id")
                .setParameter("id", webhook.getId())
                .getSingleResult();

        assertEquals("WIFI", stored);
    }
}
