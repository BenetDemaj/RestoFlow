package com.pulse.auth.service;

import com.pulse.auth.config.JwtProperties;
import com.pulse.auth.domain.RefreshToken;
import com.pulse.auth.repository.RefreshTokenRepository;
import com.pulse.users.domain.User;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
public class TokenService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int REFRESH_DAYS = 30;

    private final JwtEncoder encoder;
    private final JwtProperties properties;
    private final RefreshTokenRepository refreshTokens;

    public TokenService(JwtEncoder encoder, JwtProperties properties,
                        RefreshTokenRepository refreshTokens) {
        this.encoder = encoder;
        this.properties = properties;
        this.refreshTokens = refreshTokens;
    }

    /**
     * Access token: i nënshkruar, jetëshkurtër, i pandryshueshëm.
     * tenantId hyn si claim — prej këtu e tutje, çdo kërkesë e mban
     * tenantin brenda vetes dhe klienti nuk mund ta shpikë.
     */
    public String issueAccessToken(User user, List<String> roles, List<UUID> locationIds) {
        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .issuedAt(now)
                .expiresAt(now.plus(properties.accessTokenMinutes(), ChronoUnit.MINUTES))
                .subject(user.getId().toString())
                .claim("tenant", user.getTenant().getId().toString())
                .claim("name", user.getFullName())
                .claim("roles", roles)
                .claim("locations", locationIds.stream().map(UUID::toString).toList())
                .build();

        return encoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
    }

    /** Kthen token-in e papërpunuar; në databazë ruhet vetëm hash-i. */
    public String issueRefreshToken(User user) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        refreshTokens.save(new RefreshToken(
                user.getTenant(), user, sha256(raw),
                OffsetDateTime.now().plusDays(REFRESH_DAYS)));

        return raw;
    }

    /**
     * SHA-256, jo BCrypt — me qëllim.
     *
     * BCrypt përdor kripë të rastësishme, pra i njëjti token jep hash
     * të ndryshëm çdo herë dhe kërkimi në databazë bëhet i pamundur.
     * Këtu s'ka nevojë për ngadalësim: token-i është 256 bit rastësi
     * e pastër, jo fjalëkalim që dikush mund ta hamendësojë.
     */
    public static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return Base64.getEncoder().encodeToString(
                    digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 mungon", e);
        }
    }
}