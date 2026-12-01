package pl.przemekdegorski.shop.order.api;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import pl.przemekdegorski.shop.order.api.dto.CreateOrderRequest;
import pl.przemekdegorski.shop.order.api.dto.OrderResponse;
import pl.przemekdegorski.shop.order.api.dto.OrderSummaryResponse;
import pl.przemekdegorski.shop.order.api.mapper.OrderMapper;
import pl.przemekdegorski.shop.order.domain.Order;
import pl.przemekdegorski.shop.order.service.OrderService;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final OrderMapper orderMapper;

    public OrderController(OrderService orderService, OrderMapper orderMapper) {
        this.orderService = orderService;
        this.orderMapper = orderMapper;
    }

    /**
     * The order is accepted for processing and starts as PENDING, so the answer is 202.
     */
    @PostMapping
    public ResponseEntity<OrderResponse> create(@Valid @RequestBody CreateOrderRequest request) {
        Order order = orderService.placeOrder(
                request.customerId(),
                request.currency(),
                orderMapper.toLines(request.items()));

        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(order.getId())
                .toUri();

        return ResponseEntity.accepted()
                .location(location)
                .body(orderMapper.toResponse(order));
    }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable UUID id) {
        return orderMapper.toResponse(orderService.getOrder(id));
    }

    @GetMapping
    public PagedModel<OrderSummaryResponse> list(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Page<OrderSummaryResponse> page = orderService.getOrders(pageable).map(orderMapper::toSummary);
        return new PagedModel<>(page);
    }

    @PostMapping("/{id}/cancel")
    public OrderResponse cancel(@PathVariable UUID id) {
        return orderMapper.toResponse(orderService.cancelOrder(id));
    }
}
