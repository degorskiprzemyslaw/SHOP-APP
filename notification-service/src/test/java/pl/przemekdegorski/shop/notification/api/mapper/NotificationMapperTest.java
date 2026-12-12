package pl.przemekdegorski.shop.notification.api.mapper;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import pl.przemekdegorski.shop.notification.api.dto.NotificationResponse;
import pl.przemekdegorski.shop.notification.domain.Notification;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationMapperTest {

    private final NotificationMapper mapper = Mappers.getMapper(NotificationMapper.class);

    @Test
    void shouldMapAllFieldsWhenMappingNotificationToResponse() {
        // given
        UUID orderId = UUID.randomUUID();
        Notification notification =
                Notification.create(UUID.randomUUID(), orderId, "customer-1", "REJECTED", "Order rejected");

        // when
        NotificationResponse response = mapper.toResponse(notification);

        // then
        assertThat(response.orderId()).isEqualTo(orderId.toString());
        assertThat(response.customerId()).isEqualTo("customer-1");
        assertThat(response.type()).isEqualTo("REJECTED");
        assertThat(response.message()).isEqualTo("Order rejected");
        assertThat(response.createdAt()).isEqualTo(notification.getCreatedAt());
    }
}
