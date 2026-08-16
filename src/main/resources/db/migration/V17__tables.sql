-- =====================================================================
--  V17 — Tavolinat: bashkimi, caktimi i kamarierit, gjurma e kohës
-- =====================================================================
--  dining_areas dhe dining_tables ekzistojnë që nga V8 dhe janë tashmë
--  nën RLS (blloku i V14 mbuloi çdo tabelë me tenant_id).
--
--  Këtu shtohet ajo që restoranti përdor çdo ditë por skema s'e kishte:
--
--    · BASHKIMI — një grup prej dhjetë vetash zë tri tavolina, por
--      paguan një faturë. Pa këtë, kamarieri detyrohet t'i mbajë tri
--      porosi të ndara dhe t'i mbledhë me dorë.
--
--    · KAMARIERI I CAKTUAR — kush përgjigjet për këtë tavolinë në këtë
--      ndërrim. Pa të, monitori i sallës s'di kujt t'ia tregojë.
--
--    · occupied_at — sa kohë ka që rri kjo tavolinë. Shifra që tregon
--      qarkullimin, dhe që menaxheri e shikon kur salla është plot.
-- =====================================================================

ALTER TABLE dining_tables
    ADD COLUMN merged_into_id     UUID REFERENCES dining_tables(id),
    ADD COLUMN assigned_waiter_id UUID REFERENCES users(id),
    ADD COLUMN occupied_at        TIMESTAMPTZ,
    ADD COLUMN is_active          BOOLEAN NOT NULL DEFAULT TRUE;

-- Një tavolinë s'mund të bashkohet me vetveten.
ALTER TABLE dining_tables
    ADD CONSTRAINT ck_table_merge CHECK (merged_into_id IS NULL OR merged_into_id <> id);

-- Pamja e sallës: tavolinat aktive të një lokacioni, të renditura.
CREATE INDEX ix_tables_floor ON dining_tables (location_id, area_id, label)
    WHERE is_active = TRUE;

-- Tavolinat e një kamarieri gjatë ndërrimit.
CREATE INDEX ix_tables_waiter ON dining_tables (assigned_waiter_id)
    WHERE assigned_waiter_id IS NOT NULL;