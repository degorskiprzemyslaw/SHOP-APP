package pl.przemekdegorski.shop.notification.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import pl.przemekdegorski.shop.notification.domain.Notification;
import pl.przemekdegorski.shop.notification.repository.NotificationRepository;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository repository;

    @Mock
    private NotificationSender sender;

    @InjectMocks
    private NotificationService service;

    private final UUID eventId = UUID.randomUUID();
    private final UUID orderId = UUID.randomUUID();

    // record

    @Test
    void shouldStoreAndSendNotificationWhenEventIsNew() {
        // when
        boolean created = service.record(eventId, orderId, "customer-1", "CONFIRMED");

        // then
        assertThat(created).isTrue();
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        then(repository).should().insert(captor.capture());
        Notification stored = captor.getValue();
        assertThat(stored.getEventId()).isEqualTo(eventId.toString());
        assertThat(stored.getOrderId()).isEqualTo(orderId.toString());
        assertThat(stored.getCustomerId()).isEqualTo("customer-1");
        assertThat(stored.getType()).isEqualTo("CONFIRMED");
        assertThat(stored.getMessage()).isEqualTo(NotificationMessages.forStatus("CONFIRMED"));
        then(sender).should().send(stored);
    }

    @Test
    void shouldSkipAndNotSendWhenEventWasAlreadyProcessed() {
        // given: the unique index on eventId rejects the second insert
        given(repository.insert(any(Notification.class))).willThrow(new DuplicateKeyException("duplicate eventId"));

        // when
        boolean created = service.record(eventId, orderId, "customer-1", "CONFIRMED");

        // then
        assertThat(created).isFalse();
        then(sender).should(never()).send(any());
    }

    @Test
    void shouldUseGenericTextWhenStatusIsUnknown() {
        // when
        service.record(eventId, orderId, "customer-1", "SHIPPED");

        // then
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        then(repository).should().insert(captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo("SHIPPED");
        assertThat(captor.getValue().getMessage()).contains("SHIPPED");
    }

    // getNotifications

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
