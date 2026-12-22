package pl.przemekdegorski.shop.order.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.przemekdegorski.shop.order.domain.Order;
import pl.przemekdegorski.shop.order.domain.OrderLine;
import pl.przemekdegorski.shop.order.domain.OrderNotFoundException;
import pl.przemekdegorski.shop.order.outbox.OrderOutbox;
import pl.przemekdegorski.shop.order.repository.OrderRepository;

import java.util.List;
import java.util.UUID;

/**
 * Application service: owns the transactions and orchestrates the domain.
 * It works on domain types only and knows nothing about the REST layer.
 */
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderOutbox orderOutbox;

    @Transactional
    public Order placeOrder(String customerId, String currency, List<OrderLine> lines) {
        Order order = Order.place(customerId, currency, lines);
        Order saved = orderRepository.save(order);
        orderOutbox.orderCreated(saved);
        return saved;
    }

    @Transactional(readOnly = true)
    public Order getOrder(UUID id) {
        return orderRepository.findWithItemsById(id)
                .orElseThrow(() -> new OrderNotFoundException(id));
    }

    /**
     * Returns a page of orders, optionally only those of one customer.
     * Items are not loaded, so the result must be mapped to a summary.
     */
    @Transactional(readOnly = true)
    public Page<Order> getOrders(String customerId, Pageable pageable) {
        if (customerId == null || customerId.isBlank()) {
            return orderRepository.findAll(pageable);
        }
        return orderRepository.findByCustomerId(customerId, pageable);
    }

    @Transactional
    public Order cancelOrder(UUID id) {
        Order order = orderRepository.findWithItemsById(id)
                .orElseThrow(() -> new OrderNotFoundException(id));
        order.cancel();
        orderOutbox.orderCancelled(order);
        orderOutbox.statusChanged(order);
        return order; // the entity is managed, so the status change is saved when the transaction commits
    }
}
