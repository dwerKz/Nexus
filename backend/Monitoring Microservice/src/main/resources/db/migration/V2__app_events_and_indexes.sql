CREATE TABLE IF NOT EXISTS app_events (
    id uuid PRIMARY KEY,
    event_id uuid NOT NULL UNIQUE,
    host_id uuid NOT NULL,
    event_type varchar(100) NOT NULL,
    occurred_at timestamp(6) with time zone NOT NULL,
    service_name varchar(120) NOT NULL,
    status varchar(40) NOT NULL,
    response_time_ms integer NOT NULL,
    simulated boolean NOT NULL,
    source varchar(255)
);

CREATE INDEX IF NOT EXISTS idx_app_event_host_time ON app_events (host_id, occurred_at);
CREATE INDEX IF NOT EXISTS idx_alert_created ON alerts (created_at);
CREATE INDEX IF NOT EXISTS idx_incident_created ON incidents (created_at);
CREATE INDEX IF NOT EXISTS idx_incident_host_status ON incidents (affected_host, status);
