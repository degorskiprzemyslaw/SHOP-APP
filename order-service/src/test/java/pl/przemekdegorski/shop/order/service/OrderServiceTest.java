package pl.przemekdegorski.shop.order.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.przemekdegorski.shop.order.domain.Order;
import pl.przemekdegorski.shop.order.domain.OrderLine;
import pl.przemekdegorski.shop.order.domain.OrderNotFoundException;
import pl.przemekdegorski.shop.order.domain.OrderStatus;
import pl.przemekdegorski.shop.order.repository.OrderRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @InjectMocks
    private OrderService orderService;

    private Order sampleOrder() {
        return Order.place("customer-1", "PLN",
                List.of(new OrderLine(UUID.randomUUID(), 1, new BigDecimal("10.00"))));
    }

    @Test
    void shouldSavePendingOrderWhenPlacingOrder() {
        // given
        given(orderRepository.save(any(Order.class))).willAnswer(invocation -> invocation.getArgument(0));
        List<OrderLine> lines = List.of(new OrderLine(UUID.randomUUID(), 2, new BigDecimal("5.00")));

        // when
        Order order = orderService.placeOrder("customer-1", "PLN", lines);

        // then
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(order.getTotalAmount()).isEqualByComparingTo("10.00");
        then(orderRepository).should().save(order);
    }

    @Test
    void shouldReturnOrderWhenOrderExists() {
        // given
        Order order = sampleOrder();
        given(orderRepository.findWithItemsById(order.getId())).willReturn(Optional.of(order));

        // when
        Order result = orderService.getOrder(order.getId());

        // then
        assertThat(result).isSameAs(order);
    }

    @Test
    void shouldThrowWhenGettingNonExistentOrder() {
        // given
        UUID id = UUID.randomUUID();
        given(orderRepository.findWithItemsById(id)).willReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> orderService.getOrder(id))
                .isInstanceOf(OrderNotFoundException.class);
    }

    @Test
    void shouldCancelOrderWhenOrderExists() {
        // given
        Order order = sampleOrder();
        given(orderRepository.findWithItemsById(order.getId())).willReturn(Optional.of(order));

        // when
        Order cancelled = orderService.cancelOrder(order.getId());

        // then
        assertThat(cancelled.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void shouldThrowWhenCancellingNonExistentOrder() {
        // given
        UUID id = UUID.randomUUID();
        given(orderRepository.findWithItemsById(id)).willReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> orderService.cancelOrder(id))
                .isInstanceOf(OrderNotFoundException.class);
    }
}
