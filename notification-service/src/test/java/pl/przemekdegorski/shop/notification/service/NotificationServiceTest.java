package pl.przemekdegorski.shop.notification.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import pl.przemekdegorski.shop.notification.domain.Notification;
import pl.przemekdegorski.shop.notification.repository.NotificationRepository;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository repository;

    @InjectMocks
    private NotificationService service;

    @Test
    void shouldReturnPageFromRepositoryWhenGettingNotificationsOfCustomer() {
        // given
        Pageable pageable = PageRequest.of(0, 20);
        Notification notification =
                Notification.create(UUID.randomUUID(), UUID.randomUUID(), "customer-1", "CONFIRMED", "text");
        Page<Notification> page = new PageImpl<>(List.of(notification), pageable, 1);
        given(repository.findByCustomerId("customer-1", pageable)).willReturn(page);

        // when
        Page<Notification> result = service.getNotifications("customer-1", pageable);

        // then
        assertThat(result.getContent()).containsExactly(notification);
    }

    @Test
    void shouldReturnEmptyPageWhenCustomerHasNoNotifications() {
        // given
        Pageable pageable = PageRequest.of(0, 20);
        given(repository.findByCustomerId("nobody", pageable)).willReturn(Page.empty(pageable));

        // when
        Page<Notification> result = service.getNotifications("nobody", pageable);

        // then
        assertThat(result.getContent()).isEmpty();
    }
}
