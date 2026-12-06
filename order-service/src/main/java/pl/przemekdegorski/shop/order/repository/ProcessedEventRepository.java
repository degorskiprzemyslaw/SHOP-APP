package pl.przemekdegorski.shop.order.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pl.przemekdegorski.shop.order.domain.ProcessedEvent;

import java.util.UUID;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {
}
