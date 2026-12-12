package pl.przemekdegorski.shop.notification.messaging;

/**
 * Names of the Kafka topics this service uses.
 */
public final class Topics {

    public static final String ORDERS_STATUS_CHANGED = "orders.status-changed";

    public static final String DLT_SUFFIX = ".DLT";
    public static final String ORDERS_STATUS_CHANGED_DLT = ORDERS_STATUS_CHANGED + DLT_SUFFIX;

    private Topics() {
    }
}
