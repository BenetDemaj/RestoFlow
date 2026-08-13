package com.pulse.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;

@ConfigurationProperties(prefix = "pulse.jwt")
public record JwtProperties(
        Resource privateKey,
        Resource publicKey,
        long accessTokenMinutes,
        String issuer
) { }