package com.pulse.shared.tenant;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Mbush TenantContext nga token-i, pas verifikimit të tij.
 *
 * Renditja ka rëndësi: ky filtër duhet të vijë PAS atij të Spring
 * Security, përndryshe SecurityContextHolder do të ishte ende bosh.
 * Ordered.LOWEST_PRECEDENCE e siguron këtë.
 *
 * Pastrimi në finally është i detyrueshëm: fillat ripërdoren, dhe një
 * kontekst i mbetur do të rridhte te kërkesa e radhës.
 */
@Component
@Order(Integer.MAX_VALUE)
public class TenantFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain)
            throws ServletException, IOException {
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();

            if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
                String tenant = jwt.getClaimAsString("tenant");
                if (tenant != null) {
                    TenantContext.set(UUID.fromString(tenant));
                }
            }

            chain.doFilter(request, response);

        } finally {
            TenantContext.clear();
        }
    }
}