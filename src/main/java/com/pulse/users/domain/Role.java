package com.pulse.users.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "roles")
public class Role {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    // NULL = rol sistemi. Nuk mapohet si @ManyToOne sepse rolet e
    // sistemit nuk i takojnë asnjë tenanti.
    @Column(name = "tenant_id")
    private UUID tenantId;

    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    protected Role() {
    }

    /**
     * Rolet e sistemit i fut migrimi V4. Ky konstruktor ekziston që
     * testet të mund t'i rikrijojnë kur pastrimi i tabelave i ka fshirë —
     * një test nuk duhet të varet nga gjendja e mëparshme e databazës.
     */
    public Role(UUID id, UUID tenantId, String code, String name) {
        this.id = id;
        this.tenantId = tenantId;
        this.code = code;
        this.name = name;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public boolean isSystemRole() { return tenantId == null; }
}