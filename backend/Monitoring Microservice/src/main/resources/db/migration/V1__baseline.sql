CREATE TABLE monitored_hosts (
    id uuid PRIMARY KEY,
    name varchar(120) NOT NULL,
    hostname varchar(255),
    ip_address varchar(64),
    environment varchar(80),
    monitoring_enabled boolean NOT NULL,
    status varchar(20),
    last_seen timestamp(6) with time zone,
    created_at timestamp(6) with time zone NOT NULL
);

CREATE TABLE infrastructure_metrics (
    id uuid PRIMARY KEY,
    event_id uuid NOT NULL UNIQUE,
    host_id uuid NOT NULL,
    measured_at timestamp(6) with time zone NOT NULL,
    cpu_percent double precision NOT NULL,
    ram_percent double precision NOT NULL,
    disk_percent double precision NOT NULL,
    network_rx_mbps double precision,
    network_tx_mbps double precision,
    api_response_ms double precision,
    server_available boolean,
    application_available boolean,
    simulated boolean NOT NULL,
    source varchar(255)
);

CREATE INDEX idx_metric_host_time ON infrastructure_metrics (host_id, measured_at);
CREATE INDEX idx_metric_time ON infrastructure_metrics (measured_at);

CREATE TABLE security_events (
    id uuid PRIMARY KEY,
    event_id uuid NOT NULL UNIQUE,
    host_id uuid NOT NULL,
    event_type varchar(100) NOT NULL,
    occurred_at timestamp(6) with time zone NOT NULL,
    username varchar(120),
    source_ip varchar(64),
    outcome varchar(40),
    details varchar(2000),
    simulated boolean NOT NULL,
    source varchar(255)
);

CREATE INDEX idx_security_host_time ON security_events (host_id, occurred_at);
CREATE INDEX idx_security_type_time ON security_events (event_type, occurred_at);

CREATE TABLE detection_rules (
    id uuid PRIMARY KEY,
    name varchar(120) NOT NULL,
    category varchar(30) NOT NULL,
    enabled boolean NOT NULL,
    parameters_json varchar(4000),
    severity varchar(20)
);

CREATE TABLE incidents (
    id uuid PRIMARY KEY,
    title varchar(180) NOT NULL,
    description varchar(4000),
    category varchar(50) NOT NULL,
    severity varchar(20) NOT NULL,
    affected_host uuid NOT NULL,
    status varchar(20) NOT NULL,
    created_at timestamp(6) with time zone NOT NULL,
    updated_at timestamp(6) with time zone NOT NULL
);

CREATE INDEX idx_incident_updated ON incidents (updated_at);

CREATE TABLE incident_related_events (
    incident_id uuid NOT NULL REFERENCES incidents (id),
    related_events uuid NOT NULL,
    PRIMARY KEY (incident_id, related_events)
);

CREATE TABLE incident_history (
    id uuid PRIMARY KEY,
    incident_id uuid NOT NULL,
    status varchar(20) NOT NULL,
    note varchar(1000),
    changed_at timestamp(6) with time zone NOT NULL
);

CREATE INDEX idx_incident_history_incident_time ON incident_history (incident_id, changed_at);

CREATE TABLE alerts (
    id uuid PRIMARY KEY,
    host_id uuid NOT NULL,
    category varchar(30) NOT NULL,
    severity varchar(20) NOT NULL,
    title varchar(180) NOT NULL,
    description varchar(2000),
    status varchar(20) NOT NULL,
    source_event_id uuid,
    created_at timestamp(6) with time zone NOT NULL
);

CREATE INDEX idx_alert_host_time ON alerts (host_id, created_at);
