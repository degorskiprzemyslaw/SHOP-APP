package pl.przemekdegorski.shop.order.messaging;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Declares the topics. Spring's KafkaAdmin creates the missing ones at startup (an existing topic
 * is left alone, so it is safe that inventory-service will declare its own topics too).
 * Three partitions allow up to three parallel consumers in one group; one replica is enough locally.
 *
 * <p>The dead letter topics must have at least as many partitions as the source topic, because
 * a failed record is sent to the same partition number in "&lt;topic&gt;.DLT".
 */
@Configuration
public class KafkaTopicConfig {

    private static final int PARTITIONS = 3;
    private static final int REPLICAS = 1;

    private static NewTopic topic(String name) {
        return TopicBuilder.name(name).partitions(PARTITIONS).replicas(REPLICAS).build();
    }

    @Bean
    NewTopic ordersCreatedTopic() {
        return topic(Topics.ORDERS_CREATED);
    }

    @Bean
    NewTopic ordersCancelledTopic() {
        return topic(Topics.ORDERS_CANCELLED);
    }

    @Bean
    NewTopic ordersStatusChangedTopic() {
        return topic(Topics.ORDERS_STATUS_CHANGED);
    }

    @Bean
    NewTopic inventoryReservedTopic() {
        return topic(Topics.INVENTORY_RESERVED);
    }

    @Bean
    NewTopic inventoryRejectedTopic() {
        return topic(Topics.INVENTORY_REJECTED);
    }

    @Bean
    NewTopic inventoryReservedDeadLetterTopic() {
        return topic(Topics.INVENTORY_RESERVED_DLT);
    }

    @Bean
    NewTopic inventoryRejectedDeadLetterTopic() {
        return topic(Topics.INVENTORY_REJECTED_DLT);
    }
}
