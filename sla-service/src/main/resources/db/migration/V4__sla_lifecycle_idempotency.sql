CREATE TABLE sla_processed_events (
    event_id VARCHAR(36) PRIMARY KEY,
    event_type VARCHAR(40) NOT NULL,
    ticket_id BIGINT NOT NULL,
    processed_at DATETIME(6) NOT NULL,
    INDEX idx_sla_processed_ticket (ticket_id)
);

ALTER TABLE ticket_deadlines
    ADD COLUMN sla_status VARCHAR(32) NOT NULL DEFAULT 'ON_TRACK';
