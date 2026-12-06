package pl.przemekdegorski.shop.order.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.przemekdegorski.shop.order.domain.Order;
import pl.przemekdegorski.shop.order.domain.OrderNotFoundException;
import pl.przemekdegorski.shop.order.domain.ProcessedEvent;
import pl.przemekdegorski.shop.order.outbox.OrderOutbox;
import pl.przemekdegorski.shop.order.repository.OrderRepository;
import pl.przemekdegorski.shop.order.repository.ProcessedEventRepository;

import java.util.UUID;

/**
 * Reacts to inventory-service's answers: the next steps of the saga.
 *
 * <p>Every method runs in one transaction that contains: the duplicate check, the change of the
 * order, the new outbox events and the "processed" mark. Either all of it is saved, or none,
 * so a failure in the middle leaves nothing behind and the redelivered message is handled again.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InventoryEventHandler {

    private static final String RESERVED = "InventoryReserved";
    private static final String REJECTED = "InventoryRejected";

    private final OrderRepository orderRepository;
    private final ProcessedEventRepository processedEvents;
    private final OrderOutbox orderOutbox;

    @Transactional
    public void handleReserved(UUID eventId, UUID orderId) {
        if (processedEvents.existsById(eventId)) {
            log.info("Event {} was already processed, skipping", eventId);
            return;
        }
        Order order = findOrder(orderId);

        switch (order.getStatus()) {
            case PENDING -> {
                order.confirm();
                orderOutbox.statusChanged(order);
            }
            case CANCELLED -> {
                // The race: the customer cancelled while the stock was being reserved. The reservation
                // now exists for a cancelled order, so ask inventory-service to release it (again).
                log.info("Order {} is already cancelled, requesting release of the reservation", orderId);
                orderOutbox.orderCancelled(order);
            }
            default -> log.info("Order {} is {}, ignoring the reservation", orderId, order.getStatus());
        }
        processedEvents.save(ProcessedEvent.of(eventId, RESERVED));
    }

    @Transactional
    public void handleRejected(UUID eventId, UUID orderId, String reason) {
        if (processedEvents.existsById(eventId)) {
            log.info("Event {} was already processed, skipping", eventId);
            return;
        }
        Order order = findOrder(orderId);

        switch (order.getStatus()) {
            case PENDING -> {
                log.info("Order {} rejected by inventory: {}", orderId, reason);
                order.reject();
                orderOutbox.statusChanged(order);
            }
            default -> log.info("Order {} is {}, ignoring the rejection", orderId, order.getStatus());
        }
        processedEvents.save(ProcessedEvent.of(eventId, REJECTED));
    }

    private Order findOrder(UUID orderId) {
        return orderRepository.findById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));
    }
}
