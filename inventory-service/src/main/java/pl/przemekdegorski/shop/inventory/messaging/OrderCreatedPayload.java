package pl.przemekdegorski.shop.inventory.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;
import java.util.UUID;

/**
 * Payload of "orders.created". Only the fields this service needs are declared (what and how much
 * to reserve), the rest (customer, prices, currency) is ignored.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderCreatedPayload(List<Item> items) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Item(UUID productId, int quantity) {
    }
}
