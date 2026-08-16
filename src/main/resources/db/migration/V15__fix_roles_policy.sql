-- =====================================================================
--  V15 — Ndreqje: rolet e sistemit nën RLS
-- =====================================================================
--  V14 e futi `roles` nën RLS bashkë me tabelat e tjera që kanë
--  tenant_id. Por rolet e sistemit (OWNER, MANAGER, WAITER...) kanë
--  tenant_id = NULL me qëllim: janë të përbashkëta për të gjithë.
--
--  Politika `tenant_id = current_tenant_id()` mbi NULL jep NULL, jo
--  TRUE — pra asnjë rol sistemi nuk kalonte. Dhe meqë query-ja e
--  roleve përdor JOIN të brendshëm, binte edhe rreshti i user_roles.
--
--  Rezultati: token pa asnjë rol, pa asnjë gabim të dukshëm.
--
--  Politika e re lejon rolet e sistemit të lexohen nga kushdo, ndërsa
--  rolet e një tenanti mbeten të tijat.
-- =====================================================================

DROP POLICY IF EXISTS tenant_isolation ON roles;

CREATE POLICY tenant_isolation ON roles
    USING (tenant_id IS NULL OR tenant_id = current_tenant_id())
    -- Shkrimi mbetet i kufizuar: askush s'krijon dot role sistemi
    -- nga aplikacioni — ato vijnë vetëm nga migrimet.
    WITH CHECK (tenant_id = current_tenant_id());