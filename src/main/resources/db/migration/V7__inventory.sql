-- =====================================================================
--  V7 — Inventari: përbërësit, recetat, regjistri i lëvizjeve
-- =====================================================================
--  Rruga e nxehtë e këtij moduli është zbritja e stokut kur porosia
--  shkon në kuzhinë. Ajo ndodh 30-50 herë në sekondë gjatë pikut,
--  prandaj çdo vendim këtu është marrë për atë çast.
-- =====================================================================

CREATE TABLE ingredients
(
    id                  UUID PRIMARY KEY,
    tenant_id           UUID         NOT NULL REFERENCES tenants (id),
    name                VARCHAR(200) NOT NULL,
    -- Njësia bazë është gjithmonë e vogla: gram, mililitër, copë.
    -- Paketimet konvertohen në të gjatë pranimit të mallit.
    base_unit           VARCHAR(10)  NOT NULL,
    category            VARCHAR(80),
    -- Përbërës i prodhuar në kuzhinë (salcë, brumë), jo i blerë.
    is_prep_item        BOOLEAN      NOT NULL DEFAULT FALSE,
    track_batches       BOOLEAN      NOT NULL DEFAULT FALSE,
    low_stock_threshold NUMERIC(14, 3),
    shelf_life_days     INT,
    is_active           BOOLEAN      NOT NULL DEFAULT TRUE,
    version             INT          NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_base_unit CHECK (base_unit IN ('g', 'ml', 'pc')),
    CONSTRAINT uq_ingredient_name UNIQUE (tenant_id, name)
);
CREATE INDEX ix_ingredients_tenant ON ingredients (tenant_id) WHERE is_active = TRUE;

-- Tani produkti mund të lidhet me përbërësin (kola në shishe).
ALTER TABLE products
    ADD CONSTRAINT fk_products_stock_ingredient
        FOREIGN KEY (stock_ingredient_id) REFERENCES ingredients (id);

-- ---------------------------------------------------------------------
--  RECETAT — tre pronarë të mundshëm, saktësisht një i mbushur:
--    product_id          → receta bazë e produktit
--    modifier_id         → sasia shtesë e një modifikuesi
--    prep_ingredient_id  → salca që prodhohet nga përbërës të tjerë
--
--  variant_id NULL = vlen për të gjitha variantet.
--  variant_id i mbushur = mbivendos recetën bazë për atë masë.
-- ---------------------------------------------------------------------
CREATE TABLE recipes
(
    id                 UUID PRIMARY KEY,
    tenant_id          UUID           NOT NULL REFERENCES tenants (id),
    product_id         UUID REFERENCES products (id) ON DELETE CASCADE,
    variant_id         UUID REFERENCES product_variants (id) ON DELETE CASCADE,
    modifier_id        UUID REFERENCES modifiers (id) ON DELETE CASCADE,
    prep_ingredient_id UUID REFERENCES ingredients (id) ON DELETE CASCADE,
    yield_quantity     NUMERIC(14, 3) NOT NULL DEFAULT 1,
    prep_minutes       INT,
    version_no         INT            NOT NULL DEFAULT 1,
    is_active          BOOLEAN        NOT NULL DEFAULT TRUE,
    valid_from         TIMESTAMPTZ    NOT NULL DEFAULT now(),
    valid_to           TIMESTAMPTZ,
    version            INT            NOT NULL DEFAULT 0,
    created_at         TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_recipe_owner CHECK (
        (product_id IS NOT NULL):: int +
        (modifier_id IS NOT NULL):: int +
        (prep_ingredient_id IS NOT NULL):: int = 1
) ,
    CONSTRAINT ck_recipe_variant CHECK (
        variant_id IS NULL OR product_id IS NOT NULL
    )
);

-- Vetëm një recetë aktive për çdo kombinim produkt+variant.
CREATE UNIQUE INDEX ux_recipe_product_variant
    ON recipes (product_id, COALESCE(variant_id, '00000000-0000-0000-0000-000000000000'::uuid)) WHERE is_active = TRUE AND product_id IS NOT NULL;

CREATE UNIQUE INDEX ux_recipe_modifier ON recipes (modifier_id) WHERE is_active = TRUE AND modifier_id IS NOT NULL;

CREATE UNIQUE INDEX ux_recipe_prep ON recipes (prep_ingredient_id) WHERE is_active = TRUE AND prep_ingredient_id IS NOT NULL;

CREATE TABLE recipe_items
(
    id            UUID PRIMARY KEY,
    tenant_id     UUID           NOT NULL REFERENCES tenants (id),
    recipe_id     UUID           NOT NULL REFERENCES recipes (id) ON DELETE CASCADE,
    ingredient_id UUID           NOT NULL REFERENCES ingredients (id),
    quantity      NUMERIC(14, 3) NOT NULL,
    -- Rendimenti: 1kg mish i papërpunuar jep ~800g të përdorshme.
    -- 0.2000 = 20% humbje. Prek koston, jo sasinë e konsumuar.
    waste_factor  NUMERIC(6, 4)  NOT NULL DEFAULT 0,
    CONSTRAINT ck_recipe_qty CHECK (quantity > 0),
    CONSTRAINT ck_waste CHECK (waste_factor >= 0 AND waste_factor < 1),
    CONSTRAINT uq_recipe_ingredient UNIQUE (recipe_id, ingredient_id)
);
CREATE INDEX ix_recipe_items_recipe ON recipe_items (recipe_id);

-- ---------------------------------------------------------------------
--  REGJISTRI — vetëm INSERT. Kurrë UPDATE, kurrë DELETE.
--  Anulimi shkruhet si lëvizje e kundërt, nuk fshihet rreshti.
-- ---------------------------------------------------------------------
CREATE TABLE stock_movements
(
    id             UUID PRIMARY KEY,
    tenant_id      UUID           NOT NULL REFERENCES tenants (id),
    location_id    UUID           NOT NULL REFERENCES locations (id),
    ingredient_id  UUID           NOT NULL REFERENCES ingredients (id),
    quantity_delta NUMERIC(14, 3) NOT NULL, -- + hyrje, − dalje
    unit_cost      NUMERIC(14, 5),
    movement_type  VARCHAR(20)    NOT NULL,
    reference_type VARCHAR(30),
    reference_id   UUID,
    note           TEXT,
    created_by     UUID REFERENCES users (id),
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_movement_type CHECK (movement_type IN
                                       ('PURCHASE', 'SALE', 'WASTE', 'ADJUSTMENT', 'RETURN',
                                        'TRANSFER_IN', 'TRANSFER_OUT', 'COUNT',
                                        'PRODUCTION_IN', 'PRODUCTION_OUT'))
);

-- "Ku më shkuan 3kg djathë sot?" — përgjigje e menjëhershme.
CREATE INDEX ix_sm_lookup ON stock_movements
    (location_id, ingredient_id, created_at DESC);
-- Gjurmimi prapa: cilat lëvizje i takojnë kësaj porosie.
CREATE INDEX ix_sm_reference ON stock_movements (reference_type, reference_id);

-- ---------------------------------------------------------------------
--  GJENDJA AKTUALE — cache mbi regjistrin.
--
--  PA kolonë version me qëllim. Përditësohet me:
--      UPDATE ... SET quantity = quantity - X
--  që Postgres e bën atomike me një bllokim rreshti prej mikrosekondash.
--
--  Bllokimi optimist këtu do të prodhonte konflikte të kota: gjatë
--  pikut pesë porosi prekin të njëjtin djathë brenda një sekonde,
--  dhe katër prej tyre do të dështonin pa nevojë.
-- ---------------------------------------------------------------------
CREATE TABLE stock_levels
(
    tenant_id     UUID           NOT NULL REFERENCES tenants (id),
    location_id   UUID           NOT NULL REFERENCES locations (id),
    ingredient_id UUID           NOT NULL REFERENCES ingredients (id),
    quantity      NUMERIC(14, 3) NOT NULL DEFAULT 0,
    avg_unit_cost NUMERIC(14, 5) NOT NULL DEFAULT 0,
    updated_at    TIMESTAMPTZ    NOT NULL DEFAULT now(),
    PRIMARY KEY (location_id, ingredient_id)
);

-- Alarmi i stokut të ulët — indeks i pjesshëm, mbetet gjithmonë i vogël.
CREATE INDEX ix_stock_low ON stock_levels (location_id) WHERE quantity <= 0;