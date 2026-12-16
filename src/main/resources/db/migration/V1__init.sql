CREATE TABLE device (
    id          UUID PRIMARY KEY,
    name        VARCHAR(200) NOT NULL,
    type        VARCHAR(32)  NOT NULL,
    location    VARCHAR(500),
    attributes  JSONB        NOT NULL DEFAULT '{}'::jsonb,
    status      VARCHAR(16)  NOT NULL,
    customer_org_id UUID,                  -- owning customer organization (user-service); NULL = in stock
    version     BIGINT       NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL,
    CONSTRAINT device_status_chk CHECK (status IN ('ACTIVE', 'INACTIVE'))
);
CREATE INDEX device_customer_org_idx ON device (customer_org_id);
CREATE INDEX device_status_type_idx ON device (status, type);
CREATE INDEX device_attributes_gin_idx ON device USING GIN (attributes jsonb_path_ops);

-- Technician <-> device assignments (many-to-many)
CREATE TABLE device_technician (
    device_id     UUID NOT NULL REFERENCES device (id) ON DELETE CASCADE,
    technician_id UUID NOT NULL,
    PRIMARY KEY (device_id, technician_id)
);
CREATE INDEX device_technician_tech_idx ON device_technician (technician_id);

-- Read model of customer organizations (from organization.events) to validate ownership
CREATE TABLE known_organization (
    organization_id UUID PRIMARY KEY,
    status          VARCHAR(16) NOT NULL,
    version         BIGINT      NOT NULL
);

-- Read model of users (from user.events) to validate technician assignments
CREATE TABLE known_user (
    user_id         UUID PRIMARY KEY,
    role            VARCHAR(16) NOT NULL,
    activity_status VARCHAR(16) NOT NULL,
    version         BIGINT      NOT NULL
);

-- Transactional outbox (see platform-common OutboxWriter / OutboxRelay)
CREATE TABLE outbox_event (
    id           BIGSERIAL PRIMARY KEY,
    topic        VARCHAR(200) NOT NULL,
    message_key  VARCHAR(200) NOT NULL,
    payload      TEXT,
    trace_parent VARCHAR(64),                    -- W3C traceparent of the originating request
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    published_at TIMESTAMPTZ
);
CREATE INDEX outbox_unpublished_idx ON outbox_event (id) WHERE published_at IS NULL;
