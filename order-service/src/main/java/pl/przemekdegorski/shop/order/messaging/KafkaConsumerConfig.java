package pl.przemekdegorski.shop.order.messaging;

import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import pl.przemekdegorski.shop.order.domain.OrderNotFoundException;

/**
 * What happens when a listener throws. Spring Boot applies this handler to every @KafkaListener.
 *
 * <ol>
 *   <li>retry the message up to 3 more times, waiting 1 s, 2 s, 4 s (the partition waits meanwhile,
 *       which keeps the order of messages),</li>
 *   <li>if it still fails, publish it to "&lt;topic&gt;.DLT" (see {@link Topics#DLT_SUFFIX}) and move on, so one bad message
 *       does not block all the messages behind it.</li>
 * </ol>
 * Errors that a retry cannot fix skip step 1 and go to the dead letter topic immediately.
 */
@Configuration
public class KafkaConsumerConfig {

    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate,
                (record, exception) -> new TopicPartition(record.topic() + Topics.DLT_SUFFIX, record.partition()));

        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(3);
        backOff.setInitialInterval(1_000L);
        backOff.setMultiplier(2.0);
        backOff.setMaxInterval(10_000L);

        DefaultErrorHandler errorHandler = new DefaultErrorHandler(recoverer, backOff);
        errorHandler.addNotRetryableExceptions(InvalidEventException.class, OrderNotFoundException.class);
        return errorHandler;
    }
}
