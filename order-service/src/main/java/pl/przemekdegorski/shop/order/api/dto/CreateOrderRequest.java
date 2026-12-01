package pl.przemekdegorski.shop.order.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.util.List;

public record CreateOrderRequest(

        @NotBlank
        @Size(max = 64)
        String customerId,

        @NotBlank
        @Pattern(regexp = "[A-Za-z]{3}", message = "must be a 3-letter currency code")
        String currency,

        @NotEmpty
        List<@NotNull @Valid OrderItemRequest> items
) {
}
