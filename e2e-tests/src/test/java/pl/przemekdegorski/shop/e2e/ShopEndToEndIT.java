package pl.przemekdegorski.shop.e2e;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * End-to-end test of the whole platform, like a real client would use it.
 *
 * <p>PostgreSQL (two databases), MongoDB and Kafka run in containers. The three services are started
 * from their built jars as separate processes (see {@link ServiceProcess}), so nothing is shared
 * between them except Kafka, exactly as in production. The test only calls the REST APIs.
 *
 * <p>Needs Docker and the jars of the services, so it runs after "package" (Maven Failsafe,
 * {@code mvn verify}). Logs of the services: {@code e2e-tests/target/e2e-logs}.
 */
@Testcontainers(disabledWithoutDocker = true)
class ShopEndToEndIT {

    @Container
    static final PostgreSQLContainer<?> ORDERS_DB = new PostgreSQLContainer<>("postgres:16");

    @Container
    static final PostgreSQLContainer<?> INVENTORY_DB = new PostgreSQLContainer<>("postgres:16");

    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7");

    @Container
    static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:3.9.0")
            .withEnv("KAFKA_LISTENERS", "PLAINTEXT://:9092,BROKER://:9093,CONTROLLER://:9094");

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private static ServiceProcess orderService;
    private static ServiceProcess inventoryService;
    private static ServiceProcess notificationService;

    @BeforeAll
    static void startServices() throws Exception {
        orderService = ServiceProcess.start("order-service", freePort(), Map.of(
                "spring.datasource.url", ORDERS_DB.getJdbcUrl(),
                "spring.datasource.username", ORDERS_DB.getUsername(),
                "spring.datasource.password", ORDERS_DB.getPassword(),
                "spring.kafka.bootstrap-servers", KAFKA.getBootstrapServers(),
                "outbox.publisher.interval-ms", "200"));
        inventoryService = ServiceProcess.start("inventory-service", freePort(), Map.of(
                "spring.datasource.url", INVENTORY_DB.getJdbcUrl(),
                "spring.datasource.username", INVENTORY_DB.getUsername(),
                "spring.datasource.password", INVENTORY_DB.getPassword(),
                "spring.kafka.bootstrap-servers", KAFKA.getBootstrapServers(),
                "outbox.publisher.interval-ms", "200"));
        notificationService = ServiceProcess.start("notification-service", freePort(), Map.of(
                "spring.data.mongodb.uri", MONGO.getReplicaSetUrl("notifications"),
                "spring.kafka.bootstrap-servers", KAFKA.getBootstrapServers()));

        // The services start in parallel, so the waiting costs only as much as the slowest one
        Duration timeout = Duration.ofSeconds(180);
        orderService.waitUntilHealthy(timeout);
        inventoryService.waitUntilHealthy(timeout);
        notificationService.waitUntilHealthy(timeout);
    }

    @AfterAll
    static void stopServices() {
        for (ServiceProcess service : new ServiceProcess[]{orderService, inventoryService, notificationService}) {
            if (service != null) {
                service.close();
            }
        }
    }

    // ---- scenarios ----

    @Test
    void shouldConfirmOrderReserveStockAndNotifyCustomerWhenStockIsEnough() throws Exception {
        // given
        UUID product = createProduct("Keyboard", 10);
        String customer = newCustomer();

        // when
        UUID order = placeOrder(customer, product, 3);

        // then: the order is accepted as PENDING and becomes CONFIRMED after the saga
        awaitOrderStatus(order, "CONFIRMED");
        assertThat(stockOf(product)).isEqualTo(7);
        awaitNotificationTypes(customer, "CONFIRMED");
    }

    @Test
    void shouldRejectOrderKeepStockAndNotifyCustomerWhenStockIsTooLow() throws Exception {
        // given
        UUID product = createProduct("Cable", 2);
        String customer = newCustomer();

        // when
        UUID order = placeOrder(customer, product, 5);

        // then
        awaitOrderStatus(order, "REJECTED");
        assertThat(stockOf(product)).isEqualTo(2);
        awaitNotificationTypes(customer, "REJECTED");
    }

    @Test
    void shouldRejectOrderWhenProductDoesNotExist() throws Exception {
        // given
        String customer = newCustomer();

        // when
        UUID order = placeOrder(customer, UUID.randomUUID(), 1);

        // then
        awaitOrderStatus(order, "REJECTED");
        awaitNotificationTypes(customer, "REJECTED");
    }

    @Test
    void shouldReturnStockAndNotifyCustomerWhenConfirmedOrderIsCancelled() throws Exception {
        // given
        UUID product = createProduct("Monitor", 10);
        String customer = newCustomer();
        UUID order = placeOrder(customer, product, 4);
        awaitOrderStatus(order, "CONFIRMED");
        assertThat(stockOf(product)).isEqualTo(6);

        // when
        Response cancelled = send("POST", orderService, "/api/orders/" + order + "/cancel", null);

        // then
        assertThat(cancelled.status()).isEqualTo(200);
        assertThat(cancelled.json().get("status").asText()).isEqualTo("CANCELLED");
        awaitStock(product, 10);
        awaitNotificationTypes(customer, "CONFIRMED", "CANCELLED");
    }

    @Test
    void shouldReturnStockOnlyOnceWhenOrderIsCancelledTwice() throws Exception {
        // given
        UUID product = createProduct("Mouse", 10);
        String customer = newCustomer();
        UUID order = placeOrder(customer, product, 4);
        awaitOrderStatus(order, "CONFIRMED");
        send("POST", orderService, "/api/orders/" + order + "/cancel", null);
        awaitStock(product, 10);

        // when
        Response second = send("POST", orderService, "/api/orders/" + order + "/cancel", null);

        // then: the second cancellation is refused and nothing else happens
        assertThat(second.status()).isEqualTo(409);
        Thread.sleep(3000); // give a wrongly published event time to show up
        assertThat(stockOf(product)).isEqualTo(10);
        assertThat(notificationTypes(customer)).containsExactlyInAnyOrder("CONFIRMED", "CANCELLED");
    }

    @Test
    void shouldShowCustomersOnlyTheirOwnNotifications() throws Exception {
        // given
        UUID product = createProduct("Headset", 10);
        String first = newCustomer();
        String second = newCustomer();

        // when
        UUID firstOrder = placeOrder(first, product, 1);
        UUID secondOrder = placeOrder(second, product, 20); // too many: rejected
        awaitOrderStatus(firstOrder, "CONFIRMED");
        awaitOrderStatus(secondOrder, "REJECTED");

        // then
        awaitNotificationTypes(first, "CONFIRMED");
        awaitNotificationTypes(second, "REJECTED");
    }

    @Test
    void shouldReturnBadRequestWhenRequestIsInvalid() throws Exception {
        // order without items and with an empty customer
        ObjectNode order = JSON.createObjectNode();
        order.put("customerId", "");
        order.put("currency", "PL");
        order.putArray("items");
        Response invalidOrder = send("POST", orderService, "/api/orders", order);
        assertThat(invalidOrder.status()).isEqualTo(400);
        assertThat(invalidOrder.json().has("errors")).isTrue();

        // notifications without the required customerId
        assertThat(send("GET", notificationService, "/api/notifications", null).status()).isEqualTo(400);

        // unknown order
        assertThat(send("GET", orderService, "/api/orders/" + UUID.randomUUID(), null).status()).isEqualTo(404);
    }

    // ---- helpers: calls to the services ----

    private record Response(int status, String body) {

        JsonNode json() throws IOException {
            return JSON.readTree(body);
        }
    }

    private static Response send(String method, ServiceProcess service, String path, Object body) throws Exception {
        HttpRequest.Builder request = HttpRequest
                .newBuilder(URI.create("http://localhost:" + service.port() + path))
                .timeout(Duration.ofSeconds(20));
        if (body == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)));
        }
        HttpResponse<String> response = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
        return new Response(response.statusCode(), response.body());
    }

    private static UUID createProduct(String name, int stock) throws Exception {
        ObjectNode body = JSON.createObjectNode()
                .put("name", name + " " + UUID.randomUUID())
                .put("price", new BigDecimal("10.50"))
                .put("stock", stock);
        Response response = send("POST", inventoryService, "/api/products", body);
        assertThat(response.status()).isEqualTo(201);
        return UUID.fromString(response.json().get("id").asText());
    }

    private static UUID placeOrder(String customerId, UUID productId, int quantity) throws Exception {
        ObjectNode order = JSON.createObjectNode().put("customerId", customerId).put("currency", "PLN");
        order.putArray("items").addObject()
                .put("productId", productId.toString())
                .put("quantity", quantity)
                .put("unitPrice", new BigDecimal("10.50"));
        Response response = send("POST", orderService, "/api/orders", order);
        assertThat(response.status()).isEqualTo(202);
        assertThat(response.json().get("status").asText()).isEqualTo("PENDING");
        return UUID.fromString(response.json().get("id").asText());
    }

    private static String orderStatus(UUID orderId) throws Exception {
        return send("GET", orderService, "/api/orders/" + orderId, null).json().get("status").asText();
    }

    private static int stockOf(UUID productId) throws Exception {
        return send("GET", inventoryService, "/api/products/" + productId, null).json().get("stock").asInt();
    }

    private static List<String> notificationTypes(String customerId) throws Exception {
        Response response = send("GET", notificationService, "/api/notifications?customerId=" + customerId, null);
        assertThat(response.status()).isEqualTo(200);
        List<String> types = new ArrayList<>();
        response.json().get("content").forEach(notification -> types.add(notification.get("type").asText()));
        return types;
    }

    private static String newCustomer() {
        return "customer-" + UUID.randomUUID();
    }

    // ---- helpers: waiting for the asynchronous result ----

    private static void awaitOrderStatus(UUID orderId, String expected) {
        await().atMost(30, TimeUnit.SECONDS).pollInterval(500, TimeUnit.MILLISECONDS)
                .untilAsserted(() -> assertThat(orderStatus(orderId)).isEqualTo(expected));
    }

    private static void awaitStock(UUID productId, int expected) {
        await().atMost(30, TimeUnit.SECONDS).pollInterval(500, TimeUnit.MILLISECONDS)
                .untilAsserted(() -> assertThat(stockOf(productId)).isEqualTo(expected));
    }

    private static void awaitNotificationTypes(String customerId, String... expected) {
        await().atMost(30, TimeUnit.SECONDS).pollInterval(500, TimeUnit.MILLISECONDS)
                .untilAsserted(() -> assertThat(notificationTypes(customerId)).containsExactlyInAnyOrder(expected));
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}
