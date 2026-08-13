package com.pulse.auth.repository;

import com.pulse.auth.domain.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /**
     * Përdoret kur zbulohet ripërdorim token-i: bie i gjithë sesioni.
     */
    @Modifying
    @Query("""
            update RefreshToken rt
               set rt.revokedAt = :now, rt.revokedReason = 'THEFT'
             where rt.user.id = :userId and rt.revokedAt is null
            """)
    int revokeAllForUser(@Param("userId") UUID userId,
                         @Param("now") OffsetDateTime now);
}