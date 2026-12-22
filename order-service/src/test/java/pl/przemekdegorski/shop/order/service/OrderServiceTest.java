package pl.przemekdegorski.shop.order.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import pl.przemekdegorski.shop.order.domain.*;
import pl.przemekdegorski.shop.order.outbox.OrderOutbox;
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
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderOutbox orderOutbox;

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
    void shouldRecordOrderCreatedEventWhenPlacingOrder() {
        // given
        given(orderRepository.save(any(Order.class))).willAnswer(invocation -> invocation.getArgument(0));
        List<OrderLine> lines = List.of(new OrderLine(UUID.randomUUID(), 1, new BigDecimal("5.00")));

        // when
        Order order = orderService.placeOrder("customer-1", "PLN", lines);

        // then
        then(orderOutbox).should().orderCreated(order);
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
    void shouldReturnAllOrdersWhenCustomerIdIsNotGiven() {
        // given
        PageRequest pageable = PageRequest.of(0, 20);
        Page<Order> page = new PageImpl<>(List.of(sampleOrder()), pageable, 1);
        given(orderRepository.findAll(pageable)).willReturn(page);

        // when
        Page<Order> result = orderService.getOrders(null, pageable);

        // then
        assertThat(result).isSameAs(page);
        then(orderRepository).should(never()).findByCustomerId(any(), any());
    }

    @Test
    void shouldReturnAllOrdersWhenCustomerIdIsBlank() {
        // given
        PageRequest pageable = PageRequest.of(0, 20);
        Page<Order> page = new PageImpl<>(List.of(sampleOrder()), pageable, 1);
        given(orderRepository.findAll(pageable)).willReturn(page);

        // when
        Page<Order> result = orderService.getOrders("  ", pageable);

        // then
        assertThat(result).isSameAs(page);
        then(orderRepository).should(never()).findByCustomerId(any(), any());
    }

    @Test
    void shouldReturnOrdersOfCustomerWhenCustomerIdIsGiven() {
        // given
        PageRequest pageable = PageRequest.of(0, 20);
        Page<Order> page = new PageImpl<>(List.of(sampleOrder()), pageable, 1);
        given(orderRepository.findByCustomerId("customer-1", pageable)).willReturn(page);

        // when
        Page<Order> result = orderService.getOrders("customer-1", pageable);

        // then
        assertThat(result).isSameAs(page);
        then(orderRepository).should(never()).findAll(any(Pageable.class));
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
        then(orderOutbox).should().orderCancelled(order);
        then(orderOutbox).should().statusChanged(order);
    }

    @Test
    void shouldNotRecordEventWhenCancellationIsNotAllowed() {
        // given
        Order order = sampleOrder();
        order.cancel();
        given(orderRepository.findWithItemsById(order.getId())).willReturn(Optional.of(order));

        // when / then
        assertThatThrownBy(() -> orderService.cancelOrder(order.getId()))
                .isInstanceOf(IllegalOrderStateException.class);
        then(orderOutbox).should(never()).orderCancelled(any());
        then(orderOutbox).should(never()).statusChanged(any());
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
