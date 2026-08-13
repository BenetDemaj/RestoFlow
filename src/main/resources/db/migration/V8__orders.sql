-- =====================================================================
--  V8 — Porositë, faturat, artikujt
-- =====================================================================
--  Këtu ndodh gjithçka: porosia krijohet në pajisje, dërgohet në
--  kuzhinë, dhe në atë çast stoku zbritet — të gjitha në një
--  transaksion të vetëm.
-- =====================================================================

CREATE TABLE dining_areas
(
    id          UUID PRIMARY KEY,
    tenant_id   UUID         NOT NULL REFERENCES tenants (id),
    location_id UUID         NOT NULL REFERENCES locations (id),
    name        VARCHAR(100) NOT NULL,
    sort_order  INT          NOT NULL DEFAULT 0,
    CONSTRAINT uq_area_name UNIQUE (location_id, name)
);

CREATE TABLE dining_tables
(
    id          UUID PRIMARY KEY,
    tenant_id   UUID        NOT NULL REFERENCES tenants (id),
    location_id UUID        NOT NULL REFERENCES locations (id),
    area_id     UUID REFERENCES dining_areas (id),
    label       VARCHAR(20) NOT NULL,
    seats       INT,
    status      VARCHAR(20) NOT NULL DEFAULT 'FREE',
    version     INT         NOT NULL DEFAULT 0,
    CONSTRAINT uq_table_label UNIQUE (location_id, label),
    CONSTRAINT ck_table_status CHECK (status IN ('FREE', 'OCCUPIED', 'RESERVED', 'DIRTY'))
);
CREATE INDEX ix_tables_location ON dining_tables (location_id, area_id);

CREATE TABLE orders
(
    id                UUID PRIMARY KEY, -- UUID v7 nga pajisja
    tenant_id         UUID           NOT NULL REFERENCES tenants (id),
    location_id       UUID           NOT NULL REFERENCES locations (id),
    order_number      BIGINT         NOT NULL,
    business_date     DATE           NOT NULL,
    table_id          UUID REFERENCES dining_tables (id),
    order_type        VARCHAR(20)    NOT NULL DEFAULT 'DINE_IN',
    status            VARCHAR(20)    NOT NULL DEFAULT 'OPEN',
    waiter_id         UUID REFERENCES users (id),
    guest_count       INT,

    subtotal          NUMERIC(12, 2) NOT NULL DEFAULT 0,
    discount_total    NUMERIC(12, 2) NOT NULL DEFAULT 0,
    tax_total         NUMERIC(12, 2) NOT NULL DEFAULT 0,
    tip_total         NUMERIC(12, 2) NOT NULL DEFAULT 0,
    total             NUMERIC(12, 2) NOT NULL DEFAULT 0,
    -- Kostoja e përbërësve në çastin e shitjes. Kjo kolonë e bën
    -- raportin e marzhit të menjëhershëm — pa rillogaritje.
    cost_total        NUMERIC(12, 4) NOT NULL DEFAULT 0,

    opened_at         TIMESTAMPTZ    NOT NULL DEFAULT now(),
    sent_at           TIMESTAMPTZ,
    closed_at         TIMESTAMPTZ,
    cancelled_by      UUID REFERENCES users (id),
    cancelled_reason  TEXT,

    -- Offline-first
    client_created_at TIMESTAMPTZ,
    synced_at         TIMESTAMPTZ,
    device_id         UUID,
    idempotency_key   VARCHAR(80),

    version           INT            NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ    NOT NULL DEFAULT now(),

    CONSTRAINT uq_order_number UNIQUE (location_id, business_date, order_number),
    CONSTRAINT uq_order_idem UNIQUE (tenant_id, idempotency_key),
    CONSTRAINT ck_order_status CHECK (status IN
                                      ('OPEN', 'SENT', 'PREPARING', 'READY', 'SERVED', 'CLOSED', 'CANCELLED')),
    CONSTRAINT ck_order_type CHECK (order_type IN ('DINE_IN', 'TAKEAWAY', 'DELIVERY'))
);

-- Pamja e sallës — query-ja më e shpeshtë e monitorit.
CREATE INDEX ix_orders_open ON orders (location_id, status, opened_at DESC) WHERE status NOT IN ('CLOSED','CANCELLED');
CREATE INDEX ix_orders_reporting ON orders (location_id, business_date);
CREATE INDEX ix_orders_table ON orders (table_id) WHERE status = 'OPEN';

-- Numërimi për ditë dhe lokacion. Sekuencë e veçantë do të linte
-- boshllëqe; kjo tabelë jep numra të njëpasnjëshëm, siç i pret
-- restoranti dhe autoriteti tatimor.
CREATE TABLE order_counters
(
    location_id   UUID   NOT NULL,
    business_date DATE   NOT NULL,
    last_number   BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (location_id, business_date)
);

CREATE TABLE order_items
(
    id              UUID PRIMARY KEY,
    tenant_id       UUID           NOT NULL REFERENCES tenants (id),
    order_id        UUID           NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    product_id      UUID           NOT NULL REFERENCES products (id),
    variant_id      UUID REFERENCES product_variants (id),

    -- SNAPSHOT: emri, çmimi dhe kostoja ashtu siç ishin kur u shit.
    -- Nëse nesër ndryshon menuja, kjo faturë mbetet e pandryshuar.
    product_name    VARCHAR(200)   NOT NULL,
    variant_name    VARCHAR(100),
    unit_price      NUMERIC(12, 2) NOT NULL,
    unit_cost       NUMERIC(12, 4) NOT NULL DEFAULT 0,

    quantity        NUMERIC(10, 3) NOT NULL DEFAULT 1,
    discount_amount NUMERIC(12, 2) NOT NULL DEFAULT 0,
    line_total      NUMERIC(12, 2) NOT NULL,

    status          VARCHAR(20)    NOT NULL DEFAULT 'NEW',
    note            TEXT,
    course_no       INT,
    prep_station_id UUID REFERENCES prep_stations (id),
    sent_at         TIMESTAMPTZ,
    ready_at        TIMESTAMPTZ,
    voided_at       TIMESTAMPTZ,
    voided_by       UUID REFERENCES users (id),
    void_reason     TEXT,

    -- Dedup në nivel artikulli për sinkronizimin offline.
    client_item_key VARCHAR(80),

    version         INT            NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_oi_status CHECK (status IN
                                   ('NEW', 'SENT', 'PREPARING', 'READY', 'SERVED', 'VOID'))
);
CREATE INDEX ix_order_items_order ON order_items (order_id);
CREATE UNIQUE INDEX ux_oi_client_key ON order_items (tenant_id, client_item_key) WHERE client_item_key IS NOT NULL;

-- Ekrani i kuzhinës: artikujt aktivë të një stacioni.
CREATE INDEX ix_order_items_kds ON order_items (tenant_id, prep_station_id, status, sent_at) WHERE status IN ('SENT','PREPARING');

CREATE TABLE order_item_modifiers
(
    id            UUID PRIMARY KEY,
    tenant_id     UUID           NOT NULL REFERENCES tenants (id),
    order_item_id UUID           NOT NULL REFERENCES order_items (id) ON DELETE CASCADE,
    modifier_id   UUID           NOT NULL REFERENCES modifiers (id),
    modifier_name VARCHAR(120)   NOT NULL, -- SNAPSHOT
    price_delta   NUMERIC(12, 2) NOT NULL DEFAULT 0,
    quantity      INT            NOT NULL DEFAULT 1
);
CREATE INDEX ix_oim_item ON order_item_modifiers (order_item_id);

-- Eventet: shkruhen NË TË NJËJTIN transaksion me porosinë.
-- Një proces i veçantë i lexon dhe i dërgon te KDS-ja përmes WebSocket.
-- Nëse serveri bie para dërgimit, eventi mbetet dhe dërgohet më vonë.
CREATE TABLE outbox_events
(
    id             BIGSERIAL PRIMARY KEY,
    tenant_id      UUID        NOT NULL,
    aggregate_type VARCHAR(40) NOT NULL,
    aggregate_id   UUID        NOT NULL,
    event_type     VARCHAR(60) NOT NULL,
    payload        JSONB       NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    processed_at   TIMESTAMPTZ,
    attempts       INT         NOT NULL DEFAULT 0,
    last_error     TEXT
);
CREATE INDEX ix_outbox_pending ON outbox_events (id) WHERE processed_at IS NULL;