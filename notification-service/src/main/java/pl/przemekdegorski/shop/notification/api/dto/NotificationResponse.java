package pl.przemekdegorski.shop.notification.api.dto;

import java.time.Instant;

public record NotificationResponse(
        String id,
        String orderId,
        String customerId,
        String type,
        String message,
        Instant createdAt
) {
}
