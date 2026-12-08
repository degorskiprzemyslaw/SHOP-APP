package pl.przemekdegorski.shop.inventory.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.przemekdegorski.shop.inventory.domain.ProcessedEvent;
import pl.przemekdegorski.shop.inventory.domain.Product;
import pl.przemekdegorski.shop.inventory.domain.Reservation;
import pl.przemekdegorski.shop.inventory.domain.ReservationItem;
import pl.przemekdegorski.shop.inventory.domain.ReservationLine;
import pl.przemekdegorski.shop.inventory.outbox.InventoryOutbox;
import pl.przemekdegorski.shop.inventory.repository.ProcessedEventRepository;
import pl.przemekdegorski.shop.inventory.repository.ProductRepository;
import pl.przemekdegorski.shop.inventory.repository.ReservationRepository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The stock side of the saga: reserves stock for a new order and releases it when the order is cancelled.
 *
 * <p>Every method runs in one transaction that contains: the duplicate check, the change of stock and
 * reservations, the outbox event and the "processed" mark. Either all of it is saved, or none.
 * When two transactions change the same product at the same time, optimistic locking makes the
 * later commit fail; the message is then retried by the Kafka error handler and sees the new stock.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReservationService {

    private static final String ORDER_CREATED = "OrderCreated";
    private static final String ORDER_CANCELLED = "OrderCancelled";

    private final ProductRepository productRepository;
    private final ReservationRepository reservationRepository;
    private final ProcessedEventRepository processedEvents;
    private final InventoryOutbox outbox;

    /**
     * Reserves all lines of the order, or none of them. A shortage of any product rejects the whole order.
     */
    @Transactional
    public void reserve(UUID eventId, UUID orderId, List<ReservationLine> lines) {
        if (processedEvents.existsById(eventId)) {
            log.info("Event {} was already processed, skipping", eventId);
            return;
        }
        if (reservationRepository.existsByOrderId(orderId)) {
            // A different event for an order that already has a reservation: never reserve twice
            log.info("Order {} already has a reservation, skipping", orderId);
            markProcessed(eventId, ORDER_CREATED);
            return;
        }

        Map<UUID, Integer> requested = totalPerProduct(lines);
        Map<UUID, Product> products = productRepository.findAllById(requested.keySet()).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        // Check everything first and change nothing yet: a partly applied reservation must not exist
        Optional<String> problem = findProblem(requested, products);
        if (problem.isPresent()) {
            log.info("Order {} rejected: {}", orderId, problem.get());
            outbox.rejected(orderId, problem.get());
        } else {
            requested.forEach((productId, quantity) -> products.get(productId).reserve(quantity));
            Reservation reservation = reservationRepository.save(Reservation.create(orderId, lines));
            outbox.reserved(orderId, reservation.getId());
        }
        markProcessed(eventId, ORDER_CREATED);
    }

    /**
     * Releases the reservation of the order and returns the units to the stock. Idempotent: a missing
     * or already released reservation changes nothing.
     */
    @Transactional
    public void release(UUID eventId, UUID orderId) {
        if (processedEvents.existsById(eventId)) {
            log.info("Event {} was already processed, skipping", eventId);
            return;
        }

        Optional<Reservation> found = reservationRepository.findWithItemsByOrderId(orderId);
        if (found.isEmpty()) {
            // The cancellation overtook the order (different topics have no common order), or the order
            // was rejected. order-service asks again when a reservation appears for a cancelled order.
            log.info("Order {} has no reservation, nothing to release", orderId);
        } else if (found.get().release()) {
            returnToStock(found.get());
        } else {
            log.info("Reservation of order {} was already released", orderId);
        }
        markProcessed(eventId, ORDER_CANCELLED);
    }

    private void returnToStock(Reservation reservation) {
        Map<UUID, Integer> quantities = reservation.getItems().stream()
                .collect(Collectors.toMap(ReservationItem::getProductId, ReservationItem::getQuantity, Integer::sum));
        productRepository.findAllById(quantities.keySet())
                .forEach(product -> product.release(quantities.get(product.getId())));
    }

    // The same product may appear in several lines of one order
    private Map<UUID, Integer> totalPerProduct(List<ReservationLine> lines) {
        return lines.stream().collect(Collectors.toMap(
                ReservationLine::productId, ReservationLine::quantity, Integer::sum, LinkedHashMap::new));
    }

    private Optional<String> findProblem(Map<UUID, Integer> requested, Map<UUID, Product> products) {
        for (Map.Entry<UUID, Integer> entry : requested.entrySet()) {
            Product product = products.get(entry.getKey());
            if (product == null) {
                return Optional.of("Unknown product " + entry.getKey());
            }
            if (!product.canReserve(entry.getValue())) {
                return Optional.of("Not enough stock for product %s: requested %d, available %d"
                        .formatted(entry.getKey(), entry.getValue(), product.getStock()));
            }
        }
        return Optional.empty();
    }

    private void markProcessed(UUID eventId, String eventType) {
        processedEvents.save(ProcessedEvent.of(eventId, eventType));
    }
}
