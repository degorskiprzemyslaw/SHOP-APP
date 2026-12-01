package pl.przemekdegorski.shop.order.api.dto;

import pl.przemekdegorski.shop.order.domain.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Short view of an order for lists. It has no items, so building a list does not load them.
 */
public record OrderSummaryResponse(
        UUID id,
        String customerId,
        OrderStatus status,
        BigDecimal totalAmount,
        String currency,
        Instant createdAt
) {
}
