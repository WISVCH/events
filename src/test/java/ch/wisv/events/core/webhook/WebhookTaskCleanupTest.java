package ch.wisv.events.core.webhook;

import ch.wisv.events.ControllerTest;
import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.model.webhook.Webhook;
import ch.wisv.events.core.model.webhook.WebhookTask;
import ch.wisv.events.core.model.webhook.WebhookTaskStatus;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class)
@ActiveProfiles("test")
public class WebhookTaskCleanupTest extends ControllerTest {

    private WebhookTask task(Webhook webhook, WebhookTaskStatus status, LocalDateTime createdAt) {
        WebhookTask task = new WebhookTask();
        task.setWebhook(webhook);
        task.setWebhookTaskStatus(status);
        task.setCreatedAt(createdAt);
        return webhookTaskRepository.saveAndFlush(task);
    }

    @Test
    public void testDeletesOnlyOldFinishedTasks() {
        Webhook webhook = webhookRepository.saveAndFlush(createWebhook());
        LocalDateTime old = LocalDateTime.now().minusDays(40);

        WebhookTask oldSuccess = task(webhook, WebhookTaskStatus.SUCCESS, old);
        WebhookTask oldError = task(webhook, WebhookTaskStatus.ERROR, old);
        WebhookTask oldPending = task(webhook, WebhookTaskStatus.PENDING, old);
        WebhookTask recentSuccess = task(webhook, WebhookTaskStatus.SUCCESS, LocalDateTime.now().minusDays(2));

        int deleted = webhookTaskRepository.deleteFinishedCreatedBefore(LocalDateTime.now().minusDays(30));

        assertEquals(2, deleted);
        List<Integer> remaining = webhookTaskRepository.findAll().stream().map(WebhookTask::getId).toList();
        assertTrue(remaining.contains(oldPending.getId()));
        assertTrue(remaining.contains(recentSuccess.getId()));
        assertTrue(!remaining.contains(oldSuccess.getId()));
        assertTrue(!remaining.contains(oldError.getId()));
    }
}
