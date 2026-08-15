-- =====================================================================
--  V11 — Indekse për raportet e dashboard-it
-- =====================================================================
--  Raportet skanojnë periudha, jo rreshta të veçantë. Pa këto indekse
--  një pyetje "shitjet e muajit" do të bënte seq scan mbi të gjitha
--  porositë e historisë.
-- =====================================================================

-- Shitjet e mbyllura për një periudhë — query-ja bazë e çdo raporti.
CREATE INDEX ix_orders_closed ON orders (location_id, business_date, status)
    WHERE status = 'CLOSED';

-- Marzhi për produkt: bashkon order_items me porositë e mbyllura.
CREATE INDEX ix_order_items_product ON order_items (product_id, tenant_id)
    WHERE status <> 'VOID';

-- Pagesat sipas metodës për një ditë pune.
CREATE INDEX ix_payments_daily ON payments (location_id, created_at)
    WHERE status = 'CAPTURED';

-- Lëvizjet e stokut sipas llojit — për raportin e humbjeve.
CREATE INDEX ix_sm_type ON stock_movements (location_id, movement_type, created_at DESC);