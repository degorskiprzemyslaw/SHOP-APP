package pl.przemekdegorski.shop.inventory.domain;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReservationTest {

    private static final UUID PRODUCT_A = UUID.randomUUID();
    private static final UUID PRODUCT_B = UUID.randomUUID();

    private Reservation newReservation() {
        return Reservation.create(UUID.randomUUID(),
                List.of(new ReservationLine(PRODUCT_A, 2), new ReservationLine(PRODUCT_B, 1)));
    }

    @Test
    void shouldCreateReservedReservationWithItemsWhenCreated() {
        // given
        UUID orderId = UUID.randomUUID();

        // when
        Reservation reservation = Reservation.create(orderId,
                List.of(new ReservationLine(PRODUCT_A, 2), new ReservationLine(PRODUCT_B, 1)));

        // then
        assertThat(reservation.getOrderId()).isEqualTo(orderId);
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(reservation.getItems()).hasSize(2)
                .extracting(ReservationItem::getProductId, ReservationItem::getQuantity)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(PRODUCT_A, 2),
                        org.assertj.core.groups.Tuple.tuple(PRODUCT_B, 1));
    }

    @Test
    void shouldRejectEmptyItemsWhenCreated() {
        assertThatThrownBy(() -> Reservation.create(UUID.randomUUID(), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectNonPositiveQuantityInLine() {
        assertThatThrownBy(() -> new ReservationLine(PRODUCT_A, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldReturnTrueAndChangeStatusWhenReleasedFirstTime() {
        // given
        Reservation reservation = newReservation();

        // when
        boolean changed = reservation.release();

        // then
        assertThat(changed).isTrue();
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.RELEASED);
    }

    @Test
    void shouldReturnFalseAndKeepStatusWhenReleasedAgain() {
        // given
        Reservation reservation = newReservation();
        reservation.release();

        // when
        boolean changed = reservation.release();

        // then
        assertThat(changed).isFalse();
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.RELEASED);
    }

    @Test
    void shouldExposeItemsAsReadOnlyList() {
        // given
        Reservation reservation = newReservation();

        // when / then
        assertThatThrownBy(() -> reservation.getItems().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
