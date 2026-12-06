package pl.przemekdegorski.shop.order.messaging;

/**
 * Payload of "orders.status-changed". The status is a plain string (e.g. "CONFIRMED"),
 * so the contract does not depend on the Java enum.
 */
public record OrderStatusChangedPayload(String customerId, String status) {
}
