-- =====================================================================
--  V14 — Row-Level Security: rrjeta e fundit e izolimit
-- =====================================================================
--  Deri tani izolimi ka varur nga disiplina: çdo query duhet të mbajë
--  tenant_id. Kjo funksionon derisa dikush harron një herë të vetme —
--  dhe atëherë defekti nuk shfaqet si gabim, por si të dhëna të huaja
--  që duken plotësisht normale.
--
--  RLS e bën harresën të padëmshme: Postgres vetë refuzon të kthejë
--  rreshta që s'i takojnë tenantit aktiv.
--
--  MEKANIZMI: aplikacioni vendos `app.tenant_id` në çdo lidhje para
--  se ta përdorë. Politikat e krahasojnë me kolonën tenant_id.
--  Kur nuk është vendosur, current_setting kthen NULL, krahasimi bëhet
--  NULL, dhe asnjë rresht nuk kalon — mohim si parazgjedhje.
--
--  FORCE është i domosdoshëm: pa të, pronari i tabelës (përdoruesi
--  `pulse`, i cili është edhe aplikacioni) do t'i anashkalonte
--  politikat pa e ditur askush.
-- =====================================================================

-- ---------------------------------------------------------------------
--  Funksioni ndihmës: tenanti aktiv, ose NULL nëse s'është vendosur.
--  STABLE sepse brenda një query vlera nuk ndryshon — kjo i lejon
--  planifikuesit ta thërrasë një herë, jo për çdo rresht.
-- ---------------------------------------------------------------------
CREATE OR REPLACE FUNCTION current_tenant_id() RETURNS UUID
LANGUAGE sql STABLE AS $$
SELECT NULLIF(current_setting('app.tenant_id', true), '')::uuid;
$$;

-- ---------------------------------------------------------------------
--  Zbatimi mbi të gjitha tabelat me tenant_id.
--
--  Bëhet me DO-bllok në vend të 40 deklaratave të shkruara me dorë:
--  çdo tabelë e ardhshme me kolonën tenant_id do të mbrohet vetëm
--  duke e ri-ekzekutuar këtë bllok në një migrim të ri.
-- ---------------------------------------------------------------------
DO $$
DECLARE
t RECORD;
BEGIN
FOR t IN
SELECT c.relname AS table_name
FROM pg_class c
         JOIN pg_namespace n ON n.oid = c.relnamespace
         JOIN pg_attribute a ON a.attrelid = c.oid
WHERE n.nspname = 'public'
  AND c.relkind = 'r'
  AND a.attname = 'tenant_id'
  AND a.attnum > 0
  AND NOT a.attisdropped
  -- users dhe refresh_tokens përjashtohen: shih koment më poshtë.
  AND c.relname NOT IN ('users', 'refresh_tokens', 'login_attempts')
    LOOP
        EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', t.table_name);
EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', t.table_name);

EXECUTE format(
        'CREATE POLICY tenant_isolation ON %I
             USING (tenant_id = current_tenant_id())
             WITH CHECK (tenant_id = current_tenant_id())',
        t.table_name);
END LOOP;
END $$;

-- ---------------------------------------------------------------------
--  PSE users, refresh_tokens DHE login_attempts JANË TË PËRJASHTUARA
--
--  Këto tabela lexohen NË RRUGËN E AUTENTIKIMIT — para se të dihet
--  se cili është tenanti:
--
--    · kyçja me PIN vjen vetëm me userId; tenanti del nga vetë rreshti
--    · rifreskimi i token-it kërkohet vetëm me hash-in e tij
--    · kufizimi i përpjekjeve shkruhet edhe për kyçje të dështuara,
--      ku tenanti mund të mos ekzistojë fare
--
--  Nëse do t'i mbronim me RLS, do të duhej një mekanizëm anashkalimi
--  për autentikimin — dhe ai mekanizëm do të bëhej vetë vrima e radhës.
--
--  Mbrojtja e tyre mbetet në nivel aplikacioni:
--    · refresh_tokens kërkohet me hash 256-bit — i pahamendësueshëm
--    · users lexohet gjithmonë me tenantId ose me userId të nxjerrë
--      nga një token i nënshkruar
-- ---------------------------------------------------------------------

-- tenants ka `id`, jo `tenant_id` — politika është e ndryshme,
-- dhe krijimi i një tenanti të ri ndodh para se të ekzistojë konteksti.
ALTER TABLE tenants ENABLE ROW LEVEL SECURITY;
ALTER TABLE tenants FORCE ROW LEVEL SECURITY;

CREATE POLICY tenant_self ON tenants
    USING (id = current_tenant_id() OR current_tenant_id() IS NULL)
    WITH CHECK (true);

-- stock_levels ka tenant_id por çelës të përbërë — mbulohet nga blloku
-- më lart. Kontrolli i mëposhtëm konfirmon se asgjë s'u la jashtë.
DO $$
DECLARE
unprotected TEXT;
BEGIN
SELECT string_agg(c.relname, ', ')
INTO unprotected
FROM pg_class c
         JOIN pg_namespace n ON n.oid = c.relnamespace
         JOIN pg_attribute a ON a.attrelid = c.oid
WHERE n.nspname = 'public'
  AND c.relkind = 'r'
  AND a.attname = 'tenant_id'
  AND a.attnum > 0
  AND NOT a.attisdropped
  AND c.relname NOT IN ('users', 'refresh_tokens', 'login_attempts')
  AND NOT c.relrowsecurity;

IF unprotected IS NOT NULL THEN
        RAISE EXCEPTION 'Tabela pa RLS: %', unprotected;
END IF;
END $$;