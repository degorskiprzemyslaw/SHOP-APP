package pl.przemekdegorski.shop.notification.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import pl.przemekdegorski.shop.notification.service.NotificationService;

/**
 * Entry point for status changes published by order-service. It only reads and validates the
 * message, the rest is done in {@link NotificationService}.
 */
@Component
@RequiredArgsConstructor
public class OrderStatusListener {

    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = Topics.ORDERS_STATUS_CHANGED)
    public void onStatusChanged(String message) {
        EventEnvelope<OrderStatusChangedPayload> event = parse(message);
        OrderStatusChangedPayload payload = event.payload();
        if (payload == null || isBlank(payload.customerId()) || isBlank(payload.status())) {
            throw new InvalidEventException("Event is missing customerId or status");
        }
        notificationService.record(event.eventId(), event.orderId(), payload.customerId(), payload.status());
    }

    private EventEnvelope<OrderStatusChangedPayload> parse(String message) {
        if (message == null) {
            throw new InvalidEventException("Message has no value");
        }
        EventEnvelope<OrderStatusChangedPayload> event;
        try {
            event = objectMapper.readValue(message, new TypeReference<EventEnvelope<OrderStatusChangedPayload>>() {
            });
        } catch (JsonProcessingException e) {
            throw new InvalidEventException("Message is not a valid event envelope", e);
        }
        if (event == null || event.eventId() == null || event.orderId() == null) {
            throw new InvalidEventException("Event is missing eventId or orderId");
        }
        return event;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
