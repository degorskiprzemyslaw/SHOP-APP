package pl.przemekdegorski.shop.order.outbox;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Relays events from the outbox table to Kafka.
 *
 * <p>One run, in one transaction: lock a batch of unpublished events, send each one and wait for the
 * broker's acknowledgement, mark it as published. On the first failure the run stops (to keep the
 * order of events), and the events already acknowledged are still marked as published.
 * If the process dies between the acknowledgement and the commit, the event is sent again, so
 * delivery is at-least-once and consumers must be idempotent.
 */
@Slf4j
@Component
public class OutboxPublisher {

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final TransactionTemplate transactionTemplate;
    private final int batchSize;
    private final long sendTimeoutMs;
    private final long retentionDays;

    public OutboxPublisher(OutboxEventRepository repository,
                           KafkaTemplate<String, String> kafkaTemplate,
                           TransactionTemplate transactionTemplate,
                           @Value("${outbox.publisher.batch-size:100}") int batchSize,
                           @Value("${outbox.publisher.send-timeout-ms:10000}") long sendTimeoutMs,
                           @Value("${outbox.cleanup.retention-days:7}") long retentionDays) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
        this.transactionTemplate = transactionTemplate;
        this.batchSize = batchSize;
        this.sendTimeoutMs = sendTimeoutMs;
        this.retentionDays = retentionDays;
    }

    @Scheduled(fixedDelayString = "${outbox.publisher.interval-ms:1000}")
    public void publishPending() {
        try {
            transactionTemplate.executeWithoutResult(status -> publishBatch());
        } catch (RuntimeException e) {
            // A failing run must not kill the scheduler: the events stay in the table and the next run retries
            log.error("Outbox publishing run failed", e);
        }
    }

    // Once a day at 03:00
    @Scheduled(cron = "0 0 3 * * *")
    public void deleteOldPublished() {
        Instant threshold = Instant.now().minus(Duration.ofDays(retentionDays));
        int deleted = transactionTemplate.execute(status -> repository.deletePublishedBefore(threshold));
        log.info("Deleted {} published outbox events older than {} days", deleted, retentionDays);
    }

    void publishBatch() {
        List<OutboxEvent> events = repository.lockUnpublished(batchSize);
        for (OutboxEvent event : events) {
            if (!send(event)) {
                return;
            }
            event.markPublished(); // managed entity: the change is saved when the transaction commits
        }
        if (!events.isEmpty()) {
            log.debug("Published {} outbox events", events.size());
        }
    }

    private boolean send(OutboxEvent event) {
        try {
            kafkaTemplate.send(event.getTopic(), event.getAggregateId().toString(), event.getPayload())
                    .get(sendTimeoutMs, TimeUnit.MILLISECONDS);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Interrupted while publishing outbox event {}", event.getId());
            return false;
        } catch (ExecutionException | TimeoutException e) {
            log.warn("Could not publish outbox event {} to {}, will retry", event.getId(), event.getTopic(), e);
            return false;
        }
    }
}
