package pl.przemekdegorski.shop.order.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.przemekdegorski.shop.order.service.InventoryEventHandler;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.then;

@ExtendWith(MockitoExtension.class)
class InventoryEventListenerTest {

    @Mock
    private InventoryEventHandler handler;

    private final ObjectMapper objectMapper = JsonMapper.builder().findAndAddModules()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();

    private InventoryEventListener listener() {
        return new InventoryEventListener(handler, objectMapper);
    }

    private String envelope(String eventId, String orderId, String payload) {
        return """
                {"eventId": %s, "eventType": "X", "version": 1,
                 "occurredAt": "2026-12-05T10:00:00Z", "orderId": %s, "payload": %s}
                """.formatted(eventId, orderId, payload);
    }

    @Test
    void shouldPassIdsToHandlerWhenReservedMessageIsValid() {
        // given
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        String message = envelope("\"" + eventId + "\"", "\"" + orderId + "\"", "{}");

        // when
        listener().onReserved(message);

        // then
        then(handler).should().handleReserved(eventId, orderId);
    }

    @Test
    void shouldPassReasonToHandlerWhenRejectedMessageIsValid() {
        // given
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        String message = envelope("\"" + eventId + "\"", "\"" + orderId + "\"", "{\"reason\":\"out of stock\"}");

        // when
        listener().onRejected(message);

        // then
        then(handler).should().handleRejected(eventId, orderId, "out of stock");
    }

    @Test
    void shouldIgnoreUnknownFieldsWhenMessageHasMoreDataThanExpected() {
        // given
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        String message = envelope("\"" + eventId + "\"", "\"" + orderId + "\"",
                "{\"reason\":\"out of stock\",\"newField\":123}");

        // when
        listener().onRejected(message);

        // then
        then(handler).should().handleRejected(eventId, orderId, "out of stock");
    }

    @Test
    void shouldThrowInvalidEventWhenMessageIsNotJson() {
        // when / then
        assertThatThrownBy(() -> listener().onReserved("not json"))
                .isInstanceOf(InvalidEventException.class);
        then(handler).shouldHaveNoInteractions();
    }

    @Test
    void shouldThrowInvalidEventWhenOrderIdIsMissing() {
        // given
        String message = envelope("\"" + UUID.randomUUID() + "\"", "null", "{}");

        // when / then
        assertThatThrownBy(() -> listener().onReserved(message))
                .isInstanceOf(InvalidEventException.class);
        then(handler).shouldHaveNoInteractions();
    }
}
