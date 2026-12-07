package pl.przemekdegorski.shop.inventory.domain;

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

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Units taken out of the stock for one order. There is at most one reservation per order
 * (a unique constraint on {@code order_id}). It starts as RESERVED and can be RELEASED once.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // required by JPA
@Entity
@Table(name = "reservations")
public class Reservation {

    @Id
    private UUID id;

    @Column(name = "order_id", nullable = false, unique = true)
    private UUID orderId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReservationStatus status;

    @Getter(AccessLevel.NONE)
    @OneToMany(mappedBy = "reservation", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ReservationItem> items = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    public static Reservation create(UUID orderId, List<ReservationLine> lines) {
        Objects.requireNonNull(orderId, "orderId must not be null");
        if (lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("reservation must contain at least one item");
        }

        Reservation reservation = new Reservation();
        reservation.id = UUID.randomUUID();
        reservation.orderId = orderId;
        reservation.status = ReservationStatus.RESERVED;
        reservation.createdAt = Instant.now();
        reservation.updatedAt = reservation.createdAt;
        for (ReservationLine line : lines) {
            reservation.items.add(new ReservationItem(reservation, line.productId(), line.quantity()));
        }
        return reservation;
    }

    /**
     * Marks the reservation as released. Idempotent: releasing an already released reservation
     * changes nothing.
     *
     * @return true if the status changed now, false if it was already released. The caller returns
     * the units to the stock only when this is true, so the stock is never given back twice.
     */
    public boolean release() {
        if (status == ReservationStatus.RELEASED) {
            return false;
        }
        this.status = ReservationStatus.RELEASED;
        this.updatedAt = Instant.now();
        return true;
    }

    public List<ReservationItem> getItems() {
        return Collections.unmodifiableList(items);
    }
}
