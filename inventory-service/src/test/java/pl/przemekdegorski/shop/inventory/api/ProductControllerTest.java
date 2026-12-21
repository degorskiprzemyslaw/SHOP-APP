package pl.przemekdegorski.shop.inventory.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import pl.przemekdegorski.shop.inventory.api.mapper.ProductMapperImpl;
import pl.przemekdegorski.shop.inventory.domain.Product;
import pl.przemekdegorski.shop.inventory.domain.ProductNotFoundException;
import pl.przemekdegorski.shop.inventory.service.ProductService;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
@Import(ProductMapperImpl.class)
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @Test
    void shouldReturnCreatedWithLocationWhenCreatingProduct() throws Exception {
        // given
        Product product = Product.create("Keyboard", new BigDecimal("99.99"), 10);
        given(productService.createProduct(anyString(), any(BigDecimal.class), anyInt())).willReturn(product);

        // when
        ResultActions result = mockMvc.perform(post("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "name": "Keyboard", "price": 99.99, "stock": 10 }
                    """));

        // then
        result.andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/products/" + product.getId())))
                .andExpect(jsonPath("$.id").value(product.getId().toString()))
                .andExpect(jsonPath("$.name").value("Keyboard"))
                .andExpect(jsonPath("$.price").value(99.99))
                .andExpect(jsonPath("$.stock").value(10));
    }

    @Test
    void shouldReturnBadRequestWithFieldErrorsWhenBodyIsInvalid() throws Exception {
        // when
        ResultActions result = mockMvc.perform(post("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "name": "", "price": -1, "stock": -1 }
                    """));

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.price").exists())
                .andExpect(jsonPath("$.errors.stock").exists());
        then(productService).shouldHaveNoInteractions();
    }

    @Test
    void shouldReturnBadRequestWhenStockIsMissing() throws Exception {
        // when
        ResultActions result = mockMvc.perform(post("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "name": "Keyboard", "price": 99.99 }
                        """));

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.stock").exists());
        then(productService).shouldHaveNoInteractions();
    }

    @Test
    void shouldReturnProductWhenProductExists() throws Exception {
        // given
        Product product = Product.create("Keyboard", new BigDecimal("99.99"), 10);
        given(productService.getProduct(product.getId())).willReturn(product);

        // when
        ResultActions result = mockMvc.perform(get("/api/products/{id}", product.getId()));

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Keyboard"))
                .andExpect(jsonPath("$.stock").value(10));
    }

    @Test
    void shouldReturnNotFoundProblemWhenProductDoesNotExist() throws Exception {
        // given
        UUID id = UUID.randomUUID();
        given(productService.getProduct(id)).willThrow(new ProductNotFoundException(id));

        // when
        ResultActions result = mockMvc.perform(get("/api/products/{id}", id));

        // then
        result.andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Product not found"));
    }

    @Test
    void shouldReturnPagedProductsWhenListing() throws Exception {
        // given
        Pageable pageable = PageRequest.of(0, 20);
        given(productService.getProducts(any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(Product.create("Keyboard", new BigDecimal("99.99"), 10)), pageable, 1));

        // when
        ResultActions result = mockMvc.perform(get("/api/products"));

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Keyboard"))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    void shouldReturnUpdatedProductWhenUpdatingStock() throws Exception {
        // given
        Product product = Product.create("Keyboard", new BigDecimal("99.99"), 10);
        product.changeStock(50);
        given(productService.updateStock(product.getId(), 50)).willReturn(product);

        // when
        ResultActions result = mockMvc.perform(put("/api/products/{id}/stock", product.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "stock": 50 }
                        """));

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.stock").value(50));
    }

    @Test
    void shouldReturnConflictWhenProductWasModifiedConcurrently() throws Exception {
        // given
        UUID id = UUID.randomUUID();
        given(productService.updateStock(id, 5))
                .willThrow(new ObjectOptimisticLockingFailureException(Product.class, id));

        // when
        ResultActions result = mockMvc.perform(put("/api/products/{id}/stock", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "stock": 5 }
                        """));

        // then
        result.andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Concurrent modification"));
    }

    @Test
    void shouldReturnInternalServerErrorWithoutDetailsWhenUnexpectedErrorHappens() throws Exception {
        // given
        UUID id = UUID.randomUUID();
        given(productService.getProduct(id)).willThrow(new IllegalStateException("secret internal detail"));

        // when
        ResultActions result = mockMvc.perform(get("/api/products/{id}", id));

        // then
        result.andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.title").value("Internal server error"))
                .andExpect(content().string(not(containsString("secret internal detail"))));
    }

    @Test
    void shouldReturnBadRequestWhenPriceIsMissing() throws Exception {
        // when
        ResultActions result = mockMvc.perform(post("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "name": "Keyboard", "stock": 10 }
                    """));

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.price").exists());
        then(productService).shouldHaveNoInteractions();
    }

    @Test
    void shouldReturnBadRequestWhenPriceHasMoreThanTwoDecimalPlaces() throws Exception {
        // when
        ResultActions result = mockMvc.perform(post("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "name": "Keyboard", "price": 9.999, "stock": 10 }
                    """));

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.price").exists());
        then(productService).shouldHaveNoInteractions();
    }
}
