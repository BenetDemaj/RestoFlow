package com.pulse.auth.service;

import com.pulse.auth.domain.RefreshToken;
import com.pulse.auth.repository.RefreshTokenRepository;
import com.pulse.shared.tenant.TenantContext;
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
import java.util.function.BooleanSupplier;

/**
 * Autentikimi.
 *
 * STRUKTURA E METODAVE: çdo rrjedhë ndahet në dy pjesë — një pa
 * @Transactional që gjen tenantin dhe vendos kontekstin, dhe një me
 * @Transactional që bën punën e vërtetë.
 *
 * Arsyeja: TenantAwareDataSource e lexon kontekstin kur MERR lidhjen,
 * dhe atë e merr Spring kur hap transaksionin. Nëse konteksti do të
 * vendosej brenda metodës transaksionale, SET-i do të kishte ndodhur
 * tashmë me vlerë boshe — dhe RLS do t'i bllokonte të gjitha leximet
 * në heshtje, duke lëshuar token pa role.
 */
@Service
public class AuthService {

    private final UserRepository users;
    private final UserRoleRepository userRoles;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder encoder;
    private final TokenService tokens;
    private final TenantLookup lookup;

    public AuthService(UserRepository users, UserRoleRepository userRoles,
                       RefreshTokenRepository refreshTokens,
                       PasswordEncoder encoder, TokenService tokens,
                       TenantLookup lookup) {
        this.users = users;
        this.userRoles = userRoles;
        this.refreshTokens = refreshTokens;
        this.encoder = encoder;
        this.tokens = tokens;
        this.lookup = lookup;
    }

    public record Tokens(String accessToken, String refreshToken,
                         UUID userId, String fullName, List<String> roles) { }

    // ---------------- Kyçja me fjalëkalim ----------------

    /**
     * Tenanti vjen nga kërkesa, prandaj konteksti vendoset te
     * controller-i para se të hyjë këtu.
     */
    @Transactional
    public Tokens loginWithPassword(UUID tenantId, String email, String password) {
        User user = users.findByTenantIdAndEmail(tenantId, email.trim().toLowerCase())
                // Mesazh i njëjtë për email që s'ekziston dhe fjalëkalim të
                // gabuar: ndryshe sulmuesi mëson cilat email-e janë të regjistruara.
                .orElseThrow(() -> new BadCredentialsException("Kredenciale të pasakta"));

        return authenticate(user, () -> user.matchesPassword(password, encoder));
    }

    // ---------------- Kyçja me PIN ----------------

    /**
     * Terminali dërgon vetëm userId — ekrani shfaq listën e stafit dhe
     * punonjësi prek emrin e vet. Kështu bëhet një krahasim BCrypt,
     * jo pesëdhjetë.
     *
     * PA @Transactional: gjen tenantin, vendos kontekstin, pastaj
     * thërret metodën transaksionale.
     */
    public Tokens loginWithPin(UUID userId, String pin) {
        TenantContext.set(lookup.byUserId(userId));
        return completePinLogin(userId, pin);
    }

    @Transactional
    public Tokens completePinLogin(UUID userId, String pin) {
        User user = users.findById(userId)
                .orElseThrow(() -> new BadCredentialsException("Kredenciale të pasakta"));

        return authenticate(user, () -> user.matchesPin(pin, encoder));
    }

    // ---------------- Rifreskimi ----------------

    public Tokens refresh(String rawToken) {
        String hash = TokenService.sha256(rawToken);
        TenantContext.set(lookup.byRefreshTokenHash(hash));
        return completeRefresh(hash);
    }

    /**
     * Rotacion: çdo përdorim lëshon një token të ri.
     *
     * Nëse rishfaqet një token tashmë i përdorur, dikush e ka kopjuar —
     * dhe atëherë bien të gjitha sesionet e atij përdoruesi, jo vetëm ai.
     */
    @Transactional
    public Tokens completeRefresh(String tokenHash) {
        RefreshToken stored = refreshTokens.findByTokenHash(tokenHash)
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

    // ---------------- Dalja ----------------

    public void logout(String rawToken) {
        String hash = TokenService.sha256(rawToken);
        try {
            TenantContext.set(lookup.byRefreshTokenHash(hash));
        } catch (BadCredentialsException e) {
            // Token i panjohur — dalja nuk duhet të japë gabim.
            return;
        }
        completeLogout(hash);
    }

    @Transactional
    public void completeLogout(String tokenHash) {
        refreshTokens.findByTokenHash(tokenHash)
                .ifPresent(rt -> {
                    rt.revoke("LOGOUT");
                    refreshTokens.save(rt);
                });
    }

    // ---------------- ndihmëse ----------------

    private Tokens authenticate(User user, BooleanSupplier check) {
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