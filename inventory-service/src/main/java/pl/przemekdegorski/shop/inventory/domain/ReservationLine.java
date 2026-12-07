package pl.przemekdegorski.shop.inventory.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Input describing one line of a reservation: which product and how many units. Validated on creation.
 */
public record ReservationLine(UUID productId, int quantity) {

    public ReservationLine {
        Objects.requireNonNull(productId, "productId must not be null");
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
    }
}
