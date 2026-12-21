package pl.przemekdegorski.shop.inventory.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.przemekdegorski.shop.inventory.domain.Product;
import pl.przemekdegorski.shop.inventory.domain.ProductNotFoundException;
import pl.przemekdegorski.shop.inventory.repository.ProductRepository;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Application service for managing products and their stock. It works on domain types only.
 */
@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;

    @Transactional
    public Product createProduct(String name, BigDecimal price, int stock) {
        return productRepository.save(Product.create(name, price, stock));
    }

    @Transactional(readOnly = true)
    public Product getProduct(UUID id) {
        return productRepository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public Page<Product> getProducts(Pageable pageable) {
        return productRepository.findAll(pageable);
    }

    @Transactional
    public Product updateStock(UUID id, int stock) {
        Product product = productRepository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
        product.changeStock(stock);
        return product; // the entity is managed, so the change is saved when the transaction commits
    }
}
