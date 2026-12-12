package pl.przemekdegorski.shop.notification.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Payload of "orders.status-changed": this service's own view of the message sent by order-service.
 * The status is a plain string (e.g. "CONFIRMED"), so a status added in the future does not break reading.
 * Unknown fields are ignored, so order-service can add data without breaking this consumer.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderStatusChangedPayload(String customerId, String status) {
}
