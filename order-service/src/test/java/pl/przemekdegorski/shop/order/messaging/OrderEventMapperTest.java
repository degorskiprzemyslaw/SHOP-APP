package pl.przemekdegorski.shop.order.messaging;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import pl.przemekdegorski.shop.order.domain.Order;
import pl.przemekdegorski.shop.order.domain.OrderLine;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OrderEventMapperTest {

    private final OrderEventMapper mapper = Mappers.getMapper(OrderEventMapper.class);

    @Test
    void shouldMapOrderWithItemsToCreatedPayload() {
        // given
        UUID productId = UUID.randomUUID();
        Order order = Order.place("customer-1", "PLN",
                List.of(new OrderLine(productId, 2, new BigDecimal("10.50"))));

        // when
        OrderCreatedPayload payload = mapper.toCreatedPayload(order);

        // then
        assertThat(payload.customerId()).isEqualTo("customer-1");
        assertThat(payload.currency()).isEqualTo("PLN");
        assertThat(payload.totalAmount()).isEqualByComparingTo("21.00");
        assertThat(payload.items()).singleElement().satisfies(item -> {
            assertThat(item.productId()).isEqualTo(productId);
            assertThat(item.quantity()).isEqualTo(2);
            assertThat(item.unitPrice()).isEqualByComparingTo("10.50");
        });
    }

    @Test
    void shouldMapOrderToCancelledPayload() {
        // given
        Order order = Order.place("customer-1", "PLN",
                List.of(new OrderLine(UUID.randomUUID(), 1, new BigDecimal("1.00"))));

        // when
        OrderCancelledPayload payload = mapper.toCancelledPayload(order);

        // then
        assertThat(payload.customerId()).isEqualTo("customer-1");
    }

    @Test
    void shouldMapOrderToStatusChangedPayloadWithStatusAsText() {
        // given
        Order order = Order.place("customer-1", "PLN",
                List.of(new OrderLine(UUID.randomUUID(), 1, new BigDecimal("1.00"))));
        order.confirm();

        // when
        OrderStatusChangedPayload payload = mapper.toStatusChangedPayload(order);

        // then
        assertThat(payload.customerId()).isEqualTo("customer-1");
        assertThat(payload.status()).isEqualTo("CONFIRMED");
    }
}
