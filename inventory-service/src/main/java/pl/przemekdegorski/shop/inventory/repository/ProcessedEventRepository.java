package pl.przemekdegorski.shop.inventory.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pl.przemekdegorski.shop.inventory.domain.ProcessedEvent;

import java.util.UUID;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {
}
