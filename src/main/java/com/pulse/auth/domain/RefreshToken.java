package com.pulse.auth.domain;

import com.pulse.tenants.domain.Tenant;
import com.pulse.users.domain.User;
import jakarta.persistence.*;
import org.hibernate.annotations.UuidGenerator;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "token_hash", nullable = false, length = 255)
    private String tokenHash;

    @Column(name = "issued_at", nullable = false)
    private OffsetDateTime issuedAt = OffsetDateTime.now();

    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt;

    @Column(name = "revoked_at")
    private OffsetDateTime revokedAt;

    @Column(name = "revoked_reason", length = 60)
    private String revokedReason;

    @Column(name = "replaced_by")
    private UUID replacedBy;

    protected RefreshToken() {
    }

    public RefreshToken(Tenant tenant, User user, String tokenHash, OffsetDateTime expiresAt) {
        this.tenant = tenant;
        this.user = user;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    public boolean isUsable() {
        return revokedAt == null && expiresAt.isAfter(OffsetDateTime.now());
    }

    public void revoke(String reason) {
        this.revokedAt = OffsetDateTime.now();
        this.revokedReason = reason;
    }

    public void replaceWith(UUID newTokenId) {
        revoke("ROTATED");
        this.replacedBy = newTokenId;
    }

    public UUID getId() { return id; }
    public User getUser() { return user; }
    public Tenant getTenant() { return tenant; }
    public boolean isRevoked() { return revokedAt != null; }
}