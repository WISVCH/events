package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.webhook.Webhook;
import ch.wisv.events.core.model.webhook.WebhookTask;
import ch.wisv.events.core.model.webhook.WebhookTaskStatus;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/**
 * WebhookTaskRepository interface.
 */
public interface WebhookTaskRepository extends JpaRepository<WebhookTask, Integer> {

    /**
     * Method findAllOrderBy_CreatedAt_Asc ...
     *
     * @return List
     */
    List<WebhookTask> findTop500ByOrderByCreatedAtDesc();

    /**
     * Method findAllByWebhookTaskStatus().
     *
     * @param webhookTaskStatus of type WebhookTaskStatus
     *
     * @return List
     */
    List<WebhookTask> findAllByWebhookTaskStatus(WebhookTaskStatus webhookTaskStatus);

    /**
     * Returns all WebhookTasks associated with the given webhook
     *
     * @param webhook of type Webhook
     *
     * @return List
     */
    List<WebhookTask> findAllByWebhook(Webhook webhook);

    /**
     * Delete tasks that are no longer pending (sent or failed) and were created before a moment, in one statement.
     *
     * @param createdBefore tasks created before this moment are deleted
     * @return number of deleted tasks
     */
    @Transactional
    @Modifying
    @Query("delete from WebhookTask t where t.webhookTaskStatus <> ch.wisv.events.core.model.webhook.WebhookTaskStatus.PENDING"
            + " and t.createdAt < :createdBefore")
    int deleteFinishedCreatedBefore(@Param("createdBefore") LocalDateTime createdBefore);

}