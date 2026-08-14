-- =====================================================================
--  V9 — Kostoja për rresht porosie
-- =====================================================================
--  Deri tani kostoja ruhej vetëm si unit_cost, e llogaritur duke
--  pjesëtuar koston e rreshtit me sasinë. Me sasi si 3 ose 7,
--  unit_cost × quantity nuk jep më kostot e sakta — dhe raportet
--  mujore e grumbullojnë atë devijim.
--
--  Tani line_cost është vlera autoritative; unit_cost mbetet vetëm
--  informativ. Totali i porosisë del nga mbledhja e line_cost, pa
--  asnjë pjesëtim — pra pa asnjë humbje qindarke.
--
--  cost_status e bën të dallueshme mungesën e recetës nga kostoja
--  zero. Pa të, një produkt pa recetë duket si marzh 100%.
-- =====================================================================

ALTER TABLE order_items
    ADD COLUMN line_cost   NUMERIC(14,4) NOT NULL DEFAULT 0,
    ADD COLUMN cost_status VARCHAR(20)   NOT NULL DEFAULT 'PENDING';

ALTER TABLE order_items
    ADD CONSTRAINT ck_oi_cost_status
        CHECK (cost_status IN ('PENDING','COSTED','NO_RECIPE'));

-- Raporti "cilat produkte s'kanë recetë" — indeks i pjesshëm,
-- mbetet i vogël sepse mbulon vetëm rastet problematike.
CREATE INDEX ix_oi_no_recipe ON order_items (tenant_id)
    WHERE cost_status = 'NO_RECIPE';