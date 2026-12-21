package pl.przemekdegorski.shop.inventory.api;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import pl.przemekdegorski.shop.inventory.api.dto.CreateProductRequest;
import pl.przemekdegorski.shop.inventory.api.dto.ProductResponse;
import pl.przemekdegorski.shop.inventory.api.dto.UpdateStockRequest;
import pl.przemekdegorski.shop.inventory.api.mapper.ProductMapper;
import pl.przemekdegorski.shop.inventory.domain.Product;
import pl.przemekdegorski.shop.inventory.service.ProductService;

import java.math.BigDecimal;
import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;
    private final ProductMapper productMapper;

    /**
     * The product exists as soon as the request is handled, so the answer is 201 Created
     * (unlike an order, which is only accepted for later processing).
     */
    @PostMapping
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody CreateProductRequest request) {
        Product product = productService.createProduct(request.name(), request.price(), request.stock());

        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(product.getId())
                .toUri();

        return ResponseEntity.created(location).body(productMapper.toResponse(product));
    }

    @GetMapping("/{id}")
    public ProductResponse get(@PathVariable UUID id) {
        return productMapper.toResponse(productService.getProduct(id));
    }

    @GetMapping
    public PagedModel<ProductResponse> list(@PageableDefault(size = 20, sort = "name") Pageable pageable) {
        Page<ProductResponse> page = productService.getProducts(pageable).map(productMapper::toResponse);
        return new PagedModel<>(page);
    }

    /**
     * Sets the available stock to an absolute value (a manual correction).
     */
    @PutMapping("/{id}/stock")
    public ProductResponse updateStock(@PathVariable UUID id, @Valid @RequestBody UpdateStockRequest request) {
        return productMapper.toResponse(productService.updateStock(id, request.stock()));
    }
}
