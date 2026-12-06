package pl.przemekdegorski.shop.order.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Payload of "inventory.rejected". Only the fields this service uses are declared,
 * unknown fields are ignored, so inventory-service can add more without breaking us.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record InventoryRejectedPayload(String reason) {
}
