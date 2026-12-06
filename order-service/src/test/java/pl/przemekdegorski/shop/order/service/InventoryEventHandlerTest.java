package pl.przemekdegorski.shop.order.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.przemekdegorski.shop.order.domain.Order;
import pl.przemekdegorski.shop.order.domain.OrderLine;
import pl.przemekdegorski.shop.order.domain.OrderNotFoundException;
import pl.przemekdegorski.shop.order.domain.OrderStatus;
import pl.przemekdegorski.shop.order.domain.ProcessedEvent;
import pl.przemekdegorski.shop.order.outbox.OrderOutbox;
import pl.przemekdegorski.shop.order.repository.OrderRepository;
import pl.przemekdegorski.shop.order.repository.ProcessedEventRepository;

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
class InventoryEventHandlerTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ProcessedEventRepository processedEvents;

    @Mock
    private OrderOutbox orderOutbox;

    @InjectMocks
    private InventoryEventHandler handler;

    private Order orderInStatus(OrderStatus status) {
        Order order = Order.place("customer-1", "PLN",
                List.of(new OrderLine(UUID.randomUUID(), 1, new BigDecimal("10.00"))));
        switch (status) {
            case CONFIRMED -> order.confirm();
            case REJECTED -> order.reject();
            case CANCELLED -> order.cancel();
            default -> { /* PENDING is the initial status */ }
        }
        given(orderRepository.findById(order.getId())).willReturn(Optional.of(order));
        return order;
    }

    @Test
    void shouldConfirmOrderAndRecordStatusChangeWhenReservedForPendingOrder() {
        // given
        Order order = orderInStatus(OrderStatus.PENDING);
        UUID eventId = UUID.randomUUID();

        // when
        handler.handleReserved(eventId, order.getId());

        // then
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        then(orderOutbox).should().statusChanged(order);
        ArgumentCaptor<ProcessedEvent> captor = ArgumentCaptor.forClass(ProcessedEvent.class);
        then(processedEvents).should().save(captor.capture());
        assertThat(captor.getValue().getEventId()).isEqualTo(eventId);
    }

    @Test
    void shouldDoNothingWhenEventWasAlreadyProcessed() {
        // given
        UUID eventId = UUID.randomUUID();
        given(processedEvents.existsById(eventId)).willReturn(true);

        // when
        handler.handleReserved(eventId, UUID.randomUUID());

        // then
        then(orderRepository).shouldHaveNoInteractions();
        then(orderOutbox).shouldHaveNoInteractions();
        then(processedEvents).should(never()).save(any());
    }

    @Test
    void shouldRequestReleaseAndKeepStatusWhenReservedForCancelledOrder() {
        // given
        Order order = orderInStatus(OrderStatus.CANCELLED);

        // when
        handler.handleReserved(UUID.randomUUID(), order.getId());

        // then
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        then(orderOutbox).should().orderCancelled(order);
        then(orderOutbox).should(never()).statusChanged(any());
        then(processedEvents).should().save(any(ProcessedEvent.class));
    }

    @Test
    void shouldIgnoreReservationWhenOrderIsAlreadyConfirmed() {
        // given
        Order order = orderInStatus(OrderStatus.CONFIRMED);

        // when
        handler.handleReserved(UUID.randomUUID(), order.getId());

        // then
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        then(orderOutbox).shouldHaveNoInteractions();
        then(processedEvents).should().save(any(ProcessedEvent.class));
    }

    @Test
    void shouldRejectOrderAndRecordStatusChangeWhenRejectedForPendingOrder() {
        // given
        Order order = orderInStatus(OrderStatus.PENDING);

        // when
        handler.handleRejected(UUID.randomUUID(), order.getId(), "out of stock");

        // then
        assertThat(order.getStatus()).isEqualTo(OrderStatus.REJECTED);
        then(orderOutbox).should().statusChanged(order);
        then(processedEvents).should().save(any(ProcessedEvent.class));
    }

    @Test
    void shouldIgnoreRejectionWhenOrderIsAlreadyCancelled() {
        // given
        Order order = orderInStatus(OrderStatus.CANCELLED);

        // when
        handler.handleRejected(UUID.randomUUID(), order.getId(), "out of stock");

        // then
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        then(orderOutbox).shouldHaveNoInteractions();
        then(processedEvents).should().save(any(ProcessedEvent.class));
    }

    @Test
    void shouldThrowAndNotMarkProcessedWhenOrderDoesNotExist() {
        // given
        UUID orderId = UUID.randomUUID();
        given(orderRepository.findById(orderId)).willReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> handler.handleReserved(UUID.randomUUID(), orderId))
                .isInstanceOf(OrderNotFoundException.class);
        then(processedEvents).should(never()).save(any());
    }
}
