package pl.przemekdegorski.shop.notification.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import pl.przemekdegorski.shop.notification.domain.Notification;
import pl.przemekdegorski.shop.notification.repository.NotificationRepository;

/**
 * Application service for notifications. It works on domain types only.
 * (Creating notifications from Kafka events is added in the next step.)
 */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public Page<Notification> getNotifications(String customerId, Pageable pageable) {
        return notificationRepository.findByCustomerId(customerId, pageable);
    }
}
