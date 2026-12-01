package pl.przemekdegorski.shop.order.domain;

import java.util.UUID;

/**
 * Thrown when an order with the given id does not exist.
 */
public class OrderNotFoundException extends RuntimeException {

    public OrderNotFoundException(UUID orderId) {
        super("Order %s not found".formatted(orderId));
    }
}
