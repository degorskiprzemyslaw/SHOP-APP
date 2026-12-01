package pl.przemekdegorski.shop.order.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Order aggregate. The status changes only through {@link #confirm()}, {@link #reject()}
 * and {@link #cancel()}, which enforce the allowed transitions:
 *
 * <pre>
 * PENDING   -> CONFIRMED | REJECTED | CANCELLED
 * CONFIRMED -> CANCELLED
 * </pre>
 *
 * Lombok generates only the getters and the constructor required by JPA. There are no setters,
 * and no generated toString/equals/hashCode, because they would touch the lazy {@code items}.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "orders")
public class Order {

    @Id
    private UUID id;

    @Column(name = "customer_id", nullable = false)
    private String customerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    @Column(name = "total_amount", nullable = false)
    private BigDecimal totalAmount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Getter(AccessLevel.NONE)
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    public static Order place(String customerId, String currency, List<OrderLine> lines) {
        if (customerId == null || customerId.isBlank()) {
            throw new IllegalArgumentException("customerId must not be blank");
        }
        if (currency == null || currency.length() != 3) {
            throw new IllegalArgumentException("currency must be a 3-letter code");
        }
        if (lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("order must contain at least one item");
        }

        Order order = new Order();
        order.id = UUID.randomUUID();
        order.customerId = customerId;
        order.currency = currency.toUpperCase(Locale.ROOT);
        order.status = OrderStatus.PENDING;
        order.createdAt = Instant.now();
        order.updatedAt = order.createdAt;

        BigDecimal total = BigDecimal.ZERO;
        for (OrderLine line : lines) {
            OrderItem item = new OrderItem(order, line.productId(), line.quantity(), line.unitPrice());
            order.items.add(item);
            total = total.add(item.lineTotal());
        }
        order.totalAmount = total.setScale(2, RoundingMode.HALF_UP);
        return order;
    }

    public void confirm() {
        requireStatus("confirm", OrderStatus.PENDING);
        changeStatus(OrderStatus.CONFIRMED);
    }

    public void reject() {
        requireStatus("reject", OrderStatus.PENDING);
        changeStatus(OrderStatus.REJECTED);
    }

    public void cancel() {
        requireStatus("cancel", OrderStatus.PENDING, OrderStatus.CONFIRMED);
        changeStatus(OrderStatus.CANCELLED);
    }

    private void requireStatus(String action, OrderStatus... allowed) {
        if (!Arrays.asList(allowed).contains(status)) {
            throw new IllegalOrderStateException(id, status, action);
        }
    }

    private void changeStatus(OrderStatus newStatus) {
        this.status = newStatus;
        this.updatedAt = Instant.now();
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }
}