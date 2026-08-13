package com.pulse.auth.service;

import com.pulse.auth.domain.RefreshToken;
import com.pulse.auth.repository.RefreshTokenRepository;
import com.pulse.users.domain.User;
import com.pulse.users.domain.UserRole;
import com.pulse.users.repository.UserRepository;
import com.pulse.users.repository.UserRoleRepository;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository users;
    private final UserRoleRepository userRoles;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder encoder;
    private final TokenService tokens;

    public AuthService(UserRepository users, UserRoleRepository userRoles,
                       RefreshTokenRepository refreshTokens,
                       PasswordEncoder encoder, TokenService tokens) {
        this.users = users;
        this.userRoles = userRoles;
        this.refreshTokens = refreshTokens;
        this.encoder = encoder;
        this.tokens = tokens;
    }

    public record Tokens(String accessToken, String refreshToken,
                         UUID userId, String fullName, List<String> roles) { }

    @Transactional
    public Tokens loginWithPassword(UUID tenantId, String email, String password) {
        User user = users.findByTenantIdAndEmail(tenantId, email.trim().toLowerCase())
                // Mesazh i njëjtë për email që s'ekziston dhe fjalëkalim të gabuar:
                // ndryshe sulmuesi mëson cilat email-e janë të regjistruara.
                .orElseThrow(() -> new BadCredentialsException("Kredenciale të pasakta"));

        return authenticate(user, () -> user.matchesPassword(password, encoder));
    }

    @Transactional
    public Tokens loginWithPin(UUID userId, String pin) {
        User user = users.findById(userId)
                .orElseThrow(() -> new BadCredentialsException("Kredenciale të pasakta"));

        return authenticate(user, () -> user.matchesPin(pin, encoder));
    }

    private Tokens authenticate(User user, java.util.function.BooleanSupplier check) {
        if (!user.isActive()) {
            throw new BadCredentialsException("Kredenciale të pasakta");
        }
        if (user.isLocked()) {
            throw new LockedException("Llogaria është e bllokuar përkohësisht");
        }

        if (!check.getAsBoolean()) {
            user.recordFailedLogin();
            users.save(user);
            throw new BadCredentialsException("Kredenciale të pasakta");
        }

        user.recordSuccessfulLogin();
        users.save(user);

        return buildTokens(user);
    }

    /**
     * Rotacion: çdo përdorim i refresh token-it lëshon një të ri.
     * Nëse rishfaqet një token tashmë i përdorur, dikush e ka kopjuar —
     * dhe atëherë bien të gjitha sesionet e atij përdoruesi.
     */
    @Transactional
    public Tokens refresh(String rawToken) {
        RefreshToken stored = refreshTokens.findByTokenHash(TokenService.sha256(rawToken))
                .orElseThrow(() -> new BadCredentialsException("Token i pavlefshëm"));

        if (stored.isRevoked()) {
            refreshTokens.revokeAllForUser(stored.getUser().getId(), OffsetDateTime.now());
            throw new BadCredentialsException("Token i ripërdorur — sesionet u anuluan");
        }
        if (!stored.isUsable()) {
            throw new BadCredentialsException("Token i skaduar");
        }

        User user = stored.getUser();
        Tokens fresh = buildTokens(user);

        RefreshToken newest = refreshTokens.findByTokenHash(
                TokenService.sha256(fresh.refreshToken())).orElseThrow();
        stored.replaceWith(newest.getId());
        refreshTokens.save(stored);

        return fresh;
    }

    @Transactional
    public void logout(String rawToken) {
        refreshTokens.findByTokenHash(TokenService.sha256(rawToken))
                .ifPresent(rt -> {
                    rt.revoke("LOGOUT");
                    refreshTokens.save(rt);
                });
    }

    private Tokens buildTokens(User user) {
        List<UserRole> assignments = userRoles.findByUserId(user.getId());

        List<String> roles = assignments.stream()
                .map(ur -> ur.getRole().getCode())
                .distinct()
                .toList();

        List<UUID> locationIds = assignments.stream()
                .map(UserRole::getLocation)
                .filter(Objects::nonNull)
                .map(l -> l.getId())
                .distinct()
                .toList();

        return new Tokens(
                tokens.issueAccessToken(user, roles, locationIds),
                tokens.issueRefreshToken(user),
                user.getId(),
                user.getFullName(),
                roles
        );
    }
}