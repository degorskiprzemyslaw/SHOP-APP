package pl.przemekdegorski.shop.order.api.mapper;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import pl.przemekdegorski.shop.order.api.dto.OrderItemRequest;
import pl.przemekdegorski.shop.order.api.dto.OrderResponse;
import pl.przemekdegorski.shop.order.api.dto.OrderSummaryResponse;
import pl.przemekdegorski.shop.order.domain.Order;
import pl.przemekdegorski.shop.order.domain.OrderLine;
import pl.przemekdegorski.shop.order.domain.OrderStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OrderMapperTest {

    private final OrderMapper mapper = Mappers.getMapper(OrderMapper.class);

    private final UUID productId = UUID.randomUUID();

    private Order sampleOrder() {
        return Order.place("customer-1", "PLN",
                List.of(new OrderLine(productId, 2, new BigDecimal("10.50"))));
    }

    @Test
    void shouldMapOrderToResponseWithItemsWhenMappingOrder() {
        // given
        Order order = sampleOrder();

        // when
        OrderResponse response = mapper.toResponse(order);

        // then
        assertThat(response.id()).isEqualTo(order.getId());
        assertThat(response.customerId()).isEqualTo("customer-1");
        assertThat(response.status()).isEqualTo(OrderStatus.PENDING);
        assertThat(response.currency()).isEqualTo("PLN");
        assertThat(response.totalAmount()).isEqualByComparingTo("21.00");
        assertThat(response.createdAt()).isEqualTo(order.getCreatedAt());
        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).productId()).isEqualTo(productId);
        assertThat(response.items().get(0).quantity()).isEqualTo(2);
        assertThat(response.items().get(0).unitPrice()).isEqualByComparingTo("10.50");
    }

    @Test
    void shouldMapOrderToSummaryWhenMappingOrder() {
        // given
        Order order = sampleOrder();

        // when
        OrderSummaryResponse summary = mapper.toSummary(order);

        // then
        assertThat(summary.id()).isEqualTo(order.getId());
        assertThat(summary.customerId()).isEqualTo("customer-1");
        assertThat(summary.status()).isEqualTo(OrderStatus.PENDING);
        assertThat(summary.totalAmount()).isEqualByComparingTo("21.00");
        assertThat(summary.currency()).isEqualTo("PLN");
    }

    @Test
    void shouldMapRequestItemsToOrderLinesWhenMappingRequests() {
        // given
        List<OrderItemRequest> requests = List.of(new OrderItemRequest(productId, 3, new BigDecimal("4.5")));

        // when
        List<OrderLine> lines = mapper.toLines(requests);

        // then
        assertThat(lines).hasSize(1);
        assertThat(lines.get(0).productId()).isEqualTo(productId);
        assertThat(lines.get(0).quantity()).isEqualTo(3);
        assertThat(lines.get(0).unitPrice()).isEqualByComparingTo("4.50");
    }
}
