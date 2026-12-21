package pl.przemekdegorski.shop.inventory.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductTest {

    @Test
    void shouldCreateProductWithGivenStockWhenCreated() {
        // when
        Product product = Product.create("Keyboard", new BigDecimal("99.99"), 10);

        // then
        assertThat(product.getId()).isNotNull();
        assertThat(product.getName()).isEqualTo("Keyboard");
        assertThat(product.getPrice()).isEqualByComparingTo("99.99");
        assertThat(product.getStock()).isEqualTo(10);
        assertThat(product.getCreatedAt()).isNotNull();
    }

    @Test
    void shouldRejectBlankNameWhenCreated() {
        assertThatThrownBy(() -> Product.create(" ", new BigDecimal("99.99"), 10))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectNegativeStockWhenCreated() {
        assertThatThrownBy(() -> Product.create("Keyboard", new BigDecimal("99.99"), -1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldDecreaseStockWhenReserved() {
        // given
        Product product = Product.create("Keyboard", new BigDecimal("99.99"), 10);

        // when
        product.reserve(4);

        // then
        assertThat(product.getStock()).isEqualTo(6);
    }

    @Test
    void shouldAllowReservingAllUnitsWhenQuantityEqualsStock() {
        // given
        Product product = Product.create("Keyboard", new BigDecimal("99.99"), 3);

        // when
        product.reserve(3);

        // then
        assertThat(product.getStock()).isZero();
    }

    @Test
    void shouldThrowAndKeepStockWhenReservingMoreThanAvailable() {
        // given
        Product product = Product.create("Keyboard", new BigDecimal("99.99"), 3);

        // when / then
        assertThatThrownBy(() -> product.reserve(4))
                .isInstanceOf(InsufficientStockException.class);
        assertThat(product.getStock()).isEqualTo(3);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void shouldRejectNonPositiveQuantityWhenReserved(int quantity) {
        // given
        Product product = Product.create("Keyboard", new BigDecimal("99.99"), 3);

        // when / then
        assertThatThrownBy(() -> product.reserve(quantity))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldIncreaseStockWhenReleased() {
        // given
        Product product = Product.create("Keyboard", new BigDecimal("99.99"), 3);

        // when
        product.release(2);

        // then
        assertThat(product.getStock()).isEqualTo(5);
    }

    @Test
    void shouldSetAbsoluteStockWhenChanged() {
        // given
        Product product = Product.create("Keyboard", new BigDecimal("99.99"), 3);

        // when
        product.changeStock(50);

        // then
        assertThat(product.getStock()).isEqualTo(50);
    }

    @Test
    void shouldRejectNegativeStockWhenChanged() {
        // given
        Product product = Product.create("Keyboard", new BigDecimal("99.99"), 3);

        // when / then
        assertThatThrownBy(() -> product.changeStock(-1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectNegativePriceWhenCreated() {
        assertThatThrownBy(() -> Product.create("Keyboard", new BigDecimal("-0.01"), 10))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectNullPriceWhenCreated() {
        assertThatThrownBy(() -> Product.create("Keyboard", null, 10))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldAcceptZeroPriceWhenCreated() {
        // when
        Product product = Product.create("Free sticker", BigDecimal.ZERO, 10);

        // then
        assertThat(product.getPrice()).isEqualByComparingTo("0");
    }
}
