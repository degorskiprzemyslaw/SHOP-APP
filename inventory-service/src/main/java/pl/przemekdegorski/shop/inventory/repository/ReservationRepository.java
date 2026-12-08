package pl.przemekdegorski.shop.inventory.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import pl.przemekdegorski.shop.inventory.domain.Reservation;

import java.util.Optional;
import java.util.UUID;

public interface ReservationRepository extends JpaRepository<Reservation, UUID> {

    boolean existsByOrderId(UUID orderId);

    // Items are loaded together with the reservation, outside a transaction they would be lazy
    @EntityGraph(attributePaths = "items")
    Optional<Reservation> findWithItemsByOrderId(UUID orderId);
}
