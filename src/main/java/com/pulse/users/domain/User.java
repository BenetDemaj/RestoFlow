package com.pulse.users.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "users")
public class User {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "full_name", nullable = false, length = 200)
    private String fullName;

    @Column(length = 255)
    private String email;

    // Hash-i nuk del kurrë jashtë këtij objekti — s'ka getter fare.
    // Verifikimi ndodh brenda, me metodat matches* më poshtë.
    @Column(name = "password_hash", length = 255)
    private String passwordHash;

    @Column(name = "pin_hash", length = 255)
    private String pinHash;

    @Column(name = "hourly_rate", precision = 10, scale = 2)
    private BigDecimal hourlyRate;

    @Column(nullable = false, length = 20)
    private String status = "ACTIVE";

    @Column(name = "last_login_at")
    private OffsetDateTime lastLoginAt;

    @Column(name = "failed_attempts", nullable = false)
    private int failedAttempts;

    @Column(name = "locked_until")
    private OffsetDateTime lockedUntil;

    @Column(name = "pin_changed_at")
    private OffsetDateTime pinChangedAt;

    @Column(name = "password_changed_at")
    private OffsetDateTime passwordChangedAt;

    @Version
    @Column(nullable = false)
    private int version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected User() {
    }

    public User(Tenant tenant, String fullName, String email) {
        this.tenant = tenant;
        this.fullName = fullName;
        this.email = normalizeEmail(email);
    }

    private static String normalizeEmail(String email) {
        return (email == null || email.isBlank()) ? null : email.trim().toLowerCase();
    }

    public void setPasswordHash(String hash) {
        this.passwordHash = hash;
        this.passwordChangedAt = OffsetDateTime.now();
    }

    public void setPinHash(String hash) {
        this.pinHash = hash;
        this.pinChangedAt = OffsetDateTime.now();
    }

    public boolean matchesPassword(String raw, PasswordEncoder encoder) {
        return passwordHash != null && raw != null && encoder.matches(raw, passwordHash);
    }

    public boolean matchesPin(String raw, PasswordEncoder encoder) {
        return pinHash != null && raw != null && encoder.matches(raw, pinHash);
    }

    public boolean isLocked() {
        return lockedUntil != null && lockedUntil.isAfter(OffsetDateTime.now());
    }

    public boolean isActive() {
        return "ACTIVE".equals(status);
    }

    public void recordSuccessfulLogin() {
        this.lastLoginAt = OffsetDateTime.now();
        this.failedAttempts = 0;
        this.lockedUntil = null;
    }

    /**
     * Bllokimi rritet me çdo dështim: 5 përpjekje → 15 minuta.
     * Kjo, jo kostoja e hash-it, është mbrojtja kryesore e PIN-it
     * katërshifror, që ka vetëm 10 000 kombinime.
     */
    public void recordFailedLogin() {
        this.failedAttempts++;
        if (this.failedAttempts >= 5) {
            this.lockedUntil = OffsetDateTime.now().plusMinutes(15);
        }
    }

    public UUID getId() { return id; }
    public Tenant getTenant() { return tenant; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public BigDecimal getHourlyRate() { return hourlyRate; }
    public String getStatus() { return status; }
    public boolean hasPassword() { return passwordHash != null; }
    public boolean hasPin() { return pinHash != null; }
    public OffsetDateTime getLastLoginAt() { return lastLoginAt; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}