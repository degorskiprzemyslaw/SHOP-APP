package pl.przemekdegorski.shop.order;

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
import pl.przemekdegorski.shop.order.domain.Order;
import pl.przemekdegorski.shop.order.domain.OrderLine;
import pl.przemekdegorski.shop.order.domain.OrderStatus;
import pl.przemekdegorski.shop.order.messaging.Topics;
import pl.przemekdegorski.shop.order.repository.OrderRepository;
import pl.przemekdegorski.shop.order.service.OrderService;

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
 * order -> outbox -> orders.created, and inventory.* -> consumer -> status change -> orders.status-changed.
 * The test plays the role of inventory-service by publishing its messages by hand.
 * It is skipped when Docker is not available.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
class OrderFlowIntegrationTest {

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
        registry.add("outbox.publisher.interval-ms", () -> "200"); // do not wait a whole second in tests
    }

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    private Order placeOrder() {
        return orderService.placeOrder("customer-1", "PLN",
                List.of(new OrderLine(UUID.randomUUID(), 2, new BigDecimal("10.00"))));
    }

    private OrderStatus statusOf(UUID orderId) {
        return orderRepository.findById(orderId).orElseThrow().getStatus();
    }

    private void sendInventoryMessage(String topic, UUID eventId, UUID orderId, String payloadJson) throws Exception {
        String message = """
                {"eventId":"%s","eventType":"Inventory","version":1,"occurredAt":"%s","orderId":"%s","payload":%s}
                """.formatted(eventId, Instant.now(), orderId, payloadJson);
        kafkaTemplate.send(topic, orderId.toString(), message).get(10, TimeUnit.SECONDS);
    }

    /**
     * Reads a topic from the beginning and returns the messages with the given key.
     * Returns early when {@code expected} messages are found, otherwise waits the whole timeout,
     * which is also how the tests check that something was NOT sent again.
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
    void shouldPublishOrderCreatedToKafkaWhenOrderIsPlaced() throws Exception {
        // given / when
        Order order = placeOrder();

        // then
        List<ConsumerRecord<String, String>> records =
                readTopic(Topics.ORDERS_CREATED, order.getId().toString(), 1, Duration.ofSeconds(20));
        assertThat(records).hasSize(1);
        JsonNode json = objectMapper.readTree(records.get(0).value());
        assertThat(json.get("eventType").asText()).isEqualTo("OrderCreated");
        assertThat(json.get("orderId").asText()).isEqualTo(order.getId().toString());
        assertThat(json.at("/payload/totalAmount").decimalValue()).isEqualByComparingTo("20.00");
    }

    @Test
    void shouldConfirmOrderAndPublishStatusChangedWhenInventoryReserved() throws Exception {
        // given
        Order order = placeOrder();

        // when
        sendInventoryMessage(Topics.INVENTORY_RESERVED, UUID.randomUUID(), order.getId(), "{}");

        // then
        await().atMost(20, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(statusOf(order.getId())).isEqualTo(OrderStatus.CONFIRMED));
        List<ConsumerRecord<String, String>> records =
                readTopic(Topics.ORDERS_STATUS_CHANGED, order.getId().toString(), 1, Duration.ofSeconds(20));
        assertThat(records).hasSize(1);
        assertThat(objectMapper.readTree(records.get(0).value()).at("/payload/status").asText())
                .isEqualTo("CONFIRMED");
    }

    @Test
    void shouldRejectOrderWhenInventoryRejected() throws Exception {
        // given
        Order order = placeOrder();

        // when
        sendInventoryMessage(Topics.INVENTORY_REJECTED, UUID.randomUUID(), order.getId(),
                "{\"reason\":\"out of stock\"}");

        // then
        await().atMost(20, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(statusOf(order.getId())).isEqualTo(OrderStatus.REJECTED));
    }

    @Test
    void shouldHandleDuplicateDeliveryOnceWhenSameEventArrivesTwice() throws Exception {
        // given
        Order order = placeOrder();
        UUID eventId = UUID.randomUUID();

        // when: the same event (same eventId) delivered twice
        sendInventoryMessage(Topics.INVENTORY_RESERVED, eventId, order.getId(), "{}");
        sendInventoryMessage(Topics.INVENTORY_RESERVED, eventId, order.getId(), "{}");

        // then: one status change, no matter how long we wait for a second one
        await().atMost(20, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(statusOf(order.getId())).isEqualTo(OrderStatus.CONFIRMED));
        List<ConsumerRecord<String, String>> records =
                readTopic(Topics.ORDERS_STATUS_CHANGED, order.getId().toString(), 2, Duration.ofSeconds(6));
        assertThat(records).hasSize(1);
    }

    @Test
    void shouldRequestReleaseAgainWhenReservationArrivesForCancelledOrder() throws Exception {
        // given: the customer cancelled before the reservation result arrived
        Order order = placeOrder();
        orderService.cancelOrder(order.getId());

        // when
        sendInventoryMessage(Topics.INVENTORY_RESERVED, UUID.randomUUID(), order.getId(), "{}");

        // then: orders.cancelled is published a second time and the status stays CANCELLED
        List<ConsumerRecord<String, String>> records =
                readTopic(Topics.ORDERS_CANCELLED, order.getId().toString(), 2, Duration.ofSeconds(20));
        assertThat(records).hasSize(2);
        assertThat(statusOf(order.getId())).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void shouldMoveMessageToDeadLetterTopicWhenMessageIsNotValid() throws Exception {
        // given
        String key = UUID.randomUUID().toString();

        // when
        kafkaTemplate.send(Topics.INVENTORY_RESERVED, key, "this is not json").get(10, TimeUnit.SECONDS);

        // then
        List<ConsumerRecord<String, String>> records =
                readTopic(Topics.INVENTORY_RESERVED_DLT, key, 1, Duration.ofSeconds(30));
        assertThat(records).hasSize(1);
        assertThat(records.get(0).value()).isEqualTo("this is not json");
    }
}