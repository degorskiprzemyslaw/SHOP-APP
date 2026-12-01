package pl.przemekdegorski.shop.order.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderTest {

    private static final UUID PRODUCT_A = UUID.randomUUID();
    private static final UUID PRODUCT_B = UUID.randomUUID();

    @Test
    void shouldNewOrderBeInPendingStatusWithCalculatedTotal() {
        Order order = newOrder();

        assertThat(order.getId()).isNotNull();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(order.getTotalAmount()).isEqualByComparingTo("25.00");
        assertThat(order.getCurrency()).isEqualTo("PLN");
        assertThat(order.getItems()).hasSize(2);
    }

    @Test
    void shouldThrowWhenOrderContainsNoItem() {
        assertThatThrownBy(() -> Order.place("customer-1", "PLN", List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shoudThrowWhenOrderLineHasNonPositiveQuantity() {
        assertThatThrownBy(() -> new OrderLine(PRODUCT_A, 0, BigDecimal.TEN))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldConfirmPendingOrder() {
        Order order = newOrder();

        order.confirm();

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order.getUpdatedAt()).isAfterOrEqualTo(order.getCreatedAt());
    }

    @Test
    void shouldRejectPendingOrder() {
        Order order = newOrder();

        order.reject();

        assertThat(order.getStatus()).isEqualTo(OrderStatus.REJECTED);
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, names = {"PENDING", "CONFIRMED"})
    void shouldCancelPendingOrConfirmedOrder(OrderStatus status) {
        Order order = orderIn(status);

        order.cancel();

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, names = {"REJECTED", "CANCELLED"})
    void shouldThrowWhenCancelRejectedOrCancelledOrder(OrderStatus status) {
        Order order = orderIn(status);

        assertThatThrownBy(order::cancel).isInstanceOf(IllegalOrderStateException.class);
        assertThat(order.getStatus()).isEqualTo(status);
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, mode = EnumSource.Mode.EXCLUDE, names = "PENDING")
    void shouldThrowWhenConfirmNotPendingOrder(OrderStatus status) {
        Order order = orderIn(status);

        assertThatThrownBy(order::confirm).isInstanceOf(IllegalOrderStateException.class);
        assertThat(order.getStatus()).isEqualTo(status);
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, mode = EnumSource.Mode.EXCLUDE, names = "PENDING")
    void shouldThrowWhenRejectNotPendingOrder(OrderStatus status) {
        Order order = orderIn(status);

        assertThatThrownBy(order::reject).isInstanceOf(IllegalOrderStateException.class);
        assertThat(order.getStatus()).isEqualTo(status);
    }

    private Order newOrder() {
        return Order.place("customer-1", "pln", List.of(
                new OrderLine(PRODUCT_A, 2, new BigDecimal("10.50")),
                new OrderLine(PRODUCT_B, 1, new BigDecimal("4.00"))));
    }

    private Order orderIn(OrderStatus status) {
        Order order = newOrder();
        switch (status) {
            case PENDING -> { }
            case CONFIRMED -> order.confirm();
            case REJECTED -> order.reject();
            case CANCELLED -> order.cancel();
        }
        return order;
    }
}
