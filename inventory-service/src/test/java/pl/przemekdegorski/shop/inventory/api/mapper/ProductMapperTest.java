package pl.przemekdegorski.shop.inventory.api.mapper;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import pl.przemekdegorski.shop.inventory.api.dto.ProductResponse;
import pl.przemekdegorski.shop.inventory.domain.Product;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ProductMapperTest {

    private final ProductMapper mapper = Mappers.getMapper(ProductMapper.class);

    @Test
    void shouldMapAllFieldsWhenMappingProductToResponse() {
        // given
        Product product = Product.create("Keyboard", new BigDecimal("99.99"), 10);

        // when
        ProductResponse response = mapper.toResponse(product);

        // then
        assertThat(response.id()).isEqualTo(product.getId());
        assertThat(response.name()).isEqualTo("Keyboard");
        assertThat(response.price()).isEqualByComparingTo("99.99");
        assertThat(response.stock()).isEqualTo(10);
        assertThat(response.createdAt()).isEqualTo(product.getCreatedAt());
        assertThat(response.updatedAt()).isEqualTo(product.getUpdatedAt());
    }
}
