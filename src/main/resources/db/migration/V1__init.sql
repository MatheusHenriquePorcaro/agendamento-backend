-- Necessário para impedir horários sobrepostos direto no banco (à prova de corrida).
CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE tenants (
    id                  UUID PRIMARY KEY,
    name                VARCHAR(120) NOT NULL,
    slug                VARCHAR(60)  NOT NULL UNIQUE,
    timezone            VARCHAR(60)  NOT NULL DEFAULT 'America/Sao_Paulo',
    opening_time        TIME         NOT NULL DEFAULT '09:00',
    closing_time        TIME         NOT NULL DEFAULT '18:00',
    subscription_status VARCHAR(20)  NOT NULL DEFAULT 'TRIAL',
    stripe_customer_id  VARCHAR(80),
    trial_ends_at       TIMESTAMPTZ  NOT NULL,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_tenants_stripe_customer ON tenants (stripe_customer_id);

CREATE TABLE users (
    id            UUID PRIMARY KEY,
    tenant_id     UUID         NOT NULL REFERENCES tenants (id) ON DELETE CASCADE,
    name          VARCHAR(120) NOT NULL,
    email         VARCHAR(160) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_users_tenant ON users (tenant_id);

CREATE TABLE services (
    id               UUID PRIMARY KEY,
    tenant_id        UUID         NOT NULL REFERENCES tenants (id) ON DELETE CASCADE,
    name             VARCHAR(120) NOT NULL,
    description      VARCHAR(500),
    duration_minutes INT          NOT NULL CHECK (duration_minutes BETWEEN 5 AND 480),
    price_cents      INT          NOT NULL CHECK (price_cents >= 0),
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_services_tenant ON services (tenant_id);

CREATE TABLE appointments (
    id             UUID PRIMARY KEY,
    tenant_id      UUID         NOT NULL REFERENCES tenants (id) ON DELETE CASCADE,
    service_id     UUID         NOT NULL REFERENCES services (id),
    customer_name  VARCHAR(120) NOT NULL,
    customer_email VARCHAR(160) NOT NULL,
    customer_phone VARCHAR(30),
    starts_at      TIMESTAMPTZ  NOT NULL,
    ends_at        TIMESTAMPTZ  NOT NULL,
    status         VARCHAR(20)  NOT NULL DEFAULT 'SCHEDULED',
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT chk_appointment_time CHECK (ends_at > starts_at),
    -- 1 profissional por estabelecimento: dois agendamentos ativos não podem se sobrepor.
    CONSTRAINT no_overlap EXCLUDE USING gist (
        tenant_id WITH =,
        tstzrange(starts_at, ends_at) WITH &&
    ) WHERE (status = 'SCHEDULED')
);
CREATE INDEX idx_appointments_tenant_start ON appointments (tenant_id, starts_at);
