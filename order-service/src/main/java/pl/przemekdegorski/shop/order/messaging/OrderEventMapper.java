package pl.przemekdegorski.shop.order.messaging;

import org.mapstruct.Mapper;
import pl.przemekdegorski.shop.order.domain.Order;
import pl.przemekdegorski.shop.order.domain.OrderItem;

/**
 * Maps the domain model to the event contract. The contract is deliberately a separate set of
 * types, so a change in the entity does not silently change what other services receive.
 */
@Mapper
public interface OrderEventMapper {

    OrderCreatedPayload toCreatedPayload(Order order);

    OrderCreatedPayload.Item toItem(OrderItem item);

    OrderCancelledPayload toCancelledPayload(Order order);

    OrderStatusChangedPayload toStatusChangedPayload(Order order);
}
