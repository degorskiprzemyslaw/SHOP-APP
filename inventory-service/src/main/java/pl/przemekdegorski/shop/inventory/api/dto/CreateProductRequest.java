package pl.przemekdegorski.shop.inventory.api.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record CreateProductRequest(

        @NotBlank
        @Size(max = 200)
        String name,

        @NotNull
        @DecimalMin("0.00")
        @Digits(integer = 17, fraction = 2)
        BigDecimal price,

        @NotNull
        @PositiveOrZero
        Integer stock
) {
}
