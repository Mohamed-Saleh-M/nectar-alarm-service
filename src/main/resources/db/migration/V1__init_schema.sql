-- Initial relational schema for Nectar Sensor Alarm to Work Order Service

CREATE TABLE buildings (
    id   BIGSERIAL PRIMARY KEY,
    name VARCHAR(120) NOT NULL UNIQUE
);

CREATE TABLE floors (
    id           BIGSERIAL PRIMARY KEY,
    building_id  BIGINT       NOT NULL REFERENCES buildings (id) ON DELETE CASCADE,
    name         VARCHAR(120) NOT NULL,
    floor_number INT          NOT NULL,
    CONSTRAINT uq_floor_per_building UNIQUE (building_id, name)
);

CREATE TABLE rooms (
    id       BIGSERIAL PRIMARY KEY,
    floor_id BIGINT       NOT NULL REFERENCES floors (id) ON DELETE CASCADE,
    name     VARCHAR(120) NOT NULL,
    CONSTRAINT uq_room_per_floor UNIQUE (floor_id, name)
);

CREATE TABLE assets (
    id           VARCHAR(64) PRIMARY KEY,
    room_id      BIGINT       NOT NULL REFERENCES rooms (id),
    asset_type   VARCHAR(40)  NOT NULL,
    device_type  VARCHAR(40)  NOT NULL,
    name         VARCHAR(120) NOT NULL,
    installed_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE readings (
    id                BIGSERIAL PRIMARY KEY,
    asset_id          VARCHAR(64)      NOT NULL REFERENCES assets (id) ON DELETE CASCADE,
    metric            VARCHAR(64)      NOT NULL,
    reading_value     DOUBLE PRECISION NOT NULL,
    unit              VARCHAR(16),
    reading_timestamp TIMESTAMPTZ      NOT NULL,
    ingested_at       TIMESTAMPTZ      NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_readings_asset_metric_ts
    ON readings (asset_id, metric, reading_timestamp DESC);

CREATE TABLE alarm_rules (
    id               BIGSERIAL PRIMARY KEY,
    name             VARCHAR(120)     NOT NULL,
    description      VARCHAR(500)     NOT NULL,
    metric           VARCHAR(64)      NOT NULL,
    asset_type       VARCHAR(40),
    operator         VARCHAR(16)      NOT NULL,
    threshold        DOUBLE PRECISION NOT NULL,
    duration_seconds INT              NOT NULL DEFAULT 0,
    priority         VARCHAR(16)      NOT NULL,
    enabled          BOOLEAN          NOT NULL DEFAULT TRUE
);

CREATE TABLE alarms (
    id                   BIGSERIAL PRIMARY KEY,
    asset_id             VARCHAR(64)  NOT NULL REFERENCES assets (id) ON DELETE CASCADE,
    rule_id              BIGINT       NOT NULL REFERENCES alarm_rules (id),
    status               VARCHAR(16)  NOT NULL,
    priority             VARCHAR(16)  NOT NULL,
    message              VARCHAR(500) NOT NULL,
    triggered_reading_ts TIMESTAMPTZ  NOT NULL,
    raised_at            TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    cleared_at           TIMESTAMPTZ
);

-- Enforce at most one ACTIVE alarm per (asset, rule) at the database level
CREATE UNIQUE INDEX uq_active_alarm_per_asset_rule
    ON alarms (asset_id, rule_id)
    WHERE status = 'ACTIVE';

CREATE INDEX idx_alarms_status_raised_at
    ON alarms (status, raised_at DESC);

CREATE TABLE technicians (
    id        BIGSERIAL PRIMARY KEY,
    name      VARCHAR(120) NOT NULL UNIQUE,
    specialty VARCHAR(64)  NOT NULL
);

CREATE TABLE work_orders (
    id              BIGSERIAL PRIMARY KEY,
    title           VARCHAR(200)  NOT NULL,
    description     VARCHAR(1000) NOT NULL,
    work_order_type VARCHAR(24)   NOT NULL,
    asset_id        VARCHAR(64)   NOT NULL REFERENCES assets (id),
    location        VARCHAR(255)  NOT NULL,
    priority        VARCHAR(16)   NOT NULL,
    status          VARCHAR(24)   NOT NULL,
    technician_id   BIGINT        REFERENCES technicians (id),
    alarm_id        BIGINT        UNIQUE REFERENCES alarms (id),
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    closed_at       TIMESTAMPTZ,
    closing_notes   VARCHAR(1000)
);

CREATE INDEX idx_work_orders_status_priority
    ON work_orders (status, priority, created_at DESC);

CREATE INDEX idx_work_orders_pm_lookup
    ON work_orders (asset_id, work_order_type, created_at DESC);

CREATE TABLE work_order_history (
    id            BIGSERIAL PRIMARY KEY,
    work_order_id BIGINT        NOT NULL REFERENCES work_orders (id) ON DELETE CASCADE,
    event_type    VARCHAR(40)   NOT NULL,
    note          VARCHAR(1000) NOT NULL,
    actor         VARCHAR(120)  NOT NULL,
    created_at    TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_work_order_history_wo
    ON work_order_history (work_order_id, created_at ASC);
