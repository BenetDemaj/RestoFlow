CREATE TABLE tenants
(
    id            UUID PRIMARY KEY,
    name          VARCHAR(200) NOT NULL,
    slug          VARCHAR(80)  NOT NULL,
    country_code  CHAR(2)      NOT NULL DEFAULT 'US',
    currency_code CHAR(3)      NOT NULL DEFAULT 'USD',
    status        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    version       INT          NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_tenants_slug UNIQUE (slug),
    CONSTRAINT ck_tenants_status CHECK (status IN ('ACTIVE', 'SUSPENDED', 'CLOSED'))
);

CREATE TABLE locations
(
    id                 UUID PRIMARY KEY,
    tenant_id          UUID         NOT NULL REFERENCES tenants (id),
    name               VARCHAR(200) NOT NULL,
    address_line1      VARCHAR(200),
    city               VARCHAR(100),
    county             VARCHAR(100), -- taksa amerikane shkon deri te qarku
    state_code         VARCHAR(10),
    postal_code        VARCHAR(20),
    timezone           VARCHAR(64)  NOT NULL DEFAULT 'America/New_York',
    -- Dita e punës nuk fillon në mesnatë. Porosia e orës 01:30 i takon
    -- mbrëmjes së kaluar. Ky është ora kur fillon dita e re.
    business_day_start TIME         NOT NULL DEFAULT '04:00:00',
    status             VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    version            INT          NOT NULL DEFAULT 0,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_locations_tenant ON locations (tenant_id) WHERE status = 'ACTIVE';

-- Llogarit ditën e punës sipas orës LOKALE të restorantit.
-- Kurrë mos përdor now()::date — serveri është në UTC.
CREATE
OR REPLACE FUNCTION pulse_business_date(
    p_ts        TIMESTAMPTZ,
    p_timezone  TEXT,
    p_day_start TIME
) RETURNS DATE
LANGUAGE sql IMMUTABLE AS $$
SELECT ((p_ts AT TIME ZONE p_timezone) - p_day_start) ::date;
$$;

CREATE TABLE users
(
    id                  UUID PRIMARY KEY,
    tenant_id           UUID         NOT NULL REFERENCES tenants (id),
    full_name           VARCHAR(200) NOT NULL,
    email               VARCHAR(255),
    password_hash       VARCHAR(255),
    pin_hash            VARCHAR(255),
    hourly_rate         NUMERIC(10, 2), -- për llogaritjen e kostos së punës
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    last_login_at       TIMESTAMPTZ,
    -- SHTUAR në v3: mbrojtje nga sulmi me forcë brutale mbi PIN-in
    failed_attempts     INT          NOT NULL DEFAULT 0,
    locked_until        TIMESTAMPTZ,
    pin_changed_at      TIMESTAMPTZ,
    password_changed_at TIMESTAMPTZ,
    version             INT          NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_users_tenant_email
    ON users (tenant_id, lower(email)) WHERE email IS NOT NULL;

CREATE TABLE roles
(
    id          UUID PRIMARY KEY,
    tenant_id   UUID REFERENCES tenants (id),
    code        VARCHAR(40)  NOT NULL,
    name        VARCHAR(100) NOT NULL,
    permissions JSONB        NOT NULL DEFAULT '[]'
);

CREATE TABLE user_roles
(
    id          UUID PRIMARY KEY,
    tenant_id   UUID        NOT NULL REFERENCES tenants (id),
    user_id     UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    role_id     UUID        NOT NULL REFERENCES roles (id),
    location_id UUID REFERENCES locations (id),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_user_roles_user ON user_roles (user_id);

-- ---------------------------------------------------------------------
--  SHTUAR në v3.1: STACIONET E PËRGATITJES
--  Deri tani ishte tekst i lirë në products, order_items dhe printers.
--  Nëse dikush shkruante "KUZHINA" në një vend dhe "Kuzhina" në tjetrin,
--  bileta nuk mbërrinte kurrë në ekranin e kuzhinës — pa asnjë gabim.
-- ---------------------------------------------------------------------
CREATE TABLE prep_stations
(
    id             UUID PRIMARY KEY,
    tenant_id      UUID         NOT NULL REFERENCES tenants (id),
    location_id    UUID         NOT NULL REFERENCES locations (id),
    code           VARCHAR(40)  NOT NULL, -- KITCHEN, BAR, PIZZA, DESSERT
    name           VARCHAR(120) NOT NULL,
    -- Kur bileta e kalon këtë kohë, KDS-ja e nxjerr me ngjyrë alarmi.
    target_minutes INT,
    sort_order     INT          NOT NULL DEFAULT 0,
    is_active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_prep_station UNIQUE (location_id, code)
);
CREATE INDEX ix_prep_stations_loc ON prep_stations (location_id) WHERE is_active = TRUE;