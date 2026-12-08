package pl.przemekdegorski.shop.inventory.outbox;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Turns on @Scheduled processing, which drives the outbox publisher.
 */
@Configuration
@EnableScheduling
public class OutboxConfig {
}
