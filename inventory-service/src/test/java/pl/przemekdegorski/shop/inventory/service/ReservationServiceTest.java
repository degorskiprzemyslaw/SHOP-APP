package pl.przemekdegorski.shop.inventory.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.przemekdegorski.shop.inventory.domain.ProcessedEvent;
import pl.przemekdegorski.shop.inventory.domain.Product;
import pl.przemekdegorski.shop.inventory.domain.Reservation;
import pl.przemekdegorski.shop.inventory.domain.ReservationLine;
import pl.przemekdegorski.shop.inventory.domain.ReservationStatus;
import pl.przemekdegorski.shop.inventory.outbox.InventoryOutbox;
import pl.przemekdegorski.shop.inventory.repository.ProcessedEventRepository;
import pl.przemekdegorski.shop.inventory.repository.ProductRepository;
import pl.przemekdegorski.shop.inventory.repository.ReservationRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private ProcessedEventRepository processedEvents;

    @Mock
    private InventoryOutbox outbox;

    @InjectMocks
    private ReservationService service;

    private final UUID eventId = UUID.randomUUID();
    private final UUID orderId = UUID.randomUUID();

    private void givenProducts(Product... products) {
        Set<UUID> ids = java.util.Arrays.stream(products).map(Product::getId).collect(java.util.stream.Collectors.toSet());
        given(productRepository.findAllById(ids)).willReturn(List.of(products));
    }

    private void givenSavedReservationsAreReturned() {
        given(reservationRepository.save(any(Reservation.class))).willAnswer(invocation -> invocation.getArgument(0));
    }

    // reserve

    @Test
    void shouldReserveStockAndRecordReservedEventWhenEnoughStock() {
        // given
        Product product = Product.create("Keyboard", new BigDecimal("99.99"), 10);
        givenProducts(product);
        givenSavedReservationsAreReturned();

        // when
        service.reserve(eventId, orderId, List.of(new ReservationLine(product.getId(), 3)));

        // then
        assertThat(product.getStock()).isEqualTo(7);
        ArgumentCaptor<Reservation> captor = ArgumentCaptor.forClass(Reservation.class);
        then(reservationRepository).should().save(captor.capture());
        assertThat(captor.getValue().getOrderId()).isEqualTo(orderId);
        assertThat(captor.getValue().getStatus()).isEqualTo(ReservationStatus.RESERVED);
        then(outbox).should().reserved(orderId, captor.getValue().getId());
        then(processedEvents).should().save(any(ProcessedEvent.class));
    }

    @Test
    void shouldRejectWholeOrderAndChangeNothingWhenAnyProductHasTooLittleStock() {
        // given
        Product enough = Product.create("Keyboard", new BigDecimal("99.99"), 10);
        Product tooLittle = Product.create("Cable", new BigDecimal("99.99"), 1);
        givenProducts(enough, tooLittle);

        // when
        service.reserve(eventId, orderId, List.of(
                new ReservationLine(enough.getId(), 2),
                new ReservationLine(tooLittle.getId(), 5)));

        // then
        assertThat(enough.getStock()).isEqualTo(10);
        assertThat(tooLittle.getStock()).isEqualTo(1);
        then(reservationRepository).should(never()).save(any());
        then(outbox).should().rejected(eq(orderId), anyString());
        then(outbox).should(never()).reserved(any(), any());
        then(processedEvents).should().save(any(ProcessedEvent.class));
    }

    @Test
    void shouldMentionProductAndNumbersInReasonWhenStockIsTooLow() {
        // given
        Product product = Product.create("Cable", new BigDecimal("99.99"), 3);
        givenProducts(product);

        // when
        service.reserve(eventId, orderId, List.of(new ReservationLine(product.getId(), 5)));

        // then
        ArgumentCaptor<String> reason = ArgumentCaptor.forClass(String.class);
        then(outbox).should().rejected(eq(orderId), reason.capture());
        assertThat(reason.getValue())
                .contains(product.getId().toString())
                .contains("requested 5")
                .contains("available 3");
    }

    @Test
    void shouldRejectOrderWhenProductDoesNotExist() {
        // given
        UUID unknown = UUID.randomUUID();
        given(productRepository.findAllById(Set.of(unknown))).willReturn(List.of());

        // when
        service.reserve(eventId, orderId, List.of(new ReservationLine(unknown, 1)));

        // then
        ArgumentCaptor<String> reason = ArgumentCaptor.forClass(String.class);
        then(outbox).should().rejected(eq(orderId), reason.capture());
        assertThat(reason.getValue()).contains("Unknown product");
        then(reservationRepository).should(never()).save(any());
    }

    @Test
    void shouldSumQuantitiesWhenSameProductAppearsInSeveralLines() {
        // given: 2 + 3 = 5 units are needed, only 4 are available
        Product product = Product.create("Keyboard", new BigDecimal("99.99"), 4);
        givenProducts(product);

        // when
        service.reserve(eventId, orderId, List.of(
                new ReservationLine(product.getId(), 2),
                new ReservationLine(product.getId(), 3)));

        // then
        assertThat(product.getStock()).isEqualTo(4);
        then(outbox).should().rejected(eq(orderId), anyString());
    }

    @Test
    void shouldReserveSumOfQuantitiesWhenSameProductAppearsInSeveralLinesAndStockIsEnough() {
        // given
        Product product = Product.create("Keyboard", new BigDecimal("99.99"), 10);
        givenProducts(product);
        givenSavedReservationsAreReturned();

        // when
        service.reserve(eventId, orderId, List.of(
                new ReservationLine(product.getId(), 2),
                new ReservationLine(product.getId(), 3)));

        // then
        assertThat(product.getStock()).isEqualTo(5);
        then(outbox).should().reserved(eq(orderId), any(UUID.class));
    }

    @Test
    void shouldDoNothingWhenReserveEventWasAlreadyProcessed() {
        // given
        given(processedEvents.existsById(eventId)).willReturn(true);

        // when
        service.reserve(eventId, orderId, List.of(new ReservationLine(UUID.randomUUID(), 1)));

        // then
        then(productRepository).shouldHaveNoInteractions();
        then(reservationRepository).shouldHaveNoInteractions();
        then(outbox).shouldHaveNoInteractions();
        then(processedEvents).should(never()).save(any());
    }

    @Test
    void shouldSkipAndMarkProcessedWhenOrderAlreadyHasReservation() {
        // given
        given(reservationRepository.existsByOrderId(orderId)).willReturn(true);

        // when
        service.reserve(eventId, orderId, List.of(new ReservationLine(UUID.randomUUID(), 1)));

        // then
        then(productRepository).shouldHaveNoInteractions();
        then(outbox).shouldHaveNoInteractions();
        then(processedEvents).should().save(any(ProcessedEvent.class));
    }

    // release

    @Test
    void shouldReturnStockWhenReservationIsReleased() {
        // given
        Product product = Product.create("Keyboard", new BigDecimal("99.99"), 5);
        Reservation reservation = Reservation.create(orderId, List.of(new ReservationLine(product.getId(), 2)));
        given(reservationRepository.findWithItemsByOrderId(orderId)).willReturn(Optional.of(reservation));
        givenProducts(product);

        // when
        service.release(eventId, orderId);

        // then
        assertThat(product.getStock()).isEqualTo(7);
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.RELEASED);
        then(processedEvents).should().save(any(ProcessedEvent.class));
    }

    @Test
    void shouldNotReturnStockAgainWhenReservationWasAlreadyReleased() {
        // given
        Product product = Product.create("Keyboard", new BigDecimal("99.99"), 5);
        Reservation reservation = Reservation.create(orderId, List.of(new ReservationLine(product.getId(), 2)));
        reservation.release();
        given(reservationRepository.findWithItemsByOrderId(orderId)).willReturn(Optional.of(reservation));

        // when
        service.release(eventId, orderId);

        // then
        assertThat(product.getStock()).isEqualTo(5);
        then(productRepository).shouldHaveNoInteractions();
        then(processedEvents).should().save(any(ProcessedEvent.class));
    }

    @Test
    void shouldIgnoreCancellationAndMarkProcessedWhenOrderHasNoReservation() {
        // given
        given(reservationRepository.findWithItemsByOrderId(orderId)).willReturn(Optional.empty());

        // when
        service.release(eventId, orderId);

        // then
        then(productRepository).shouldHaveNoInteractions();
        then(processedEvents).should().save(any(ProcessedEvent.class));
    }

    @Test
    void shouldDoNothingWhenReleaseEventWasAlreadyProcessed() {
        // given
        given(processedEvents.existsById(eventId)).willReturn(true);

        // when
        service.release(eventId, orderId);

        // then
        then(reservationRepository).shouldHaveNoInteractions();
        then(productRepository).shouldHaveNoInteractions();
        then(processedEvents).should(never()).save(any());
    }
}
