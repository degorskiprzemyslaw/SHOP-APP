package pl.przemekdegorski.shop.inventory.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import pl.przemekdegorski.shop.inventory.domain.ReservationLine;
import pl.przemekdegorski.shop.inventory.service.ReservationService;

import java.util.List;

/**
 * Entry point for messages from order-service. It only reads and validates the message,
 * the business logic and the transaction are in {@link ReservationService}.
 */
@Component
@RequiredArgsConstructor
public class OrderEventListener {

    private final ReservationService reservationService;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = Topics.ORDERS_CREATED)
    public void onOrderCreated(String message) {
        EventEnvelope<OrderCreatedPayload> event =
                parse(message, new TypeReference<EventEnvelope<OrderCreatedPayload>>() {
                });
        reservationService.reserve(event.eventId(), event.orderId(), toLines(event.payload()));
    }

    @KafkaListener(topics = Topics.ORDERS_CANCELLED)
    public void onOrderCancelled(String message) {
        EventEnvelope<JsonNode> event = parse(message, new TypeReference<EventEnvelope<JsonNode>>() {
        });
        reservationService.release(event.eventId(), event.orderId());
    }

    private List<ReservationLine> toLines(OrderCreatedPayload payload) {
        if (payload == null || payload.items() == null || payload.items().isEmpty()) {
            throw new InvalidEventException("Event has no items");
        }
        try {
            return payload.items().stream()
                    .map(item -> new ReservationLine(item.productId(), item.quantity()))
                    .toList();
        } catch (NullPointerException | IllegalArgumentException e) {
            throw new InvalidEventException("Event has an invalid item", e);
        }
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
