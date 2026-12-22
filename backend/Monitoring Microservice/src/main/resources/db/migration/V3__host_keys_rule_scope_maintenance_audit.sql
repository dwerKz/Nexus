ALTER TABLE monitored_hosts ADD COLUMN IF NOT EXISTS api_key_hash varchar(64);

ALTER TABLE detection_rules ADD COLUMN IF NOT EXISTS host_id uuid;

CREATE TABLE IF NOT EXISTS maintenance_windows (
    id uuid PRIMARY KEY,
    host_id uuid,
    starts_at timestamp(6) with time zone NOT NULL,
    ends_at timestamp(6) with time zone NOT NULL,
    reason varchar(255),
    created_by varchar(64),
    created_at timestamp(6) with time zone NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_maintenance_time ON maintenance_windows (starts_at, ends_at);

CREATE TABLE IF NOT EXISTS audit_log (
    id uuid PRIMARY KEY,
    actor varchar(64),
    action varchar(60) NOT NULL,
    target_type varchar(40),
    target_id varchar(64),
    details varchar(1000),
    created_at timestamp(6) with time zone NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_audit_created ON audit_log (created_at);
