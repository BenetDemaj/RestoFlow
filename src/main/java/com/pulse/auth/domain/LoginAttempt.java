package com.pulse.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Një rresht për çdo përpjekje kyçjeje, e suksesshme ose jo.
 *
 * PA lidhje JPA me Tenant/User me qëllim — shih V18__login_attempts.sql.
 * Përpjekjet kundër llogarive që s'ekzistojnë duhet të mbeten të
 * regjistrueshme, jo të bllokuara nga një kufizim referencial.
 */
@Entity
@Table(name = "login_attempts")
public class LoginAttempt {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tenant_id")
    private UUID tenantId;

    @Column(name = "user_id")
    private UUID userId;

    @Column(length = 255)
    private String email;

    @Column(length = 20, nullable = false)
    private String method;

    @Column(nullable = false)
    private boolean success;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "attempted_at", nullable = false)
    private OffsetDateTime attemptedAt = OffsetDateTime.now();

    protected LoginAttempt() {
    }

    public LoginAttempt(UUID tenantId, UUID userId, String email, String method,
                        boolean success, String ipAddress) {
        this.tenantId = tenantId;
        this.userId = userId;
        this.email = email;
        this.method = method;
        this.success = success;
        this.ipAddress = ipAddress;
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public UUID getUserId() { return userId; }
    public String getEmail() { return email; }
    public String getMethod() { return method; }
    public boolean isSuccess() { return success; }
    public String getIpAddress() { return ipAddress; }
    public OffsetDateTime getAttemptedAt() { return attemptedAt; }
}
