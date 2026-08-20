package com.pulse;

import com.pulse.shared.tenant.TenantContext;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;

/**
 * Baza e testeve të integrimit.
 *
 * Përdor një databazë të veçantë (pulse_test) mbi Postgres-in lokal,
 * jo H2: gjysma e logjikës sonë jeton në databazë — ON CONFLICT te
 * zbritja e stokut, indekset e pjesshme, jsonb te outbox, BOOL_AND
 * te raportet. H2 nuk i mbështet, pra testet do të kalonin mbi një
 * databazë që s'i ngjan prodhimit.
 *
 * Testcontainers do të ishte më i pastër (izolim i plotë, pa varësi
 * nga makina), por Docker Desktop 29.x nuk komunikon ende me
 * Testcontainers 1.21. Kalimi atje më vonë kërkon vetëm këtë skedar.
 */
@SpringBootTest
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {

    @Autowired
    private DataSource dataSource;

    /**
     * Pastrim para çdo testi.
     *
     * TRUNCATE ... CASCADE në vend të DELETE: shumë më i shpejtë dhe
     * i rivendos sekuencat. Migrimet nuk ri-ekzekutohen — skema mbetet,
     * vetëm të dhënat pastrohen.
     *
     * Dy tabela përjashtohen nga LISTA e TRUNCATE:
     *   flyway_schema_history — fshirja e saj do ta detyronte Flyway
     *       t'i riaplikonte të gjitha migrimet për çdo test
     *   roles — rolet e sistemit janë të dhëna referencë nga migrimi
     *       V4, jo të dhëna testi
     *
     * Përjashtimi i roles nga lista NUK MJAFTON: roles.tenant_id ka
     * FK te tenants, dhe tenants ËSHTË në listë. CASCADE e Postgres-it
     * ndjek FK-të drejt tabelave që i referojnë ato të TRUNCATE-uara —
     * pra truncat-imi i tenants zbraz roles gjithsesi, sado që emri i
     * saj s'shfaqet në komandë. Prandaj rolet e sistemit (tenant_id
     * IS NULL) ruhen përpara dhe rikthehen menjëherë pas.
     *
     * Rikthimi kërkon çaktivizim të përkohshëm të RLS: FORCE ROW LEVEL
     * SECURITY (V14) e bllokon çdo INSERT me tenant_id NULL, madje
     * edhe pronarin e tabelës — me qëllim, që askush veç migrimeve të
     * mos krijojë role sistemi nga aplikacioni (V15). Këtu është
     * restaurim i gjendjes origjinale, jo krijim i ri, prandaj
     * anashkalimi është i drejtë brenda po atij transaksioni.
     *
     * Konteksti i tenantit pastrohet i pari: TRUNCATE është DDL dhe
     * nuk preket nga RLS, por një kontekst i mbetur nga testi i
     * mëparshëm do të rridhte te ky.
     */
    @BeforeEach
    void cleanDatabase() throws Exception {
        TenantContext.clear();

        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {

            statement.execute("""
                DO $$
                DECLARE
                    tables TEXT;
                BEGIN
                    DROP TABLE IF EXISTS _system_roles_backup;
                    CREATE TEMP TABLE _system_roles_backup AS
                        SELECT * FROM roles WHERE tenant_id IS NULL;

                    SELECT string_agg(quote_ident(tablename), ', ')
                    INTO tables
                    FROM pg_tables
                    WHERE schemaname = 'public'
                      AND tablename NOT IN ('flyway_schema_history', 'roles');

                    IF tables IS NOT NULL THEN
                        EXECUTE 'TRUNCATE TABLE ' || tables || ' RESTART IDENTITY CASCADE';
                    END IF;

                    ALTER TABLE roles DISABLE ROW LEVEL SECURITY;
                    DELETE FROM roles;
                    INSERT INTO roles SELECT * FROM _system_roles_backup;
                    ALTER TABLE roles ENABLE ROW LEVEL SECURITY;
                    ALTER TABLE roles FORCE ROW LEVEL SECURITY;

                    DROP TABLE _system_roles_backup;
                END $$;
                """);
        }
    }
}