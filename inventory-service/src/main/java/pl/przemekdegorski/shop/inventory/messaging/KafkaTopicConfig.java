package pl.przemekdegorski.shop.inventory.messaging;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Declares the topics. Spring's KafkaAdmin creates the missing ones at startup; a topic that
 * already exists (order-service declares some of the same ones) is left alone.
 * The dead letter topics need at least as many partitions as the source topics,
 * because a failed record is sent to the same partition number in "&lt;topic&gt;.DLT".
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
    NewTopic inventoryReservedTopic() {
        return topic(Topics.INVENTORY_RESERVED);
    }

    @Bean
    NewTopic inventoryRejectedTopic() {
        return topic(Topics.INVENTORY_REJECTED);
    }

    @Bean
    NewTopic ordersCreatedDeadLetterTopic() {
        return topic(Topics.ORDERS_CREATED_DLT);
    }

    @Bean
    NewTopic ordersCancelledDeadLetterTopic() {
        return topic(Topics.ORDERS_CANCELLED_DLT);
    }
}
