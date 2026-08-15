-- =====================================================================
--  V13 — Taksat: grupet, normat sipas juridiksionit, zbërthimi
-- =====================================================================
--  Një kolonë e vetme takse nuk mjafton në SHBA. Norma varet nga:
--    · shteti, qarku, qyteti, distrikti special — të gjitha bashkë
--    · lloji i produktit (ushqim i përgatitur / ushqimor / alkool)
--    · mënyra e konsumit (në lokal / me vete) në disa shtete
--    · data — normat ndryshojnë, dhe faturat e vjetra s'duhet të lëvizin
--
--  Prandaj: grupe taksash për produktet, norma për juridiksion, dhe
--  zbërthim i ruajtur për çdo rresht porosie — sepse deklarata mujore
--  kërkon të dijë sa u mblodh veçmas për secilin juridiksion.
-- =====================================================================

CREATE TABLE tax_groups
(
    id         UUID PRIMARY KEY,
    tenant_id  UUID         NOT NULL REFERENCES tenants (id),
    code       VARCHAR(40)  NOT NULL,
    name       VARCHAR(120) NOT NULL,
    -- Grupi që merret kur produkti s'ka të vetin.
    is_default BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_tax_group UNIQUE (tenant_id, code)
);

-- Vetëm një grup i parazgjedhur për tenant.
CREATE UNIQUE INDEX ux_tax_group_default ON tax_groups (tenant_id) WHERE is_default = TRUE;

CREATE TABLE tax_rates
(
    id                 UUID PRIMARY KEY,
    tenant_id          UUID          NOT NULL REFERENCES tenants (id),
    tax_group_id       UUID          NOT NULL REFERENCES tax_groups (id) ON DELETE CASCADE,
    -- NULL = vlen për të gjitha lokacionet e tenantit.
    location_id        UUID REFERENCES locations (id) ON DELETE CASCADE,
    jurisdiction_level VARCHAR(20)   NOT NULL,
    jurisdiction_name  VARCHAR(120)  NOT NULL,
    -- 0.062500 = 6.25%. Gjashtë shifra sepse disa distrikte
    -- kanë norma si 0.001750.
    rate               NUMERIC(9, 6) NOT NULL,
    -- NULL = vlen për çdo lloj porosie; përndryshe DINE_IN ose TAKEAWAY.
    applies_to_type    VARCHAR(20),
    -- Taksë mbi taksë: disa juridiksione e llogarisin mbi bazën
    -- që përfshin tashmë taksën e nivelit më të ulët.
    is_compound        BOOLEAN       NOT NULL DEFAULT FALSE,
    valid_from         DATE          NOT NULL DEFAULT CURRENT_DATE,
    valid_to           DATE,
    created_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_tax_level CHECK (jurisdiction_level IN
                                   ('STATE', 'COUNTY', 'CITY', 'SPECIAL')),
    CONSTRAINT ck_tax_rate CHECK (rate >= 0 AND rate < 1),
    CONSTRAINT ck_tax_applies CHECK (applies_to_type IS NULL
        OR applies_to_type IN ('DINE_IN', 'TAKEAWAY', 'DELIVERY'))
);

-- Kërkimi i normave aktive për një lokacion dhe grup takse — bëhet
-- për çdo porosi, prandaj indeksi mbulon saktësisht atë rrugë.
CREATE INDEX ix_tax_rates_lookup ON tax_rates
    (tenant_id, tax_group_id, valid_from DESC);

-- Produkti i takon një grupi taksash, jo një norme.
ALTER TABLE products
    ADD COLUMN tax_group_id UUID REFERENCES tax_groups (id);

-- Taksa e ngrirë për çdo rresht: norma e kombinuar dhe shuma.
ALTER TABLE order_items
    ADD COLUMN tax_rate_total NUMERIC(9, 6) NOT NULL DEFAULT 0,
    ADD COLUMN tax_amount     NUMERIC(12,4) NOT NULL DEFAULT 0;

-- ---------------------------------------------------------------------
--  ZBËRTHIMI PËR JURIDIKSION
--
--  Pa këtë tabelë, deklarata tatimore mujore është e pamundur: shteti
--  kërkon të dijë sa u mblodh veçmas për secilin nivel, jo totalin.
--
--  Normat ruhen si snapshot — nëse qyteti e ngre taksën nesër, faturat
--  e sotme mbeten të pandryshuara.
-- ---------------------------------------------------------------------
CREATE TABLE order_item_taxes
(
    id                 UUID PRIMARY KEY,
    tenant_id          UUID           NOT NULL REFERENCES tenants (id),
    order_item_id      UUID           NOT NULL REFERENCES order_items (id) ON DELETE CASCADE,
    tax_rate_id        UUID REFERENCES tax_rates (id),
    jurisdiction_level VARCHAR(20)    NOT NULL,
    jurisdiction_name  VARCHAR(120)   NOT NULL,
    rate               NUMERIC(9, 6)  NOT NULL,
    amount             NUMERIC(12, 4) NOT NULL
);
CREATE INDEX ix_oit_item ON order_item_taxes (order_item_id);

-- Përmbledhja për deklaratën mujore.
CREATE INDEX ix_oit_reporting ON order_item_taxes (tenant_id, jurisdiction_name);