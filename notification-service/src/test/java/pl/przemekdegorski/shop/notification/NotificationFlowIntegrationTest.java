package pl.przemekdegorski.shop.notification;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import pl.przemekdegorski.shop.notification.domain.Notification;
import pl.przemekdegorski.shop.notification.messaging.Topics;
import pl.przemekdegorski.shop.notification.repository.NotificationRepository;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

/**
 * The whole flow on real MongoDB and Kafka (in Docker containers):
 * orders.status-changed -> consumer -> notification document in MongoDB.
 * The test plays the role of order-service by publishing its messages by hand.
 * It is skipped when Docker is not available.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
class NotificationFlowIntegrationTest {

    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7");

    @Container
    static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:3.9.0")
            .withEnv("KAFKA_LISTENERS", "PLAINTEXT://:9092,BROKER://:9093,CONTROLLER://:9094")
            .withLogConsumer(frame -> System.out.print("[kafka] " + frame.getUtf8String()));

    @DynamicPropertySource
    static void containerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", () -> MONGO.getReplicaSetUrl("notifications"));
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
    }

    @Autowired
    private NotificationRepository repository;

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    private void sendStatusChanged(UUID eventId, UUID orderId, String customerId, String status) throws Exception {
        String message = """
                {"eventId":"%s","eventType":"OrderStatusChanged","version":1,"occurredAt":"%s","orderId":"%s",
                 "payload":{"customerId":"%s","status":"%s"}}
                """.formatted(eventId, Instant.now(), orderId, customerId, status);
        kafkaTemplate.send(Topics.ORDERS_STATUS_CHANGED, orderId.toString(), message).get(10, TimeUnit.SECONDS);
    }

    private List<Notification> notificationsOf(String customerId) {
        return repository.findByCustomerId(customerId, PageRequest.of(0, 50)).getContent();
    }

    /**
     * Reads a topic from the beginning and returns the messages with the given key. Returns early when
     * {@code expected} messages are found, otherwise waits the whole timeout.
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
    void shouldStoreNotificationWhenStatusChangedEventArrives() throws Exception {
        // given
        String customerId = "customer-" + UUID.randomUUID();
        UUID orderId = UUID.randomUUID();

        // when
        sendStatusChanged(UUID.randomUUID(), orderId, customerId, "CONFIRMED");

        // then
        await().atMost(30, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(notificationsOf(customerId)).hasSize(1));
        Notification notification = notificationsOf(customerId).get(0);
        assertThat(notification.getOrderId()).isEqualTo(orderId.toString());
        assertThat(notification.getType()).isEqualTo("CONFIRMED");
        assertThat(notification.getMessage()).contains("confirmed");
        assertThat(notification.getCreatedAt()).isNotNull();
    }

    @Test
    void shouldStoreOnlyOneNotificationWhenSameEventIsDeliveredTwice() throws Exception {
        // given
        String customerId = "customer-" + UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();

        // when: the same event (same eventId) arrives twice, as in at-least-once delivery
        sendStatusChanged(eventId, orderId, customerId, "CONFIRMED");
        sendStatusChanged(eventId, orderId, customerId, "CONFIRMED");

        // then
        await().atMost(30, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(notificationsOf(customerId)).hasSize(1));
        Thread.sleep(2000); // give the second message time to be processed
        assertThat(notificationsOf(customerId)).hasSize(1);
    }

    @Test
    void shouldStoreBothNotificationsWhenOrderChangesStatusTwice() throws Exception {
        // given
        String customerId = "customer-" + UUID.randomUUID();
        UUID orderId = UUID.randomUUID();

        // when: two different events (different eventId) for the same order
        sendStatusChanged(UUID.randomUUID(), orderId, customerId, "CONFIRMED");
        sendStatusChanged(UUID.randomUUID(), orderId, customerId, "CANCELLED");

        // then
        await().atMost(30, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(notificationsOf(customerId)).hasSize(2));
        assertThat(notificationsOf(customerId)).extracting(Notification::getType)
                .containsExactlyInAnyOrder("CONFIRMED", "CANCELLED");
    }

    @Test
    void shouldStoreGenericTextWhenStatusIsUnknown() throws Exception {
        // given
        String customerId = "customer-" + UUID.randomUUID();

        // when
        sendStatusChanged(UUID.randomUUID(), UUID.randomUUID(), customerId, "SHIPPED");

        // then
        await().atMost(30, TimeUnit.SECONDS)
                .untilAsserted(() -> assertThat(notificationsOf(customerId)).hasSize(1));
        assertThat(notificationsOf(customerId).get(0).getMessage()).contains("SHIPPED");
    }

    @Test
    void shouldRejectSecondDocumentWithSameEventIdWhenInsertingDirectly() {
        // given
        UUID eventId = UUID.randomUUID();
        repository.insert(Notification.create(eventId, UUID.randomUUID(), "c", "CONFIRMED", "text"));

        // when / then: proves that the unique index exists (auto-index-creation is on)
        assertThatThrownBy(() ->
                repository.insert(Notification.create(eventId, UUID.randomUUID(), "c", "CONFIRMED", "text")))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void shouldMoveMessageToDeadLetterTopicWhenMessageIsNotValid() throws Exception {
        // given
        String key = UUID.randomUUID().toString();

        // when
        kafkaTemplate.send(Topics.ORDERS_STATUS_CHANGED, key, "this is not json").get(10, TimeUnit.SECONDS);

        // then: no retries for an invalid message, it goes straight to orders.status-changed.DLT
        List<ConsumerRecord<String, String>> records =
                readTopic(Topics.ORDERS_STATUS_CHANGED_DLT, key, 1, Duration.ofSeconds(20));
        assertThat(records).hasSize(1);
        assertThat(records.get(0).value()).isEqualTo("this is not json");
    }
}
