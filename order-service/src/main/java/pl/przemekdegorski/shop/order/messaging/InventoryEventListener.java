package pl.przemekdegorski.shop.order.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import pl.przemekdegorski.shop.order.service.InventoryEventHandler;

/**
 * Entry point for messages from inventory-service. It only reads and validates the message,
 * the business logic and the transaction are in {@link InventoryEventHandler}.
 */
@Component
@RequiredArgsConstructor
public class InventoryEventListener {

    private final InventoryEventHandler handler;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = Topics.INVENTORY_RESERVED)
    public void onReserved(String message) {
        EventEnvelope<JsonNode> event = parse(message, new TypeReference<EventEnvelope<JsonNode>>() {
        });
        handler.handleReserved(event.eventId(), event.orderId());
    }

    @KafkaListener(topics = Topics.INVENTORY_REJECTED)
    public void onRejected(String message) {
        EventEnvelope<InventoryRejectedPayload> event =
                parse(message, new TypeReference<EventEnvelope<InventoryRejectedPayload>>() {
                });
        String reason = event.payload() != null ? event.payload().reason() : null;
        handler.handleRejected(event.eventId(), event.orderId(), reason);
    }

    private <T> EventEnvelope<T> parse(String message, TypeReference<EventEnvelope<T>> type) {
        if (message == null) {
            throw new InvalidEventException("Message has no value");
        }
        EventEnvelope<T> event;
        try {
            event = objectMapper.readValue(message, type);
        } catch (JsonProcessingException e) {
            throw new InvalidEventException("Message is not a valid event envelope", e);
        }
        if (event == null || event.eventId() == null || event.orderId() == null) {
            throw new InvalidEventException("Event is missing eventId or orderId");
        }
        return event;
    }
}
