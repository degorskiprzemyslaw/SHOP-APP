package pl.przemekdegorski.shop.notification.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import pl.przemekdegorski.shop.notification.domain.Notification;
import pl.przemekdegorski.shop.notification.repository.NotificationRepository;

import java.util.UUID;

/**
 * Application service for notifications. It works on domain types only.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationSender notificationSender;

    /**
     * Stores a notification for a status change and then "sends" it.
     *
     * <p>Idempotent: the unique index on {@code eventId} makes a second insert of the same event fail
     * with {@link DuplicateKeyException}, which means "already handled". No transaction is needed,
     * because one notification is one document and MongoDB writes a single document atomically.
     *
     * <p>The order is deliberate: store first, send second. If the application dies between the two,
     * the notification is stored but not sent, and the redelivered event is skipped as a duplicate
     * (at most once delivery). The opposite order could send the same notification twice, which is
     * worse for a customer than a missed one in this simulation.
     *
     * @return true if the notification was created now, false if the event was a duplicate
     */
    public boolean record(UUID eventId, UUID orderId, String customerId, String status) {
        Notification notification = Notification.create(
                eventId, orderId, customerId, status, NotificationMessages.forStatus(status));
        try {
            notificationRepository.insert(notification);
        } catch (DuplicateKeyException e) {
            log.info("Event {} was already processed, skipping", eventId);
            return false;
        }
        notificationSender.send(notification);
        return true;
    }

    public Page<Notification> getNotifications(String customerId, Pageable pageable) {
        return notificationRepository.findByCustomerId(customerId, pageable);
    }
}
