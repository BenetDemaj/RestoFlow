-- =====================================================================
--  V18 — login_attempts: regjistri i vërtetë i çdo përpjekjeje kyçjeje
-- =====================================================================
--  V14 e përjashtoi këtë tabelë nga RLS, duke supozuar se ekzistonte
--  tashmë. Në fakt s'u krijua kurrë — bllokimi mbetej vetëm numërues
--  mbi users (failed_attempts, locked_until, shih V4), i mjaftueshëm
--  për të ndalur brute-force mbi një llogari ekzistuese, por i verbër
--  ndaj çdo gjëje tjetër: sa herë provohet një email që s'ekziston
--  fare, nga cila IP, apo në cilën orë të ditës — pikërisht ajo që
--  duhet për të dalluar një punonjës që harron fjalëkalimin nga një
--  sulm i shpërndarë.
--
--  tenant_id dhe user_id JANË PA FOREIGN KEY, me qëllim: një regjistër
--  sigurie duhet ta kapë edhe përpjekjen kundër një llogarie që s'ka
--  ekzistuar kurrë. Një FK do ta bënte këtë të pamundur — ose do të
--  kërkonte një rresht "UNKNOWN" artificial vetëm për ta anashkaluar.
--
--  Jashtë RLS-së për të njëjtën arsye si users dhe refresh_tokens:
--  shkruhet PARA se tenanti të dihet me siguri.
-- =====================================================================

CREATE TABLE login_attempts
(
    id           UUID PRIMARY KEY,
    tenant_id    UUID,
    user_id      UUID,
    email        VARCHAR(255),
    method       VARCHAR(20)  NOT NULL,
    success      BOOLEAN      NOT NULL,
    ip_address   VARCHAR(45),
    attempted_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Kufizimi i normës dhe raportet lexojnë gjithmonë sipas kohës më të re.
CREATE INDEX ix_login_attempts_tenant ON login_attempts (tenant_id, attempted_at DESC);
CREATE INDEX ix_login_attempts_user ON login_attempts (user_id, attempted_at DESC);
CREATE INDEX ix_login_attempts_email ON login_attempts (email, attempted_at DESC);
