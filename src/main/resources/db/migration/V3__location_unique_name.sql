-- =====================================================================
--  V3 — Emër unik lokacioni brenda një tenanti
-- =====================================================================
--  Kontrolli në kodin Java (existsByTenantIdAndName) nuk mjafton:
--  dy kërkesa të njëkohshme e kalojnë të dyja dhe futin të dyja rreshtin.
--  Mbrojtja e vërtetë është këtu, në databazë.
-- =====================================================================

ALTER TABLE locations
    ADD CONSTRAINT uq_location_name UNIQUE (tenant_id, name);