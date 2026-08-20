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
    private final LoginAttemptRecorder attempts;
    private final LockoutRecorder lockout;
    private final PasswordEncoder encoder;
    private final TokenService tokens;
    private final TenantLookup lookup;

    public AuthService(UserRepository users, UserRoleRepository userRoles,
                       RefreshTokenRepository refreshTokens,
                       LoginAttemptRecorder attempts, LockoutRecorder lockout,
                       PasswordEncoder encoder, TokenService tokens,
                       TenantLookup lookup) {
        this.users = users;
        this.userRoles = userRoles;
        this.refreshTokens = refreshTokens;
        this.attempts = attempts;
        this.lockout = lockout;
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
    public Tokens loginWithPassword(UUID tenantId, String email, String password,
                                    String ipAddress) {
        String normalizedEmail = email.trim().toLowerCase();
        User user = users.findByTenantIdAndEmail(tenantId, normalizedEmail).orElse(null);

        if (user == null) {
            // S'ka user për ta lidhur — regjistrohet vetëm ajo që dihet:
            // tenanti i pretenduar dhe emaili i provuar.
            attempts.record(tenantId, null, normalizedEmail, "PASSWORD", false, ipAddress);
            // Mesazh i njëjtë për email që s'ekziston dhe fjalëkalim të
            // gabuar: ndryshe sulmuesi mëson cilat email-e janë të regjistruara.
            throw new BadCredentialsException("Kredenciale të pasakta");
        }

        return authenticate(user, () -> user.matchesPassword(password, encoder),
                "PASSWORD", ipAddress);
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
    public Tokens loginWithPin(UUID userId, String pin, String ipAddress) {
        UUID tenantId;
        try {
            tenantId = lookup.byUserId(userId);
        } catch (BadCredentialsException e) {
            // userId s'ekziston fare — s'ka tenant për ta vendosur si
            // kontekst, por përpjekja regjistrohet gjithsesi.
            attempts.record(null, userId, null, "PIN", false, ipAddress);
            throw e;
        }
        TenantContext.set(tenantId);
        return completePinLogin(userId, pin, ipAddress);
    }

    @Transactional
    public Tokens completePinLogin(UUID userId, String pin, String ipAddress) {
        User user = users.findById(userId)
                .orElseThrow(() -> new BadCredentialsException("Kredenciale të pasakta"));

        return authenticate(user, () -> user.matchesPin(pin, encoder), "PIN", ipAddress);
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

    private Tokens authenticate(User user, BooleanSupplier check, String method,
                                String ipAddress) {
        if (!user.isActive()) {
            recordAttempt(user, method, false, ipAddress);
            throw new BadCredentialsException("Kredenciale të pasakta");
        }
        if (user.isLocked()) {
            recordAttempt(user, method, false, ipAddress);
            throw new LockedException("Llogaria është e bllokuar përkohësisht");
        }

        if (!check.getAsBoolean()) {
            // REQUIRES_NEW: shih LockoutRecorder — përndryshe numëruesi
            // do të zhdukej me rollback-un e po atij BadCredentialsException.
            lockout.recordFailure(user.getId());
            recordAttempt(user, method, false, ipAddress);
            throw new BadCredentialsException("Kredenciale të pasakta");
        }

        user.recordSuccessfulLogin();
        users.save(user);

        // Regjistrohet PAS buildTokens(), jo para: rreshti i suksesit
        // shkruhet me transaksion të vetin (REQUIRES_NEW) dhe do të
        // ngelte i tillë edhe nëse lëshimi i token-ave dështon më pas —
        // duke thënë "kyçje e suksesshme" për një kyçje që në fakt
        // s'përfundoi.
        Tokens issued = buildTokens(user);
        recordAttempt(user, method, true, ipAddress);
        return issued;
    }

    private void recordAttempt(User user, String method, boolean success, String ipAddress) {
        attempts.record(user.getTenant().getId(), user.getId(), user.getEmail(),
                method, success, ipAddress);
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