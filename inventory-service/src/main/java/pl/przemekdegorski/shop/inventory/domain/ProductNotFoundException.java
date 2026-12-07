package pl.przemekdegorski.shop.inventory.domain;

import java.util.UUID;

/**
 * Thrown when a product with the given id does not exist.
 */
public class ProductNotFoundException extends RuntimeException {

    public ProductNotFoundException(UUID productId) {
        super("Product %s not found".formatted(productId));
    }
}
