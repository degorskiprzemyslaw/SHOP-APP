package pl.przemekdegorski.shop.inventory.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record CreateProductRequest(

        @NotBlank
        @Size(max = 200)
        String name,

        @NotNull
        @PositiveOrZero
        Integer stock
) {
}
