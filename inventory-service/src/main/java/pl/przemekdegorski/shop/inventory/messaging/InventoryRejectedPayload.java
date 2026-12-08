package pl.przemekdegorski.shop.inventory.messaging;

/**
 * Payload of "inventory.rejected": the order cannot be fulfilled, with a human readable reason.
 */
public record InventoryRejectedPayload(String reason) {
}
