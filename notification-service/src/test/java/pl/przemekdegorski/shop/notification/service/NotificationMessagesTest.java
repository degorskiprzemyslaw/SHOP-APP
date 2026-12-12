package pl.przemekdegorski.shop.notification.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationMessagesTest {

    @Test
    void shouldReturnConfirmationTextWhenStatusIsConfirmed() {
        assertThat(NotificationMessages.forStatus("CONFIRMED")).contains("confirmed");
    }

    @Test
    void shouldReturnRejectionTextWhenStatusIsRejected() {
        assertThat(NotificationMessages.forStatus("REJECTED")).contains("rejected");
    }

    @Test
    void shouldReturnCancellationTextWhenStatusIsCancelled() {
        assertThat(NotificationMessages.forStatus("CANCELLED")).contains("cancelled");
    }

    @Test
    void shouldReturnGenericTextWithStatusWhenStatusIsUnknown() {
        assertThat(NotificationMessages.forStatus("SHIPPED"))
                .isEqualTo("The status of your order has changed to SHIPPED.");
    }
}
