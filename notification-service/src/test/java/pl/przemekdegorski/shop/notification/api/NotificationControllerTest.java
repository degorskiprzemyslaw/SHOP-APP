package pl.przemekdegorski.shop.notification.api;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pl.przemekdegorski.shop.notification.api.mapper.NotificationMapperImpl;
import pl.przemekdegorski.shop.notification.domain.Notification;
import pl.przemekdegorski.shop.notification.service.NotificationService;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotificationController.class)
@Import(NotificationMapperImpl.class)
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NotificationService notificationService;

    @Test
    void shouldReturnPageOfNotificationsWhenCustomerIdIsGiven() throws Exception {
        // given
        UUID orderId = UUID.randomUUID();
        Notification notification =
                Notification.create(UUID.randomUUID(), orderId, "customer-1", "CONFIRMED", "Order confirmed");
        given(notificationService.getNotifications(eq("customer-1"), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(notification), PageRequest.of(0, 20), 1));

        // when / then
        mockMvc.perform(get("/api/notifications").param("customerId", "customer-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].orderId").value(orderId.toString()))
                .andExpect(jsonPath("$.content[0].type").value("CONFIRMED"))
                .andExpect(jsonPath("$.content[0].message").value("Order confirmed"))
                .andExpect(jsonPath("$.content[0].eventId").doesNotExist())
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    void shouldSortByCreatedAtDescendingByDefault() throws Exception {
        // given
        given(notificationService.getNotifications(eq("customer-1"), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of()));

        // when
        mockMvc.perform(get("/api/notifications").param("customerId", "customer-1"))
                .andExpect(status().isOk());

        // then
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        then(notificationService).should().getNotifications(eq("customer-1"), captor.capture());
        assertThat(captor.getValue().getSort()).isEqualTo(Sort.by(Sort.Direction.DESC, "createdAt"));
        assertThat(captor.getValue().getPageSize()).isEqualTo(20);
    }

    @Test
    void shouldReturnBadRequestWhenCustomerIdIsMissing() throws Exception {
        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isBadRequest());

        then(notificationService).should(never()).getNotifications(any(), any());
    }

    @Test
    void shouldReturnBadRequestWhenCustomerIdIsBlank() throws Exception {
        mockMvc.perform(get("/api/notifications").param("customerId", " "))
                .andExpect(status().isBadRequest());

        then(notificationService).should(never()).getNotifications(any(), any());
    }
}
