-- Dias de funcionamento (1=segunda ... 7=domingo)
ALTER TABLE tenants ADD COLUMN working_days VARCHAR(20) NOT NULL DEFAULT '1,2,3,4,5,6';

-- Vários profissionais por estabelecimento
CREATE TABLE professionals (
    id         UUID PRIMARY KEY,
    tenant_id  UUID         NOT NULL REFERENCES tenants (id) ON DELETE CASCADE,
    name       VARCHAR(120) NOT NULL,
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_professionals_tenant ON professionals (tenant_id);

-- Cada estabelecimento que já existe ganha 1 profissional padrão
INSERT INTO professionals (id, tenant_id, name)
SELECT gen_random_uuid(), id, 'Profissional principal' FROM tenants;

ALTER TABLE appointments ADD COLUMN professional_id UUID REFERENCES professionals (id);
UPDATE appointments a
   SET professional_id = (SELECT p.id FROM professionals p WHERE p.tenant_id = a.tenant_id LIMIT 1);
ALTER TABLE appointments ALTER COLUMN professional_id SET NOT NULL;

-- A regra anti-sobreposição agora vale POR PROFISSIONAL
ALTER TABLE appointments DROP CONSTRAINT no_overlap;
ALTER TABLE appointments ADD CONSTRAINT no_overlap_professional EXCLUDE USING gist (
    professional_id WITH =,
    tstzrange(starts_at, ends_at) WITH &&
) WHERE (status = 'SCHEDULED');
CREATE INDEX idx_appointments_professional_start ON appointments (professional_id, starts_at);

-- Folgas e feriados (professional_id NULL = estabelecimento inteiro fechado)
CREATE TABLE time_off (
    id              UUID PRIMARY KEY,
    tenant_id       UUID        NOT NULL REFERENCES tenants (id) ON DELETE CASCADE,
    professional_id UUID        REFERENCES professionals (id) ON DELETE CASCADE,
    date_from       DATE        NOT NULL,
    date_to         DATE        NOT NULL,
    reason          VARCHAR(160),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_time_off_dates CHECK (date_to >= date_from)
);
CREATE INDEX idx_time_off_tenant ON time_off (tenant_id, date_from, date_to);

-- Recuperação de senha (guardamos só o HASH do token, nunca o token)
CREATE TABLE password_reset_tokens (
    id         UUID PRIMARY KEY,
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
