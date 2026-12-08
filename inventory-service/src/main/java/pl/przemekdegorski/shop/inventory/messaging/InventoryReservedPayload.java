package pl.przemekdegorski.shop.inventory.messaging;

import java.util.UUID;

/**
 * Payload of "inventory.reserved": the stock was taken for the order.
 */
public record InventoryReservedPayload(UUID reservationId) {
}
