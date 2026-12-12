package pl.przemekdegorski.shop.notification.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.przemekdegorski.shop.notification.domain.Notification;

/**
 * Simulated delivery: writes the notification to the log.
 */
@Slf4j
@Component
public class LoggingNotificationSender implements NotificationSender {

    @Override
    public void send(Notification notification) {
        log.info("Notification for customer {} (order {}): {}",
                notification.getCustomerId(), notification.getOrderId(), notification.getMessage());
    }
}
