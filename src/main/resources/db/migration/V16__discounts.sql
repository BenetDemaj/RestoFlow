-- =====================================================================
--  V16 — Zbritjet me gjurmë dhe autorizim
-- =====================================================================
--  Deri tani orders.discount_total ishte thjesht një numër: sa u zbrit,
--  pa asnjë të dhënë se PSE dhe me lejen e KUJT.
--
--  Në restorante kjo është pika kryesore e humbjeve. Skema e ndan
--  problemin në dy pjesë:
--
--    discounts        — llojet e lejuara, të përcaktuara nga pronari
--    order_discounts  — çdo zbatim, me kush, sa, pse, dhe me miratimin e kujt
--
--  Vetëm kështu bëhet i mundur raporti që e kap abuzimin: "kush jep më
--  shumë zbritje" — dhe ai raport është arsyeja e vërtetë e këtij moduli.
-- =====================================================================

CREATE TABLE discounts
(
    id                UUID PRIMARY KEY,
    tenant_id         UUID           NOT NULL REFERENCES tenants (id),
    name              VARCHAR(120)   NOT NULL,
    discount_type     VARCHAR(20)    NOT NULL,
    -- PERCENT: 0.1000 = 10%.  AMOUNT: shuma fikse në valutë.
    value             NUMERIC(12, 4) NOT NULL,
    -- ORDER = mbi gjithë faturën, ITEM = mbi një artikull të vetëm.
    scope             VARCHAR(20)    NOT NULL DEFAULT 'ORDER',
    -- Kur TRUE, kërkohet PIN-i i një menaxheri, jo vetëm i kamarierit.
    requires_approval BOOLEAN        NOT NULL DEFAULT FALSE,
    requires_reason   BOOLEAN        NOT NULL DEFAULT FALSE,
    -- Tavan mbrojtës: edhe një zbritje 100% e lejuar nuk kalon dot këtu.
    max_amount        NUMERIC(12, 2),
    is_active         BOOLEAN        NOT NULL DEFAULT TRUE,
    version           INT            NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT uq_discount_name UNIQUE (tenant_id, name),
    CONSTRAINT ck_disc_type CHECK (discount_type IN ('PERCENT', 'AMOUNT')),
    CONSTRAINT ck_disc_scope CHECK (scope IN ('ORDER', 'ITEM')),
    CONSTRAINT ck_disc_value CHECK (value > 0),
    -- Përqindja shprehet si raport: 0.5 = 50%, kurrë 50.
    CONSTRAINT ck_disc_percent CHECK (
        discount_type <> 'PERCENT' OR value <= 1
        )
);
CREATE INDEX ix_discounts_tenant ON discounts (tenant_id) WHERE is_active = TRUE;

CREATE TABLE order_discounts
(
    id            UUID PRIMARY KEY,
    tenant_id     UUID           NOT NULL REFERENCES tenants (id),
    order_id      UUID           NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    -- NULL kur zbritja vlen për gjithë faturën.
    order_item_id UUID REFERENCES order_items (id) ON DELETE CASCADE,
    -- NULL kur është zbritje manuale, jo nga lista e përcaktuar.
    discount_id   UUID REFERENCES discounts (id),

    -- SNAPSHOT: nëse pronari e ndryshon ose e fshin llojin nesër,
    -- fatura e sotme mbetet e lexueshme dhe e auditueshme.
    name_snapshot VARCHAR(120)   NOT NULL,
    discount_type VARCHAR(20)    NOT NULL,
    value         NUMERIC(12, 4) NOT NULL,
    -- Shuma reale e zbritur, pas tavanit dhe rrumbullakimit.
    amount        NUMERIC(12, 2) NOT NULL,

    reason        TEXT,
    -- Kush e zbatoi. NOT NULL me qëllim: zbritje pa autor s'ekziston.
    applied_by    UUID           NOT NULL REFERENCES users (id),
    -- Kush e miratoi, kur lloji e kërkonte.
    approved_by   UUID REFERENCES users (id),
    created_at    TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_od_amount CHECK (amount >= 0)
);
CREATE INDEX ix_od_order ON order_discounts (order_id);

-- Raporti që e kap abuzimin: kush jep më shumë zbritje, dhe sa.
CREATE INDEX ix_od_by_user ON order_discounts (tenant_id, applied_by, created_at DESC);

-- Zbritja për rresht, që totali i tij të mos rillogaritet nga e para.
-- discount_amount ekziston tashmë te order_items.

-- ---------------------------------------------------------------------
--  RLS për tabelat e reja — të njëjtat politika si të tjerat.
-- ---------------------------------------------------------------------
ALTER TABLE discounts ENABLE ROW LEVEL SECURITY;
ALTER TABLE discounts FORCE ROW LEVEL SECURITY;
CREATE
POLICY tenant_isolation ON discounts
    USING (tenant_id = current_tenant_id())
    WITH CHECK (tenant_id = current_tenant_id());

ALTER TABLE order_discounts ENABLE ROW LEVEL SECURITY;
ALTER TABLE order_discounts FORCE ROW LEVEL SECURITY;
CREATE
POLICY tenant_isolation ON order_discounts
    USING (tenant_id = current_tenant_id())
    WITH CHECK (tenant_id = current_tenant_id());