-- =====================================================================
--  V12 — Furnitorët, tabela e përputhjes, faturat e blerjes
-- =====================================================================
--  Rrjedha që zbaton ky modul:
--
--    Fatura mbërrin  →  rreshtat nxirren  →  përputhen me përbërësit
--    →  NJERIU KONFIRMON  →  stoku rritet dhe kostoja rillogaritet
--
--  Hapi i konfirmimit nuk hiqet kurrë. Një gabim OCR-i që lexon 10 kg
--  në vend të 1 kg do të prishte të gjitha llogaritjet e kostos, dhe
--  askush s'do ta vinte re për javë të tëra.
-- =====================================================================

CREATE TABLE suppliers (
                           id              UUID PRIMARY KEY,
                           tenant_id       UUID         NOT NULL REFERENCES tenants(id),
                           name            VARCHAR(200) NOT NULL,
                           tax_number      VARCHAR(50),
                           email           VARCHAR(255),
                           phone           VARCHAR(50),
                           address         TEXT,
                           payment_terms   VARCHAR(60),
                           is_active       BOOLEAN      NOT NULL DEFAULT TRUE,
                           version         INT          NOT NULL DEFAULT 0,
                           created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
                           updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
                           CONSTRAINT uq_supplier_name UNIQUE (tenant_id, name)
);

CREATE INDEX ix_suppliers_tenant ON suppliers (tenant_id) WHERE is_active = TRUE;

-- ---------------------------------------------------------------------
--  TABELA E PËRPUTHJES
--
--  Fatura shkruan "MOZZ. F.LATTE 2,5KG". Kjo tabelë e përkthen në:
--  përbërësi "Djathë mozzarella", 2500 gram për paketë.
--
--  Herën e parë e konfirmon njeriu; më pas sistemi e njeh vetë.
-- ---------------------------------------------------------------------
CREATE TABLE supplier_product_mappings (
                                           id              UUID PRIMARY KEY,
                                           tenant_id       UUID          NOT NULL REFERENCES tenants(id),
                                           supplier_id     UUID          REFERENCES suppliers(id) ON DELETE CASCADE,
                                           ingredient_id   UUID          NOT NULL REFERENCES ingredients(id),
                                           supplier_text   VARCHAR(300),
                                           barcode         VARCHAR(64),
                                           pack_quantity   NUMERIC(14,3) NOT NULL,
                                           pack_label      VARCHAR(40),
                                           last_unit_cost  NUMERIC(14,5),
                                           times_confirmed INT           NOT NULL DEFAULT 0,
                                           created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
                                           updated_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
                                           CONSTRAINT ck_spm_source CHECK (supplier_text IS NOT NULL OR barcode IS NOT NULL),
                                           CONSTRAINT ck_spm_pack CHECK (pack_quantity > 0)
);

CREATE UNIQUE INDEX ux_spm_text ON supplier_product_mappings
    (tenant_id, supplier_id, lower(supplier_text)) WHERE supplier_text IS NOT NULL;

CREATE INDEX ix_spm_barcode ON supplier_product_mappings (tenant_id, barcode)
    WHERE barcode IS NOT NULL;

CREATE INDEX ix_spm_ingredient ON supplier_product_mappings (ingredient_id);

CREATE TABLE purchase_invoices (
                                   id              UUID PRIMARY KEY,
                                   tenant_id       UUID          NOT NULL REFERENCES tenants(id),
                                   location_id     UUID          NOT NULL REFERENCES locations(id),
                                   supplier_id     UUID          REFERENCES suppliers(id),
                                   invoice_number  VARCHAR(80),
                                   invoice_date    DATE,
                                   subtotal        NUMERIC(14,2),
                                   tax_amount      NUMERIC(14,2),
                                   total           NUMERIC(14,2),
                                   status          VARCHAR(20)   NOT NULL DEFAULT 'DRAFT',
                                   source          VARCHAR(20)   NOT NULL DEFAULT 'MANUAL',
                                   document_url    TEXT,
                                   ocr_raw         JSONB,
                                   confirmed_by    UUID          REFERENCES users(id),
                                   confirmed_at    TIMESTAMPTZ,
                                   posted_at       TIMESTAMPTZ,
                                   note            TEXT,
                                   version         INT           NOT NULL DEFAULT 0,
                                   created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
                                   updated_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
                                   CONSTRAINT ck_pi_status CHECK (status IN ('DRAFT','CONFIRMED','POSTED','CANCELLED')),
                                   CONSTRAINT ck_pi_source CHECK (source IN ('MANUAL','OCR','API','BARCODE')),
                                   CONSTRAINT uq_invoice_number UNIQUE (tenant_id, supplier_id, invoice_number)
);

CREATE INDEX ix_pi_location ON purchase_invoices (location_id, invoice_date DESC);

CREATE INDEX ix_pi_pending ON purchase_invoices (tenant_id, created_at DESC)
    WHERE status = 'DRAFT';

CREATE TABLE purchase_invoice_items (
                                        id              UUID PRIMARY KEY,
                                        tenant_id       UUID          NOT NULL REFERENCES tenants(id),
                                        invoice_id      UUID          NOT NULL REFERENCES purchase_invoices(id) ON DELETE CASCADE,
                                        line_no         INT           NOT NULL,
                                        line_text       VARCHAR(300),
                                        ingredient_id   UUID          REFERENCES ingredients(id),
                                        mapping_id      UUID          REFERENCES supplier_product_mappings(id),
                                        pack_quantity   NUMERIC(14,3),
                                        base_quantity   NUMERIC(14,3),
                                        unit_price      NUMERIC(14,5),
                                        line_total      NUMERIC(14,2),
                                        expires_at      TIMESTAMPTZ,
                                        match_status    VARCHAR(20)   NOT NULL DEFAULT 'UNMATCHED',
                                        CONSTRAINT ck_pii_match CHECK (match_status IN ('UNMATCHED','AUTO_MATCHED','CONFIRMED','IGNORED')),
                                        CONSTRAINT uq_pii_line UNIQUE (invoice_id, line_no)
);

CREATE INDEX ix_pii_invoice ON purchase_invoice_items (invoice_id, line_no);