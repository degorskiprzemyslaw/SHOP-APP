package pl.przemekdegorski.shop.order.messaging;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Declares the topics. Spring's KafkaAdmin creates the missing ones at startup.
 * Three partitions allow up to three parallel consumers in one group; one replica is enough locally.
 */
@Configuration
public class KafkaTopicConfig {

    private static final int PARTITIONS = 3;
    private static final int REPLICAS = 1;

    @Bean
    NewTopic ordersCreatedTopic() {
        return TopicBuilder.name(Topics.ORDERS_CREATED).partitions(PARTITIONS).replicas(REPLICAS).build();
    }

    @Bean
    NewTopic ordersCancelledTopic() {
        return TopicBuilder.name(Topics.ORDERS_CANCELLED).partitions(PARTITIONS).replicas(REPLICAS).build();
    }
}
