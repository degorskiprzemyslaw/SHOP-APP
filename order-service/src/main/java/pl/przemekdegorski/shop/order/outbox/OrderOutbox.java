package pl.przemekdegorski.shop.order.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import pl.przemekdegorski.shop.order.domain.Order;
import pl.przemekdegorski.shop.order.messaging.EventEnvelope;
import pl.przemekdegorski.shop.order.messaging.OrderEventMapper;
import pl.przemekdegorski.shop.order.messaging.Topics;

import java.time.Instant;
import java.util.UUID;

/**
 * Records order events in the outbox. It never talks to Kafka: it only inserts rows, so it takes
 * part in the caller's transaction (MANDATORY fails fast when there is none, instead of silently
 * saving the event outside the transaction of the business change).
 */
@Component
@RequiredArgsConstructor
public class OrderOutbox {

    static final String AGGREGATE_TYPE = "Order";
    static final int SCHEMA_VERSION = 1;

    private final OutboxEventRepository repository;
    private final OrderEventMapper mapper;
    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.MANDATORY)
    public void orderCreated(Order order) {
        record(order, "OrderCreated", Topics.ORDERS_CREATED, mapper.toCreatedPayload(order));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void orderCancelled(Order order) {
        record(order, "OrderCancelled", Topics.ORDERS_CANCELLED, mapper.toCancelledPayload(order));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void statusChanged(Order order) {
        record(order, "OrderStatusChanged", Topics.ORDERS_STATUS_CHANGED, mapper.toStatusChangedPayload(order));
    }

    private <T> void record(Order order, String eventType, String topic, T payload) {
        UUID eventId = UUID.randomUUID();
        Instant now = Instant.now();
        EventEnvelope<T> envelope = new EventEnvelope<>(
                eventId, eventType, SCHEMA_VERSION, now, order.getId(), payload);

        repository.save(OutboxEvent.create(
                eventId, AGGREGATE_TYPE, order.getId(), eventType, topic, toJson(envelope), now));
    }

    private String toJson(EventEnvelope<?> envelope) {
        try {
            return objectMapper.writeValueAsString(envelope);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize event " + envelope.eventType(), e);
        }
    }
}
