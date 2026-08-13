-- =====================================================================
--  V4 — Rolet e sistemit dhe indekset e stafit
-- =====================================================================

-- Kodi unik vetëm mes roleve të sistemit; një tenant mund të krijojë
-- rolin e vet me të njëjtin kod pa u përplasur.
CREATE UNIQUE INDEX ux_roles_system_code
    ON roles (code) WHERE tenant_id IS NULL;

CREATE UNIQUE INDEX ux_roles_tenant_code
    ON roles (tenant_id, code) WHERE tenant_id IS NOT NULL;

INSERT INTO roles (id, tenant_id, code, name, permissions)
VALUES ('00000000-0000-7000-8000-000000000001', NULL, 'OWNER', 'Pronar', '[]'),
       ('00000000-0000-7000-8000-000000000002', NULL, 'MANAGER', 'Menaxher', '[]'),
       ('00000000-0000-7000-8000-000000000003', NULL, 'CASHIER', 'Arkëtar', '[]'),
       ('00000000-0000-7000-8000-000000000004', NULL, 'WAITER', 'Kamarier', '[]'),
       ('00000000-0000-7000-8000-000000000005', NULL, 'KITCHEN', 'Kuzhinier', '[]');

-- I njëjti rol nuk i jepet dy herë të njëjtit përdorues për të njëjtin
-- lokacion. COALESCE sepse location_id NULL do të thotë "të gjitha".
CREATE UNIQUE INDEX ux_user_role_location
    ON user_roles (user_id, role_id,
                   COALESCE(location_id, '00000000-0000-0000-0000-000000000000'::uuid));

-- Lista e stafit në backoffice. Indeksi ekzistues ux_users_tenant_email
-- nuk e mbulon: është i pjesshëm, dhe kamarierët hyjnë me PIN pa email.
CREATE INDEX ix_users_tenant ON users (tenant_id) WHERE status = 'ACTIVE';

-- Për marrjen e roleve të gjithë stafit me një query të vetme.
CREATE INDEX ix_user_roles_tenant ON user_roles (tenant_id);