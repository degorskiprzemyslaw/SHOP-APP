package pl.przemekdegorski.shop.inventory.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ProductResponse(
        UUID id,
        String name,
        BigDecimal price,
        int stock,
        Instant createdAt,
        Instant updatedAt
) {
}
