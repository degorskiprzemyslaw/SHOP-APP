package pl.przemekdegorski.shop.notification.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.przemekdegorski.shop.notification.service.NotificationService;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.then;

@ExtendWith(MockitoExtension.class)
class OrderStatusListenerTest {

    @Mock
    private NotificationService notificationService;

    private final ObjectMapper objectMapper = JsonMapper.builder().findAndAddModules()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();

    private final UUID eventId = UUID.randomUUID();
    private final UUID orderId = UUID.randomUUID();

    private OrderStatusListener listener() {
        return new OrderStatusListener(notificationService, objectMapper);
    }

    private String message(String eventId, String orderId, String payload) {
        return """
                {"eventId": %s, "eventType": "OrderStatusChanged", "version": 1,
                 "occurredAt": "2026-12-12T10:00:00Z", "orderId": %s, "payload": %s}
                """.formatted(eventId, orderId, payload);
    }

    private String valid(String payload) {
        return message("\"" + eventId + "\"", "\"" + orderId + "\"", payload);
    }

    @Test
    void shouldPassDataToServiceWhenMessageIsValid() {
        // when
        listener().onStatusChanged(valid("{\"customerId\":\"customer-1\",\"status\":\"CONFIRMED\"}"));

        // then
        then(notificationService).should().record(eventId, orderId, "customer-1", "CONFIRMED");
    }

    @Test
    void shouldIgnoreUnknownFieldsWhenMessageHasMoreDataThanNeeded() {
        // when
        listener().onStatusChanged(valid("{\"customerId\":\"customer-1\",\"status\":\"REJECTED\",\"extra\":1}"));

        // then
        then(notificationService).should().record(eventId, orderId, "customer-1", "REJECTED");
    }

    @Test
    void shouldThrowInvalidEventWhenMessageIsNotJson() {
        assertThatThrownBy(() -> listener().onStatusChanged("not json"))
                .isInstanceOf(InvalidEventException.class);
        then(notificationService).shouldHaveNoInteractions();
    }

    @Test
    void shouldThrowInvalidEventWhenMessageHasNoValue() {
        assertThatThrownBy(() -> listener().onStatusChanged(null))
                .isInstanceOf(InvalidEventException.class);
    }

    @Test
    void shouldThrowInvalidEventWhenEventIdIsMissing() {
        // given
        String message = message("null", "\"" + orderId + "\"", "{\"customerId\":\"c\",\"status\":\"CONFIRMED\"}");

        // when / then
        assertThatThrownBy(() -> listener().onStatusChanged(message))
                .isInstanceOf(InvalidEventException.class);
        then(notificationService).shouldHaveNoInteractions();
    }

    @Test
    void shouldThrowInvalidEventWhenCustomerIdIsMissing() {
        assertThatThrownBy(() -> listener().onStatusChanged(valid("{\"status\":\"CONFIRMED\"}")))
                .isInstanceOf(InvalidEventException.class);
        then(notificationService).shouldHaveNoInteractions();
    }

    @Test
    void shouldThrowInvalidEventWhenStatusIsBlank() {
        assertThatThrownBy(() -> listener().onStatusChanged(valid("{\"customerId\":\"c\",\"status\":\" \"}")))
                .isInstanceOf(InvalidEventException.class);
        then(notificationService).shouldHaveNoInteractions();
    }

    @Test
    void shouldThrowInvalidEventWhenPayloadIsMissing() {
        assertThatThrownBy(() -> listener().onStatusChanged(valid("null")))
                .isInstanceOf(InvalidEventException.class);
    }
}
