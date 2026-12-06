package pl.przemekdegorski.shop.order.messaging;

/**
 * Names of the Kafka topics this service publishes to.
 */
public final class Topics {

    public static final String ORDERS_CREATED = "orders.created";
    public static final String ORDERS_CANCELLED = "orders.cancelled";
    public static final String ORDERS_STATUS_CHANGED = "orders.status-changed";

    public static final String INVENTORY_RESERVED = "inventory.reserved";
    public static final String INVENTORY_REJECTED = "inventory.rejected";

    public static final String DLT_SUFFIX = ".DLT";
    public static final String INVENTORY_RESERVED_DLT = INVENTORY_RESERVED + DLT_SUFFIX;
    public static final String INVENTORY_REJECTED_DLT = INVENTORY_REJECTED + DLT_SUFFIX;

    private Topics() {
    }
}
