package pl.przemekdegorski.shop.notification.messaging;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Declares the topics. Spring's KafkaAdmin creates the missing ones at startup; a topic that
 * already exists (order-service declares the status topic too) is left alone.
 * The dead letter topic needs at least as many partitions as the source topic,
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
    NewTopic ordersStatusChangedTopic() {
        return topic(Topics.ORDERS_STATUS_CHANGED);
    }

    @Bean
    NewTopic ordersStatusChangedDeadLetterTopic() {
        return topic(Topics.ORDERS_STATUS_CHANGED_DLT);
    }
}
