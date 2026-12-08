package pl.przemekdegorski.shop.inventory.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.przemekdegorski.shop.inventory.domain.ReservationLine;
import pl.przemekdegorski.shop.inventory.service.ReservationService;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.then;

@ExtendWith(MockitoExtension.class)
class OrderEventListenerTest {

    @Mock
    private ReservationService reservationService;

    private final ObjectMapper objectMapper = JsonMapper.builder().findAndAddModules()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();

    private final UUID eventId = UUID.randomUUID();
    private final UUID orderId = UUID.randomUUID();
    private final UUID productId = UUID.randomUUID();

    private OrderEventListener listener() {
        return new OrderEventListener(reservationService, objectMapper);
    }

    private String envelope(String eventId, String orderId, String payload) {
        return """
                {"eventId": %s, "eventType": "X", "version": 1,
                 "occurredAt": "2026-12-07T10:00:00Z", "orderId": %s, "payload": %s}
                """.formatted(eventId, orderId, payload);
    }

    private String created(String itemsJson) {
        return envelope("\"" + eventId + "\"", "\"" + orderId + "\"",
                "{\"customerId\":\"c1\",\"totalAmount\":20.00,\"currency\":\"PLN\",\"items\":" + itemsJson + "}");
    }

    @Test
    void shouldPassLinesToServiceWhenOrderCreatedMessageIsValid() {
        // given
        String message = created("[{\"productId\":\"" + productId + "\",\"quantity\":2,\"unitPrice\":10.00}]");

        // when
        listener().onOrderCreated(message);

        // then
        then(reservationService).should().reserve(eventId, orderId, List.of(new ReservationLine(productId, 2)));
    }

    @Test
    void shouldIgnoreUnknownFieldsWhenOrderCreatedMessageHasMoreDataThanNeeded() {
        // given
        String message = envelope("\"" + eventId + "\"", "\"" + orderId + "\"",
                "{\"newField\":1,\"items\":[{\"productId\":\"" + productId + "\",\"quantity\":1,\"extra\":true}]}");

        // when
        listener().onOrderCreated(message);

        // then
        then(reservationService).should().reserve(eventId, orderId, List.of(new ReservationLine(productId, 1)));
    }

    @Test
    void shouldPassIdsToServiceWhenOrderCancelledMessageIsValid() {
        // given
        String message = envelope("\"" + eventId + "\"", "\"" + orderId + "\"", "{\"customerId\":\"c1\"}");

        // when
        listener().onOrderCancelled(message);

        // then
        then(reservationService).should().release(eventId, orderId);
    }

    @Test
    void shouldThrowInvalidEventWhenMessageIsNotJson() {
        assertThatThrownBy(() -> listener().onOrderCreated("not json"))
                .isInstanceOf(InvalidEventException.class);
        then(reservationService).shouldHaveNoInteractions();
    }

    @Test
    void shouldThrowInvalidEventWhenMessageHasNoValue() {
        assertThatThrownBy(() -> listener().onOrderCancelled(null))
                .isInstanceOf(InvalidEventException.class);
    }

    @Test
    void shouldThrowInvalidEventWhenOrderIdIsMissing() {
        // given
        String message = envelope("\"" + eventId + "\"", "null", "{}");

        // when / then
        assertThatThrownBy(() -> listener().onOrderCancelled(message))
                .isInstanceOf(InvalidEventException.class);
        then(reservationService).shouldHaveNoInteractions();
    }

    @Test
    void shouldThrowInvalidEventWhenItemsAreEmpty() {
        assertThatThrownBy(() -> listener().onOrderCreated(created("[]")))
                .isInstanceOf(InvalidEventException.class);
        then(reservationService).shouldHaveNoInteractions();
    }

    @Test
    void shouldThrowInvalidEventWhenQuantityIsNotPositive() {
        // given
        String message = created("[{\"productId\":\"" + productId + "\",\"quantity\":0}]");

        // when / then
        assertThatThrownBy(() -> listener().onOrderCreated(message))
                .isInstanceOf(InvalidEventException.class);
        then(reservationService).shouldHaveNoInteractions();
    }

    @Test
    void shouldThrowInvalidEventWhenProductIdIsMissing() {
        // given
        String message = created("[{\"quantity\":1}]");

        // when / then
        assertThatThrownBy(() -> listener().onOrderCreated(message))
                .isInstanceOf(InvalidEventException.class);
        then(reservationService).shouldHaveNoInteractions();
    }
}
