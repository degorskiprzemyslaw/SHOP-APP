package pl.przemekdegorski.shop.inventory.domain;

import java.util.UUID;

/**
 * Thrown when a product has fewer units available than requested.
 */
public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException(UUID productId, int requested, int available) {
        super("Product %s: requested %d, available %d".formatted(productId, requested, available));
    }
}
