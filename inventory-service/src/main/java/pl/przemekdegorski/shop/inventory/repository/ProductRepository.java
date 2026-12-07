package pl.przemekdegorski.shop.inventory.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pl.przemekdegorski.shop.inventory.domain.Product;

import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID> {
}
