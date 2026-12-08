package pl.przemekdegorski.shop.inventory.messaging;

/**
 * Names of the Kafka topics this service uses.
 */
public final class Topics {

    public static final String ORDERS_CREATED = "orders.created";
    public static final String ORDERS_CANCELLED = "orders.cancelled";

    public static final String INVENTORY_RESERVED = "inventory.reserved";
    public static final String INVENTORY_REJECTED = "inventory.rejected";

    public static final String DLT_SUFFIX = ".DLT";
    public static final String ORDERS_CREATED_DLT = ORDERS_CREATED + DLT_SUFFIX;
    public static final String ORDERS_CANCELLED_DLT = ORDERS_CANCELLED + DLT_SUFFIX;

    private Topics() {
    }
}
