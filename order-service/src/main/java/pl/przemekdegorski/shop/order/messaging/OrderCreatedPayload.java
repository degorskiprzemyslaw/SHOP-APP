package pl.przemekdegorski.shop.order.messaging;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record OrderCreatedPayload(
        String customerId,
        BigDecimal totalAmount,
        String currency,
        List<Item> items) {

    public record Item(UUID productId, int quantity, BigDecimal unitPrice) {
    }
}
