-- Idempotent consumer: ids of the events this service has already handled.
-- Kafka delivers at least once, so the same event can arrive twice; a second delivery is skipped.
CREATE TABLE processed_event
(
    event_id     UUID PRIMARY KEY,
    event_type   VARCHAR(100)             NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL
);
