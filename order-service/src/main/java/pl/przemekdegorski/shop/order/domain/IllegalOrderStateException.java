package pl.przemekdegorski.shop.order.domain;

import java.util.UUID;

/**
 * Thrown when an operation is not allowed in the current status of an order,
 * for example confirming an order that has already been cancelled.
 */
public class IllegalOrderStateException extends RuntimeException {

    public IllegalOrderStateException(UUID orderId, OrderStatus currentStatus, String action) {
        super("Cannot %s order %s in status %s".formatted(action, orderId, currentStatus));
    }
}
