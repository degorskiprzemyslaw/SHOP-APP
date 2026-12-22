package pl.przemekdegorski.shop.order.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import pl.przemekdegorski.shop.order.api.mapper.OrderMapperImpl;
import pl.przemekdegorski.shop.order.domain.*;
import pl.przemekdegorski.shop.order.service.OrderService;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrderController.class)
@Import(OrderMapperImpl.class)
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService orderService;

    private Order sampleOrder() {
        return Order.place("customer-1", "PLN",
                List.of(new OrderLine(UUID.randomUUID(), 2, new BigDecimal("10.50"))));
    }

    @Test
    void shouldReturnAcceptedWithLocationWhenCreatingOrder() throws Exception {
        // given
        Order order = sampleOrder();
        given(orderService.placeOrder(anyString(), anyString(), anyList())).willReturn(order);
        String body = """
                {
                  "customerId": "customer-1",
                  "currency": "PLN",
                  "items": [
                    { "productId": "%s", "quantity": 2, "unitPrice": 10.50 }
                  ]
                }
                """.formatted(UUID.randomUUID());

        // when
        ResultActions result = mockMvc.perform(post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));

        // then
        result.andExpect(status().isAccepted())
                .andExpect(header().string("Location", endsWith("/api/orders/" + order.getId())))
                .andExpect(jsonPath("$.id").value(order.getId().toString()))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.currency").value("PLN"))
                .andExpect(jsonPath("$.items.length()").value(1));
    }

    @Test
    void shouldReturnBadRequestWithFieldErrorsWhenBodyIsInvalid() throws Exception {
        // given
        String body = """
                { "customerId": "", "currency": "PL", "items": [] }
                """;

        // when
        ResultActions result = mockMvc.perform(post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.errors.customerId").exists())
                .andExpect(jsonPath("$.errors.currency").exists())
                .andExpect(jsonPath("$.errors.items").exists());
    }

    @Test
    void shouldReturnBadRequestWhenItemsContainNull() throws Exception {
        // given
        String body = """
                { "customerId": "customer-1", "currency": "PLN", "items": [null] }
                """;

        // when
        ResultActions result = mockMvc.perform(post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.errors").isNotEmpty());
        then(orderService).shouldHaveNoInteractions();
    }

    @Test
    void shouldReturnBadRequestWhenItemFieldIsInvalid() throws Exception {
        // given
        String body = """
                {
                  "customerId": "customer-1",
                  "currency": "PLN",
                  "items": [
                    { "productId": "%s", "quantity": 0, "unitPrice": 10.50 }
                  ]
                }
                """.formatted(UUID.randomUUID());

        // when
        ResultActions result = mockMvc.perform(post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors['items[0].quantity']").exists());
        then(orderService).shouldHaveNoInteractions();
    }

    @Test
    void shouldReturnOrderWithItemsWhenOrderExists() throws Exception {
        // given
        Order order = sampleOrder();
        given(orderService.getOrder(order.getId())).willReturn(order);

        // when
        ResultActions result = mockMvc.perform(get("/api/orders/{id}", order.getId()));

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(order.getId().toString()))
                .andExpect(jsonPath("$.items.length()").value(1));
    }

    @Test
    void shouldReturnNotFoundWhenOrderDoesNotExist() throws Exception {
        // given
        UUID id = UUID.randomUUID();
        given(orderService.getOrder(id)).willThrow(new OrderNotFoundException(id));

        // when
        ResultActions result = mockMvc.perform(get("/api/orders/{id}", id));

        // then
        result.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Order not found"));
    }

    @Test
    void shouldReturnPageOfSummariesWhenListingOrders() throws Exception {
        // given
        Order order = sampleOrder();
        given(orderService.getOrders(isNull(), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(order), PageRequest.of(0, 20), 1));

        // when
        ResultActions result = mockMvc.perform(get("/api/orders"));

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(order.getId().toString()))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    void shouldPassCustomerIdToServiceWhenListingOrdersOfCustomer() throws Exception {
        // given
        Order order = sampleOrder();
        given(orderService.getOrders(eq("customer-1"), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(order), PageRequest.of(0, 20), 1));

        // when
        ResultActions result = mockMvc.perform(get("/api/orders").param("customerId", "customer-1"));

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(order.getId().toString()));
    }

    @Test
    void shouldReturnCancelledOrderWhenCancellingOrder() throws Exception {
        // given
        Order order = sampleOrder();
        order.cancel();
        given(orderService.cancelOrder(order.getId())).willReturn(order);

        // when
        ResultActions result = mockMvc.perform(post("/api/orders/{id}/cancel", order.getId()));

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void shouldReturnConflictWhenOrderCannotBeCancelled() throws Exception {
        // given
        UUID id = UUID.randomUUID();
        given(orderService.cancelOrder(id))
                .willThrow(new IllegalOrderStateException(id, OrderStatus.REJECTED, "cancel"));

        // when
        ResultActions result = mockMvc.perform(post("/api/orders/{id}/cancel", id));

        // then
        result.andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Order state conflict"));
    }

    @Test
    void shouldReturnInternalServerErrorWithoutLeakingDetailsWhenUnexpectedExceptionOccurs() throws Exception {
        // given
        UUID id = UUID.randomUUID();
        given(orderService.getOrder(id)).willThrow(new IllegalArgumentException("secret internal detail"));

        // when
        ResultActions result = mockMvc.perform(get("/api/orders/{id}", id));

        // then
        result.andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.title").value("Internal server error"))
                .andExpect(jsonPath("$.detail").value("Unexpected error. Please try again later."))
                .andExpect(content().string(not(containsString("secret internal detail"))));
    }
}
