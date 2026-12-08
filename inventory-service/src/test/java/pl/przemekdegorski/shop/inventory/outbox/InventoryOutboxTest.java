package pl.przemekdegorski.shop.inventory.outbox;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.przemekdegorski.shop.inventory.messaging.Topics;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.then;

@ExtendWith(MockitoExtension.class)
class InventoryOutboxTest {

    @Mock
    private OutboxEventRepository repository;

    private final ObjectMapper objectMapper = JsonMapper.builder().findAndAddModules()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();

    private OutboxEvent savedEvent() {
        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        then(repository).should().save(captor.capture());
        return captor.getValue();
    }

    @Test
    void shouldSaveReservedEventKeyedByOrderIdWhenStockReserved() throws Exception {
        // given
        UUID orderId = UUID.randomUUID();
        UUID reservationId = UUID.randomUUID();

        // when
        new InventoryOutbox(repository, objectMapper).reserved(orderId, reservationId);

        // then
        OutboxEvent event = savedEvent();
        assertThat(event.getTopic()).isEqualTo(Topics.INVENTORY_RESERVED);
        assertThat(event.getAggregateId()).isEqualTo(orderId);
        assertThat(event.getPublishedAt()).isNull();
        JsonNode json = objectMapper.readTree(event.getPayload());
        assertThat(json.get("eventId").asText()).isEqualTo(event.getId().toString());
        assertThat(json.get("eventType").asText()).isEqualTo("InventoryReserved");
        assertThat(json.get("version").asInt()).isEqualTo(1);
        assertThat(json.get("orderId").asText()).isEqualTo(orderId.toString());
        assertThat(json.at("/payload/reservationId").asText()).isEqualTo(reservationId.toString());
    }

    @Test
    void shouldSaveRejectedEventWithReasonWhenOrderRejected() throws Exception {
        // given
        UUID orderId = UUID.randomUUID();

        // when
        new InventoryOutbox(repository, objectMapper).rejected(orderId, "out of stock");

        // then
        OutboxEvent event = savedEvent();
        assertThat(event.getTopic()).isEqualTo(Topics.INVENTORY_REJECTED);
        JsonNode json = objectMapper.readTree(event.getPayload());
        assertThat(json.get("eventType").asText()).isEqualTo("InventoryRejected");
        assertThat(json.at("/payload/reason").asText()).isEqualTo("out of stock");
    }
}
