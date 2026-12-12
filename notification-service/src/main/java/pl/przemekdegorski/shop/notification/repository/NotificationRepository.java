package pl.przemekdegorski.shop.notification.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import pl.przemekdegorski.shop.notification.domain.Notification;

public interface NotificationRepository extends MongoRepository<Notification, String> {

    Page<Notification> findByCustomerId(String customerId, Pageable pageable);
}
