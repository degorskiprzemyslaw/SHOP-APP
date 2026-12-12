package pl.przemekdegorski.shop.notification.service;

import pl.przemekdegorski.shop.notification.domain.Notification;

/**
 * Delivers a notification to the customer. The current implementation only logs it;
 * a real one (e-mail, SMS, push) can replace it without changing the rest of the service.
 */
public interface NotificationSender {

    void send(Notification notification);
}
