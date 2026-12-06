package pl.przemekdegorski.shop.order.outbox;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.przemekdegorski.shop.order.domain.Order;
import pl.przemekdegorski.shop.order.domain.OrderLine;
import pl.przemekdegorski.shop.order.messaging.OrderEventMapper;
import pl.przemekdegorski.shop.order.messaging.Topics;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.then;

@ExtendWith(MockitoExtension.class)
class OrderOutboxTest {

    @Mock
    private OutboxEventRepository repository;

    private final ObjectMapper objectMapper = JsonMapper.builder().findAndAddModules()
            .disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();

    private OrderOutbox orderOutbox() {
        return new OrderOutbox(repository, Mappers.getMapper(OrderEventMapper.class), objectMapper);
    }

    private Order sampleOrder(UUID productId) {
        return Order.place("customer-1", "PLN", List.of(new OrderLine(productId, 2, new BigDecimal("10.50"))));
    }

    private OutboxEvent savedEvent() {
        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        then(repository).should().save(captor.capture());
        return captor.getValue();
    }

    @Test
    void shouldSaveOrderCreatedEventWithEnvelopeWhenOrderCreated() throws Exception {
        // given
        UUID productId = UUID.randomUUID();
        Order order = sampleOrder(productId);

        // when
        orderOutbox().orderCreated(order);

        // then
        OutboxEvent event = savedEvent();
        assertThat(event.getTopic()).isEqualTo(Topics.ORDERS_CREATED);
        assertThat(event.getAggregateId()).isEqualTo(order.getId());
        assertThat(event.getPublishedAt()).isNull();

        JsonNode json = objectMapper.readTree(event.getPayload());
        assertThat(json.get("eventId").asText()).isEqualTo(event.getId().toString());
        assertThat(json.get("eventType").asText()).isEqualTo("OrderCreated");
        assertThat(json.get("version").asInt()).isEqualTo(1);
        assertThat(json.get("orderId").asText()).isEqualTo(order.getId().toString());
        assertThat(json.get("occurredAt").isTextual()).isTrue();
        assertThat(json.at("/payload/customerId").asText()).isEqualTo("customer-1");
        assertThat(json.at("/payload/currency").asText()).isEqualTo("PLN");
        assertThat(json.at("/payload/totalAmount").decimalValue()).isEqualByComparingTo("21.00");
        assertThat(json.at("/payload/items/0/productId").asText()).isEqualTo(productId.toString());
        assertThat(json.at("/payload/items/0/quantity").asInt()).isEqualTo(2);
    }

    @Test
    void shouldSaveOrderCancelledEventWhenOrderCancelled() throws Exception {
        // given
        Order order = sampleOrder(UUID.randomUUID());

        // when
        orderOutbox().orderCancelled(order);

        // then
        OutboxEvent event = savedEvent();
        assertThat(event.getTopic()).isEqualTo(Topics.ORDERS_CANCELLED);
        assertThat(event.getEventType()).isEqualTo("OrderCancelled");
        JsonNode json = objectMapper.readTree(event.getPayload());
        assertThat(json.get("eventType").asText()).isEqualTo("OrderCancelled");
        assertThat(json.get("orderId").asText()).isEqualTo(order.getId().toString());
    }

    @Test
    void shouldSaveStatusChangedEventWithCurrentStatusWhenStatusChanged() throws Exception {
        // given
        Order order = sampleOrder(UUID.randomUUID());
        order.confirm();

        // when
        orderOutbox().statusChanged(order);

        // then
        OutboxEvent event = savedEvent();
        assertThat(event.getTopic()).isEqualTo(Topics.ORDERS_STATUS_CHANGED);
        assertThat(event.getEventType()).isEqualTo("OrderStatusChanged");
        JsonNode json = objectMapper.readTree(event.getPayload());
        assertThat(json.at("/payload/status").asText()).isEqualTo("CONFIRMED");
        assertThat(json.at("/payload/customerId").asText()).isEqualTo("customer-1");
    }
}
