package pl.przemekdegorski.shop.notification.service;

/**
 * Texts of the notifications. The event carries only the new status, so the wording lives here.
 * A status this class does not know (e.g. added to order-service later) still gets a generic text,
 * so the customer is informed and the message is not rejected.
 */
public final class NotificationMessages {

    private NotificationMessages() {
    }

    public static String forStatus(String status) {
        return switch (status) {
            case "CONFIRMED" -> "Your order has been confirmed.";
            case "REJECTED" -> "Your order could not be completed and has been rejected.";
            case "CANCELLED" -> "Your order has been cancelled.";
            default -> "The status of your order has changed to " + status + ".";
        };
    }
}
