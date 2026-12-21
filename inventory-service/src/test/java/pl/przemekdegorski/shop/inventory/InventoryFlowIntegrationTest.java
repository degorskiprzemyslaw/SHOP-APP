package pl.przemekdegorski.shop.inventory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import pl.przemekdegorski.shop.inventory.domain.Product;
import pl.przemekdegorski.shop.inventory.domain.ReservationStatus;
import pl.przemekdegorski.shop.inventory.messaging.Topics;
import pl.przemekdegorski.shop.inventory.repository.ProductRepository;
import pl.przemekdegorski.shop.inventory.repository.ReservationRepository;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * The whole flow on real PostgreSQL and Kafka (in Docker containers):
 * orders.created -> consumer -> reservation + outbox -> inventory.reserved / inventory.rejected,
 * and orders.cancelled -> consumer -> stock returned.
 * The test plays the role of order-service by publishing its messages by hand.
 * It is skipped when Docker is not available.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
class InventoryFlowIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16");

    @Container
    static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:3.9.0")
            .withEnv("KAFKA_LISTENERS", "PLAINTEXT://:9092,BROKER://:9093,CONTROLLER://:9094")
            .withLogConsumer(frame -> System.out.print("[kafka] " + frame.getUtf8String()));

    @DynamicPropertySource
    static void containerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("outbox.publisher.interval-ms", () -> "200");
    }

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    private Product newProduct(int stock) {
        return productRepository.save(Product.create("Test product " + UUID.randomUUID(), new BigDecimal("99.99"), stock));
    }

    private int stockOf(UUID productId) {
        return productRepository.findById(productId).orElseThrow().getStock();
    }

    private void send(String topic, UUID eventId, UUID orderId, String payloadJson) throws Exception {
        String message = """
                {"eventId":"%s","eventType":"Order","version":1,"occurredAt":"%s","orderId":"%s","payload":%s}
                """.formatted(eventId, Instant.now(), orderId, payloadJson);
        kafkaTemplate.send(topic, orderId.toString(), message).get(10, TimeUnit.SECONDS);
    }

    private void sendOrderCreated(UUID eventId, UUID orderId, UUID productId, int quantity) throws Exception {
        send(Topics.ORDERS_CREATED, eventId, orderId,
                "{\"items\":[{\"productId\":\"%s\",\"quantity\":%d,\"unitPrice\":10.00}]}".formatted(productId, quantity));
    }

    /**
     * Reads a topic from the beginning and returns the messages with the given key. Returns early when
     * {@code expected} messages are found, otherwise waits the whole timeout, which is also how the tests
     * check that something was NOT sent.
     */
    private List<ConsumerRecord<String, String>> readTopic(String topic, String key, int expected, Duration timeout) {
        Map<String, Object> config = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "test-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

        List<ConsumerRecord<String, String>> found = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(config)) {
            consumer.subscribe(List.of(topic));
            long deadline = System.nanoTime() + timeout.toNanos();
            while (System.nanoTime() < deadline && found.size() < expected) {
                consumer.poll(Duration.ofMillis(500)).forEach(record -> {
                    if (key.equals(record.key())) {
                        found.add(record);
                    }
                });
            }
        }
        return found;
    }

    @Test
    void shouldReserveStockAndPublishInventoryReservedWhenOrderCreated() throws Exception {
        // given
        Product product = newProduct(10);
        UUID orderId = UUID.randomUUID();

        // when
        sendOrderCreated(UUID.randomUUID(), orderId, product.getId(), 3);

        // then
        List<ConsumerRecord<String, String>> records =
                readTopic(Topics.INVENTORY_RESERVED, orderId.toString(), 1, Duration.ofSeconds(20));
        assertThat(records).hasSize(1);
        JsonNode json = objectMapper.readTree(records.get(0).value());
        assertThat(json.get("eventType").asText()).isEqualTo("InventoryReserved");
        assertThat(json.get("orderId").asText()).isEqualTo(orderId.toString());
        assertThat(stockOf(product.getId())).isEqualTo(7);
        assertThat(reservationRepository.existsByOrderId(orderId)).isTrue();
    }

    @Test
    void shouldPublishInventoryRejectedAndKeepStockWhenNotEnoughStock() throws Exception {
        // given
        Product product = newProduct(2);
        UUID orderId = UUID.randomUUID();

        // when
        sendOrderCreated(UUID.randomUUID(), orderId, product.getId(), 5);

        // then
        List<ConsumerRecord<String, String>> records =
                readTopic(Topics.INVENTORY_REJECTED, orderId.toString(), 1, Duration.ofSeconds(20));
        assertThat(records).hasSize(1);
        JsonNode json = objectMapper.readTree(records.get(0).value());
        assertThat(json.at("/payload/reason").asText()).contains("Not enough stock");
        assertThat(stockOf(product.getId())).isEqualTo(2);
        assertThat(reservationRepository.existsByOrderId(orderId)).isFalse();
    }

    @Test
    void shouldReserveOnlyOnceWhenSameEventIsDeliveredTwice() throws Exception {
        // given
        Product product = newProduct(10);
        UUID orderId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();

        // when: the same event (same eventId) arrives twice, as in at-least-once delivery
        sendOrderCreated(eventId, orderId, product.getId(), 3);
        sendOrderCreated(eventId, orderId, product.getId(), 3);

        // then: only one InventoryReserved is published and the stock is reduced once
        List<ConsumerRecord<String, String>> records =
                readTopic(Topics.INVENTORY_RESERVED, orderId.toString(), 2, Duration.ofSeconds(10));
        assertThat(records).hasSize(1);
        assertThat(stockOf(product.getId())).isEqualTo(7);
    }

    @Test
    void shouldReturnStockWhenOrderCancelled() throws Exception {
        // given
        Product product = newProduct(10);
        UUID orderId = UUID.randomUUID();
        sendOrderCreated(UUID.randomUUID(), orderId, product.getId(), 4);
        await().atMost(20, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(stockOf(product.getId())).isEqualTo(6));

        // when
        send(Topics.ORDERS_CANCELLED, UUID.randomUUID(), orderId, "{}");

        // then
        await().atMost(20, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(stockOf(product.getId())).isEqualTo(10));
        assertThat(reservationRepository.findWithItemsByOrderId(orderId).orElseThrow().getStatus())
                .isEqualTo(ReservationStatus.RELEASED);
    }

    @Test
    void shouldReturnStockOnlyOnceWhenOrderCancelledTwice() throws Exception {
        // given
        Product product = newProduct(10);
        UUID orderId = UUID.randomUUID();
        sendOrderCreated(UUID.randomUUID(), orderId, product.getId(), 4);
        await().atMost(20, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(stockOf(product.getId())).isEqualTo(6));

        // when: two different cancel events for the same order (e.g. order-service republished one)
        send(Topics.ORDERS_CANCELLED, UUID.randomUUID(), orderId, "{}");
        send(Topics.ORDERS_CANCELLED, UUID.randomUUID(), orderId, "{}");

        // then: the second one must not return the stock again
        await().atMost(20, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(stockOf(product.getId())).isEqualTo(10));
        Thread.sleep(2000);
        assertThat(stockOf(product.getId())).isEqualTo(10);
    }

    @Test
    void shouldIgnoreCancellationWhenOrderHasNoReservation() throws Exception {
        // given
        UUID orderId = UUID.randomUUID();

        // when / then: nothing breaks and no reservation appears
        send(Topics.ORDERS_CANCELLED, UUID.randomUUID(), orderId, "{}");
        Thread.sleep(2000);
        assertThat(reservationRepository.existsByOrderId(orderId)).isFalse();
    }

    @Test
    void shouldMoveMessageToDeadLetterTopicWhenMessageIsNotValid() throws Exception {
        // given
        String key = UUID.randomUUID().toString();

        // when
        kafkaTemplate.send(Topics.ORDERS_CREATED, key, "this is not json").get(10, TimeUnit.SECONDS);

        // then: no retries for an invalid message, it goes straight to orders.created.DLT
        List<ConsumerRecord<String, String>> records =
                readTopic(Topics.ORDERS_CREATED_DLT, key, 1, Duration.ofSeconds(20));
        assertThat(records).hasSize(1);
        assertThat(records.get(0).value()).isEqualTo("this is not json");
    }
}
