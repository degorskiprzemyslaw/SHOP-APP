package pl.przemekdegorski.shop.notification.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;
import java.util.UUID;

/**
 * Common wrapper of every event sent to Kafka.
 *
 * @param eventId    unique id of the event, consumers use it to ignore duplicates
 * @param eventType  e.g. "OrderCreated"
 * @param version    version of the payload schema, lets the contract evolve
 * @param occurredAt when the event happened
 * @param orderId    id of the order, also the Kafka message key
 * @param payload    event-specific data
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record EventEnvelope<T>(
        UUID eventId,
        String eventType,
        int version,
        Instant occurredAt,
        UUID orderId,
        T payload) {
}
