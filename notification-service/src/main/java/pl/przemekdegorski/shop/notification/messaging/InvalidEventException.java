package pl.przemekdegorski.shop.notification.messaging;

/**
 * A received message cannot be understood (broken JSON, missing ids). Retrying cannot help,
 * so the error handler sends such a message straight to the dead letter topic.
 */
public class InvalidEventException extends RuntimeException {

    public InvalidEventException(String message) {
        super(message);
    }

    public InvalidEventException(String message, Throwable cause) {
        super(message, cause);
    }
}
