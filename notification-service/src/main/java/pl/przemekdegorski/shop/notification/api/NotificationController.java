package pl.przemekdegorski.shop.notification.api;

import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.przemekdegorski.shop.notification.api.dto.NotificationResponse;
import pl.przemekdegorski.shop.notification.api.mapper.NotificationMapper;
import pl.przemekdegorski.shop.notification.service.NotificationService;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final NotificationMapper notificationMapper;

    /**
     * Notifications of one customer, newest first. The customer is required, so there is no way
     * to list everyone's notifications.
     */
    @GetMapping
    public PagedModel<NotificationResponse> list(
            @RequestParam @NotBlank String customerId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Page<NotificationResponse> page = notificationService.getNotifications(customerId, pageable)
                .map(notificationMapper::toResponse);
        return new PagedModel<>(page);
    }
}
