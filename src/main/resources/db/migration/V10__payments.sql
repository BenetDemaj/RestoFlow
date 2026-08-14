-- =====================================================================
--  V10 — Pagesat, sesionet e arkës, kthimet
-- =====================================================================
--  Tri parime që drejtojnë këtë modul:
--
--  1. Një porosi mund të ketë SHUMË pagesa. Klienti paguan gjysmën me
--     kartë, gjysmën me para në dorë; ose tre shokë ndajnë faturën.
--     Prandaj pagesa është tabelë e vet, jo kolona te orders.
--
--  2. Bakshishi NUK mbulon faturën. Nëse totali është 25 dhe klienti
--     paguan 30 me 5 bakshish, porosia mbetet e pambuluar nëse i
--     mbledhim bashkë. Prandaj amount dhe tip_amount janë të ndara.
--
--  3. Kthimi është rresht i ri, jo fshirje. Regjistri financiar nuk
--     ndryshohet kurrë retroaktivisht — i njëjti parim si stoku.
-- =====================================================================

-- Sesioni i arkës: hapja dhe mbyllja e sirtarit për një ndërrim.
CREATE TABLE cash_sessions (
                               id              UUID PRIMARY KEY,
                               tenant_id       UUID          NOT NULL REFERENCES tenants(id),
                               location_id     UUID          NOT NULL REFERENCES locations(id),
                               opened_by       UUID          NOT NULL REFERENCES users(id),
                               opened_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
                               opening_float   NUMERIC(12,2) NOT NULL DEFAULT 0,
                               closed_by       UUID          REFERENCES users(id),
                               closed_at       TIMESTAMPTZ,
    -- Sa duhet të ketë sipas sistemit
                               expected_amount NUMERIC(12,2),
    -- Sa u numërua realisht
                               counted_amount  NUMERIC(12,2),
    -- Diferenca. Kjo kolonë është kontrolli kryesor kundër vjedhjes.
                               variance        NUMERIC(12,2),
                               note            TEXT,
                               status          VARCHAR(20)   NOT NULL DEFAULT 'OPEN',
                               version         INT           NOT NULL DEFAULT 0,
                               created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
                               CONSTRAINT ck_cash_status CHECK (status IN ('OPEN','CLOSED'))
);

-- Vetëm një sesion i hapur për lokacion.
CREATE UNIQUE INDEX ux_cash_session_open ON cash_sessions (location_id)
    WHERE status = 'OPEN';

CREATE TABLE payments (
                          id                UUID PRIMARY KEY,
                          tenant_id         UUID          NOT NULL REFERENCES tenants(id),
                          location_id       UUID          NOT NULL REFERENCES locations(id),
                          order_id          UUID          NOT NULL REFERENCES orders(id),
                          cash_session_id   UUID          REFERENCES cash_sessions(id),
                          method            VARCHAR(20)   NOT NULL,
                          amount            NUMERIC(12,2) NOT NULL,
                          tip_amount        NUMERIC(12,2) NOT NULL DEFAULT 0,
                          status            VARCHAR(20)   NOT NULL DEFAULT 'CAPTURED',
                          provider          VARCHAR(40),
                          provider_txn_id   VARCHAR(120),
    -- KURRË numri i plotë i kartës. Vetëm katër shifrat e fundit,
    -- që klienti ta njohë faturën e vet. Kjo është kërkesë ligjore.
                          card_last4        VARCHAR(4),
                          card_brand        VARCHAR(20),
    -- Mbron nga tarifimi i dyfishtë kur terminali ritenton.
                          idempotency_key   VARCHAR(80),
                          processed_by      UUID          REFERENCES users(id),
                          note              TEXT,
                          version           INT           NOT NULL DEFAULT 0,
                          created_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),
                          updated_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),
                          CONSTRAINT uq_payment_idem UNIQUE (tenant_id, idempotency_key),
                          CONSTRAINT ck_payment_method CHECK (method IN
                                                              ('CASH','CARD','VOUCHER','GIFT_CARD','LOYALTY','ONLINE','EXTERNAL','OTHER')),
                          CONSTRAINT ck_payment_status CHECK (status IN
                                                              ('PENDING','CAPTURED','FAILED','REFUNDED','VOIDED')),
                          CONSTRAINT ck_payment_amount CHECK (amount > 0),
                          CONSTRAINT ck_payment_tip CHECK (tip_amount >= 0)
);

CREATE INDEX ix_payments_order ON payments (order_id);
CREATE INDEX ix_payments_session ON payments (cash_session_id);
-- Raportet ditore: sa u arkëtua me kartë, sa me para në dorë.
CREATE INDEX ix_payments_reporting ON payments (location_id, created_at DESC)
    WHERE status = 'CAPTURED';

CREATE TABLE payment_refunds (
                                 id              UUID PRIMARY KEY,
                                 tenant_id       UUID          NOT NULL REFERENCES tenants(id),
                                 payment_id      UUID          NOT NULL REFERENCES payments(id),
                                 amount          NUMERIC(12,2) NOT NULL,
                                 reason          TEXT,
                                 provider_txn_id VARCHAR(120),
                                 created_by      UUID          REFERENCES users(id),
                                 created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
                                 CONSTRAINT ck_refund_amount CHECK (amount > 0)
);
CREATE INDEX ix_refunds_payment ON payment_refunds (payment_id);

-- Sa është paguar deri tani për një porosi. Kolonë e derivuar, e
-- përditësuar në të njëjtin transaksion me pagesën — që monitori i
-- sallës të mos e llogarisë nga e para për çdo tavolinë.
ALTER TABLE orders
    ADD COLUMN paid_total NUMERIC(12,2) NOT NULL DEFAULT 0;