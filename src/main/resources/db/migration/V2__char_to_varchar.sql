-- =====================================================================
--  V2 — Korrigjim i tipeve: CHAR → VARCHAR
-- =====================================================================
--  Arsyeja: CHAR(n) në PostgreSQL ruhet si `bpchar` dhe mbush me
--  hapësira deri në gjatësinë fikse. Hibernate e mapon një `String`
--  të Java-s në `varchar`, prandaj validimi i skemës dështon me:
--
--      wrong column type encountered in column [country_code]
--      found [bpchar (Types#CHAR)], but expecting [varchar(2)]
--
--  Në PostgreSQL, CHAR(n) nuk ka asnjë përparësi performance ndaj
--  VARCHAR(n) — dokumentacioni zyrtar e këshillon të shmanget.
--  Prandaj rregullojmë databazën, jo entitetin.
-- =====================================================================

ALTER TABLE tenants
ALTER COLUMN country_code TYPE VARCHAR(2);

ALTER TABLE tenants
ALTER COLUMN currency_code TYPE VARCHAR(3);