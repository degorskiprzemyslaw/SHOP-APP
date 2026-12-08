package pl.przemekdegorski.shop.inventory.outbox;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherTest {

    @Mock
    private OutboxEventRepository repository;

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    @Mock
    private TransactionTemplate transactionTemplate;

    private OutboxPublisher publisher() {
        return new OutboxPublisher(repository, kafkaTemplate, transactionTemplate, 100, 1000, 7);
    }

    private OutboxEvent event(String topic) {
        return OutboxEvent.create(UUID.randomUUID(), "Order", UUID.randomUUID(),
                "OrderCreated", topic, "{\"json\":true}", Instant.now());
    }

    private CompletableFuture<SendResult<String, String>> acknowledged() {
        return CompletableFuture.completedFuture(null);
    }

    @Test
    void shouldSendWithOrderIdAsKeyAndMarkPublishedWhenBrokerAcknowledges() {
        // given
        OutboxEvent event = event("orders.created");
        given(repository.lockUnpublished(100)).willReturn(List.of(event));
        given(kafkaTemplate.send(any(String.class), any(String.class), any(String.class))).willReturn(acknowledged());

        // when
        publisher().publishBatch();

        // then
        then(kafkaTemplate).should().send("orders.created", event.getAggregateId().toString(), "{\"json\":true}");
        assertThat(event.getPublishedAt()).isNotNull();
    }

    @Test
    void shouldLeaveEventUnpublishedWhenSendFails() {
        // given
        OutboxEvent event = event("orders.created");
        given(repository.lockUnpublished(100)).willReturn(List.of(event));
        given(kafkaTemplate.send(any(String.class), any(String.class), any(String.class)))
                .willReturn(CompletableFuture.failedFuture(new RuntimeException("broker down")));

        // when
        publisher().publishBatch();

        // then
        assertThat(event.getPublishedAt()).isNull();
    }

    @Test
    void shouldStopAtFirstFailureToKeepEventOrder() {
        // given
        OutboxEvent first = event("orders.created");
        OutboxEvent second = event("orders.cancelled");
        given(repository.lockUnpublished(100)).willReturn(List.of(first, second));
        given(kafkaTemplate.send(eq("orders.created"), any(String.class), any(String.class)))
                .willReturn(CompletableFuture.failedFuture(new RuntimeException("broker down")));

        // when
        publisher().publishBatch();

        // then
        assertThat(first.getPublishedAt()).isNull();
        assertThat(second.getPublishedAt()).isNull();
        then(kafkaTemplate).should(never()).send(eq("orders.cancelled"), any(String.class), any(String.class));
    }

    @Test
    void shouldKeepAlreadyPublishedEventsWhenLaterEventFails() {
        // given
        OutboxEvent first = event("orders.created");
        OutboxEvent second = event("orders.cancelled");
        given(repository.lockUnpublished(100)).willReturn(List.of(first, second));
        given(kafkaTemplate.send(eq("orders.created"), any(String.class), any(String.class))).willReturn(acknowledged());
        given(kafkaTemplate.send(eq("orders.cancelled"), any(String.class), any(String.class)))
                .willReturn(CompletableFuture.failedFuture(new RuntimeException("broker down")));

        // when
        publisher().publishBatch();

        // then
        assertThat(first.getPublishedAt()).isNotNull();
        assertThat(second.getPublishedAt()).isNull();
    }

    @Test
    void shouldDoNothingWhenOutboxIsEmpty() {
        // given
        given(repository.lockUnpublished(100)).willReturn(List.of());

        // when
        publisher().publishBatch();

        // then
        then(kafkaTemplate).shouldHaveNoInteractions();
    }
}
