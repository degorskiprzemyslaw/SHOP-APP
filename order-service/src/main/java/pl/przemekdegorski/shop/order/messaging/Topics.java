package pl.przemekdegorski.shop.order.messaging;

/**
 * Names of the Kafka topics this service publishes to.
 */
public final class Topics {

    public static final String ORDERS_CREATED = "orders.created";
    public static final String ORDERS_CANCELLED = "orders.cancelled";

    private Topics() {
    }
}
