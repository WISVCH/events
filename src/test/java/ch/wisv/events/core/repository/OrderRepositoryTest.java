package ch.wisv.events.core.repository;

import ch.wisv.events.ControllerTest;
import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.model.order.Order;
import ch.wisv.events.core.model.order.OrderStatus;
import java.time.LocalDateTime;
import java.util.List;
import static org.junit.Assert.assertEquals;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;

@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class OrderRepositoryTest extends ControllerTest {

    @Test
    public void testFindAllByStatusInAndCreatedAtBefore() {
        LocalDateTime createdBefore = LocalDateTime.now().minusMinutes(60);
        LocalDateTime old = createdBefore.minusMinutes(1);

        Order oldAnonymous = this.createOrderAt(OrderStatus.ANONYMOUS, old);
        Order oldAssigned = this.createOrderAt(OrderStatus.ASSIGNED, old);
        this.createOrderAt(OrderStatus.PENDING, old);
        this.createOrderAt(OrderStatus.RESERVATION, old);
        this.createOrderAt(OrderStatus.PAID, old);
        this.createOrderAt(OrderStatus.CANCELLED, old);
        this.createOrderAt(OrderStatus.ANONYMOUS, createdBefore.plusMinutes(1));

        List<Integer> found = orderRepository.findAllByStatusInAndCreatedAtBefore(
                        List.of(OrderStatus.ANONYMOUS, OrderStatus.ASSIGNED), createdBefore)
                .stream().map(Order::getId).sorted().toList();

        assertEquals(List.of(oldAnonymous.getId(), oldAssigned.getId()).stream().sorted().toList(), found);
    }

    private Order createOrderAt(OrderStatus status, LocalDateTime createdAt) {
        Order order = this.createOrder(null, List.of(this.createProduct()), status, "events-online");
        order.setCreatedAt(createdAt);

        return orderRepository.saveAndFlush(order);
    }
}
