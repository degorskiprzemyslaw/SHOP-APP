package pl.przemekdegorski.shop.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * A product and the number of units available for new reservations.
 * {@code stock} already excludes what is reserved: reserving decreases it, releasing increases it.
 *
 * <p>{@code @Version} enables optimistic locking: when two transactions change the same product at
 * the same time, the second commit fails instead of silently overwriting the first one, so the
 * stock can never go below zero or lose an update.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // required by JPA
@Entity
@Table(name = "products")
public class Product {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private int stock;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    public static Product create(String name, BigDecimal price, int stock) {
        requireName(name);
        requireValidPrice(price);
        requireNotNegative(stock);

        Product product = new Product();
        product.id = UUID.randomUUID();
        product.name = name;
        product.price = price;
        product.stock = stock;
        product.createdAt = Instant.now();
        product.updatedAt = product.createdAt;
        return product;
    }

    /**
     * Tells whether the given number of units can be reserved now. It does not change anything,
     * so a reservation of several products can be checked completely before any stock is touched.
     */
    public boolean canReserve(int quantity) {
        return quantity > 0 && quantity <= stock;
    }

    /**
     * Takes units out of the available stock for a reservation.
     *
     * @throws InsufficientStockException when fewer units are available
     */
    public void reserve(int quantity) {
        requirePositive(quantity);
        if (quantity > stock) {
            throw new InsufficientStockException(id, quantity, stock);
        }
        changeStockTo(stock - quantity);
    }

    /**
     * Returns units to the available stock, e.g. when a reservation is released.
     */
    public void release(int quantity) {
        requirePositive(quantity);
        changeStockTo(stock + quantity);
    }

    /**
     * Sets the available stock to an absolute value (a manual correction by an administrator).
     */
    public void changeStock(int newStock) {
        requireNotNegative(newStock);
        changeStockTo(newStock);
    }

    private void changeStockTo(int newStock) {
        this.stock = newStock;
        this.updatedAt = Instant.now();
    }

    private static void requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
    }

    private static void requirePositive(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
    }

    private static void requireNotNegative(int stock) {
        if (stock < 0) {
            throw new IllegalArgumentException("stock must not be negative");
        }
    }

    private static void requireValidPrice(BigDecimal price) {
        if (price == null || price.signum() < 0) {
            throw new IllegalArgumentException("price must not be negative");
        }
    }
}
