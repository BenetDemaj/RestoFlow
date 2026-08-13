-- =====================================================================
--  V6 — Menuja: kategoritë, produktet, variantet, modifikuesit
-- =====================================================================
--  Kjo është baza mbi të cilën do të ngjiten recetat në V7.
--  Recetat lidhen me tre pika: product_id, variant_id, modifier_id.
--  Prandaj të treja duhet të kenë identitet të qëndrueshëm që tani.
-- =====================================================================

CREATE TABLE categories
(
    id         UUID PRIMARY KEY,
    tenant_id  UUID         NOT NULL REFERENCES tenants (id),
    name       VARCHAR(120) NOT NULL,
    sort_order INT          NOT NULL DEFAULT 0,
    is_active  BOOLEAN      NOT NULL DEFAULT TRUE,
    version    INT          NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_category_name UNIQUE (tenant_id, name)
);
CREATE INDEX ix_categories_tenant ON categories (tenant_id, sort_order) WHERE is_active = TRUE;

CREATE TABLE products
(
    id                  UUID PRIMARY KEY,
    tenant_id           UUID           NOT NULL REFERENCES tenants (id),
    category_id         UUID REFERENCES categories (id),
    -- Cili ekran kuzhine e merr artikullin. Pa këtë, KDS-ja s'di ku ta çojë.
    prep_station_id     UUID REFERENCES prep_stations (id),
    sku                 VARCHAR(60),
    name                VARCHAR(200)   NOT NULL,
    description         TEXT,
    base_price          NUMERIC(12, 2) NOT NULL,
    -- TRUE kur produkti ËSHTË vetë artikull stoku (kola në shishe):
    -- atëherë s'i duhet recetë, lidhet direkt me përbërësin.
    is_stock_item       BOOLEAN        NOT NULL DEFAULT FALSE,
    stock_ingredient_id UUID, -- FK shtohet në V7
    image_url           TEXT,
    sort_order          INT            NOT NULL DEFAULT 0,
    is_active           BOOLEAN        NOT NULL DEFAULT TRUE,
    version             INT            NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_products_price CHECK (base_price >= 0),
    CONSTRAINT uq_product_sku UNIQUE (tenant_id, sku)
);

-- Query-ja më e nxehtë e sistemit: terminali hap menunë.
-- Indeks i pjesshëm — artikujt joaktivë dalin vetvetiu nga indeksi.
CREATE INDEX ix_products_menu ON products (tenant_id, category_id, sort_order) WHERE is_active = TRUE;

CREATE TABLE product_variants
(
    id          UUID PRIMARY KEY,
    tenant_id   UUID           NOT NULL REFERENCES tenants (id),
    product_id  UUID           NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    name        VARCHAR(100)   NOT NULL, -- "E vogël", "E madhe"
    price_delta NUMERIC(12, 2) NOT NULL DEFAULT 0,
    is_default  BOOLEAN        NOT NULL DEFAULT FALSE,
    sort_order  INT            NOT NULL DEFAULT 0,
    is_active   BOOLEAN        NOT NULL DEFAULT TRUE,
    version     INT            NOT NULL DEFAULT 0,
    CONSTRAINT uq_variant_name UNIQUE (product_id, name)
);
CREATE INDEX ix_variants_product ON product_variants (product_id) WHERE is_active = TRUE;

-- Vetëm një variant i parazgjedhur për produkt.
CREATE UNIQUE INDEX ux_variant_default ON product_variants (product_id) WHERE is_default = TRUE;

CREATE TABLE modifier_groups
(
    id         UUID PRIMARY KEY,
    tenant_id  UUID         NOT NULL REFERENCES tenants (id),
    name       VARCHAR(120) NOT NULL, -- "Shtesa", "Zgjidh salcën"
    min_select INT          NOT NULL DEFAULT 0,
    max_select INT,                   -- NULL = pa kufi
    sort_order INT          NOT NULL DEFAULT 0,
    is_active  BOOLEAN      NOT NULL DEFAULT TRUE,
    version    INT          NOT NULL DEFAULT 0,
    CONSTRAINT uq_modifier_group UNIQUE (tenant_id, name),
    CONSTRAINT ck_select_range CHECK (max_select IS NULL OR max_select >= min_select)
);

CREATE TABLE modifiers
(
    id                UUID PRIMARY KEY,
    tenant_id         UUID           NOT NULL REFERENCES tenants (id),
    modifier_group_id UUID           NOT NULL REFERENCES modifier_groups (id) ON DELETE CASCADE,
    name              VARCHAR(120)   NOT NULL, -- "Djathë ekstra"
    price_delta       NUMERIC(12, 2) NOT NULL DEFAULT 0,
    sort_order        INT            NOT NULL DEFAULT 0,
    is_active         BOOLEAN        NOT NULL DEFAULT TRUE,
    version           INT            NOT NULL DEFAULT 0,
    CONSTRAINT uq_modifier_name UNIQUE (modifier_group_id, name)
);
CREATE INDEX ix_modifiers_group ON modifiers (modifier_group_id) WHERE is_active = TRUE;

CREATE TABLE product_modifier_groups
(
    id                UUID PRIMARY KEY,
    tenant_id         UUID NOT NULL REFERENCES tenants (id),
    product_id        UUID NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    modifier_group_id UUID NOT NULL REFERENCES modifier_groups (id) ON DELETE CASCADE,
    sort_order        INT  NOT NULL DEFAULT 0,
    CONSTRAINT uq_pmg UNIQUE (product_id, modifier_group_id)
);
CREATE INDEX ix_pmg_product ON product_modifier_groups (product_id);