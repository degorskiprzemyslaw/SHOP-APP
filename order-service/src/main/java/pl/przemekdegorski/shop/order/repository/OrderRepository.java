package pl.przemekdegorski.shop.order.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import pl.przemekdegorski.shop.order.domain.Order;

import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {

    /**
     * Loads the order together with its items in one query, so the items can be read
     * after the transaction has ended (open-in-view is disabled).
     */
    @EntityGraph(attributePaths = "items")
    Optional<Order> findWithItemsById(UUID id);
}