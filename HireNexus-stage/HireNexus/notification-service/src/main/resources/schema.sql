CREATE TABLE IF NOT EXISTS notification_delivery (
 event_id VARCHAR(36) PRIMARY KEY,
 event_type VARCHAR(60) NOT NULL,
 sent_at TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS notification_skipped (
 event_id VARCHAR(36) PRIMARY KEY, event_type VARCHAR(60) NOT NULL, skipped_at TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS notification_failure (
 event_id VARCHAR(36) PRIMARY KEY, event_type VARCHAR(60) NOT NULL, payload TEXT,
 state VARCHAR(20) NOT NULL, failed_at TIMESTAMP NOT NULL, replayed_at TIMESTAMP NULL
);
