package pl.przemekdegorski.shop.order.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pl.przemekdegorski.shop.order.domain.Order;

import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {
}
