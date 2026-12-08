package pl.przemekdegorski.shop.inventory.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import pl.przemekdegorski.shop.inventory.messaging.EventEnvelope;
import pl.przemekdegorski.shop.inventory.messaging.InventoryRejectedPayload;
import pl.przemekdegorski.shop.inventory.messaging.InventoryReservedPayload;
import pl.przemekdegorski.shop.inventory.messaging.Topics;

import java.time.Instant;
import java.util.UUID;

/**
 * Records inventory events in the outbox. It never talks to Kafka: it only inserts rows, so it takes
 * part in the caller's transaction (MANDATORY fails fast when there is none). The events are keyed
 * by the id of the order, so all events of one order stay in order on one partition.
 */
@Component
@RequiredArgsConstructor
public class InventoryOutbox {

    static final String AGGREGATE_TYPE = "Order";
    static final int SCHEMA_VERSION = 1;

    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.MANDATORY)
    public void reserved(UUID orderId, UUID reservationId) {
        record(orderId, "InventoryReserved", Topics.INVENTORY_RESERVED, new InventoryReservedPayload(reservationId));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void rejected(UUID orderId, String reason) {
        record(orderId, "InventoryRejected", Topics.INVENTORY_REJECTED, new InventoryRejectedPayload(reason));
    }

    private <T> void record(UUID orderId, String eventType, String topic, T payload) {
        UUID eventId = UUID.randomUUID();
        Instant now = Instant.now();
        EventEnvelope<T> envelope = new EventEnvelope<>(eventId, eventType, SCHEMA_VERSION, now, orderId, payload);

        repository.save(OutboxEvent.create(eventId, AGGREGATE_TYPE, orderId, eventType, topic, toJson(envelope), now));
    }

    private String toJson(EventEnvelope<?> envelope) {
        try {
            return objectMapper.writeValueAsString(envelope);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize event " + envelope.eventType(), e);
        }
    }
}
