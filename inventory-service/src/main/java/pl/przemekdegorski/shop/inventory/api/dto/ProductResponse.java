package pl.przemekdegorski.shop.inventory.api.dto;

import java.time.Instant;
import java.util.UUID;

public record ProductResponse(
        UUID id,
        String name,
        int stock,
        Instant createdAt,
        Instant updatedAt
) {
}
