package pl.przemekdegorski.shop.inventory.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import pl.przemekdegorski.shop.inventory.domain.Product;
import pl.przemekdegorski.shop.inventory.domain.ProductNotFoundException;
import pl.przemekdegorski.shop.inventory.repository.ProductRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProductService productService;

    @Test
    void shouldSaveProductWhenCreatingProduct() {
        // given
        given(productRepository.save(any(Product.class))).willAnswer(invocation -> invocation.getArgument(0));

        // when
        Product product = productService.createProduct("Keyboard", new BigDecimal("99.99"), 10);

        // then
        assertThat(product.getName()).isEqualTo("Keyboard");
        assertThat(product.getPrice()).isEqualByComparingTo("99.99");
        assertThat(product.getStock()).isEqualTo(10);
        then(productRepository).should().save(product);
    }

    @Test
    void shouldReturnProductWhenProductExists() {
        // given
        Product product = Product.create("Keyboard", new BigDecimal("99.99"), 10);
        given(productRepository.findById(product.getId())).willReturn(Optional.of(product));

        // when
        Product result = productService.getProduct(product.getId());

        // then
        assertThat(result).isSameAs(product);
    }

    @Test
    void shouldThrowWhenGettingNonExistentProduct() {
        // given
        UUID id = UUID.randomUUID();
        given(productRepository.findById(id)).willReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> productService.getProduct(id))
                .isInstanceOf(ProductNotFoundException.class);
    }

    @Test
    void shouldReturnPageOfProductsWhenListing() {
        // given
        PageRequest pageable = PageRequest.of(0, 20);
        Page<Product> page = new PageImpl<>(List.of(Product.create("Keyboard", new BigDecimal("99.99"), 10)), pageable, 1);
        given(productRepository.findAll(pageable)).willReturn(page);

        // when
        Page<Product> result = productService.getProducts(pageable);

        // then
        assertThat(result.getContent()).hasSize(1);
    }

    @Test
    void shouldChangeStockWhenUpdatingStockOfExistingProduct() {
        // given
        Product product = Product.create("Keyboard", new BigDecimal("99.99"), 10);
        given(productRepository.findById(product.getId())).willReturn(Optional.of(product));

        // when
        Product updated = productService.updateStock(product.getId(), 50);

        // then
        assertThat(updated.getStock()).isEqualTo(50);
    }

    @Test
    void shouldThrowWhenUpdatingStockOfNonExistentProduct() {
        // given
        UUID id = UUID.randomUUID();
        given(productRepository.findById(id)).willReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> productService.updateStock(id, 5))
                .isInstanceOf(ProductNotFoundException.class);
    }
}
