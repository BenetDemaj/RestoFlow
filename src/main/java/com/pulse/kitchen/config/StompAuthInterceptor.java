package com.pulse.kitchen.config;

import com.pulse.shared.tenant.TenantContext;
import com.pulse.tenants.repository.LocationRepository;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Autentikimi dhe autorizimi i WebSocket-it.
 *
 * Handshake-i HTTP mbetet i hapur me qëllim — browser-at nuk dërgojnë
 * dot header-a të personalizuar gjatë tij. Prandaj verifikimi ndodh
 * te korniza STOMP CONNECT, ku klienti e dërgon token-in vetë.
 *
 * Dy kontrolle, jo një:
 *
 *   CONNECT   — token-i verifikohet; pa të, lidhja refuzohet
 *   SUBSCRIBE — destinacioni kontrollohet kundrejt tenantit
 *
 * I dyti është ai që ka rëndësi vërtet. Pa të, një përdorues me token
 * plotësisht të vlefshëm mund të abonohej te /topic/kitchen/{id-i-huaj}
 * dhe të lexonte porositë e një restoranti tjetër në kohë reale.
 */
@Component
public class StompAuthInterceptor implements ChannelInterceptor {

    private static final String KITCHEN_PREFIX = "/topic/kitchen/";

    private final JwtDecoder jwtDecoder;
    private final LocationRepository locations;

    public StompAuthInterceptor(JwtDecoder jwtDecoder, LocationRepository locations) {
        this.jwtDecoder = jwtDecoder;
        this.locations = locations;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        switch (accessor.getCommand()) {
            case CONNECT -> authenticate(accessor);
            case SUBSCRIBE -> authorize(accessor);
            default -> { }
        }

        return message;
    }

    /** Verifikon token-in dhe e lidh identitetin me sesionin. */
    private void authenticate(StompHeaderAccessor accessor) {
        String header = accessor.getFirstNativeHeader("Authorization");

        if (header == null || !header.startsWith("Bearer ")) {
            throw new AccessDeniedException("Mungon token-i");
        }

        try {
            Jwt jwt = jwtDecoder.decode(header.substring(7));

            List<String> roles = jwt.getClaimAsStringList("roles");
            List<SimpleGrantedAuthority> authorities = roles == null
                    ? List.of()
                    : roles.stream().map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList();

            Authentication auth = new UsernamePasswordAuthenticationToken(
                    jwt, null, authorities);

            // Ruhet te sesioni: SUBSCRIBE-t e mëvonshme e lexojnë prej këtu,
            // sepse ato nuk e dërgojnë më token-in.
            accessor.setUser(auth);

        } catch (JwtException e) {
            throw new AccessDeniedException("Token i pavlefshëm");
        }
    }

    /**
     * Kontrollon se destinacioni i takon tenantit të përdoruesit.
     *
     * Kërkohet një lexim databaze sepse claim-i `locations` është bosh
     * për pronarët — ata kanë akses te të gjitha lokacionet e tenantit
     * të vet, dhe cilat janë ato e di vetëm databaza.
     */
    private void authorize(StompHeaderAccessor accessor) {
        String destination = accessor.getDestination();

        if (destination == null || !destination.startsWith(KITCHEN_PREFIX)) {
            throw new AccessDeniedException("Destinacion i palejuar");
        }

        Authentication auth = (Authentication) accessor.getUser();
        if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
            throw new AccessDeniedException("Sesion i paautentikuar");
        }

        UUID tenantId = UUID.fromString(jwt.getClaimAsString("tenant"));
        UUID locationId = parseLocation(destination);

        // Nëse token-i cakton lokacione, kufizohu në to.
        List<String> allowed = jwt.getClaimAsStringList("locations");
        if (allowed != null && !allowed.isEmpty()
                && !allowed.contains(locationId.toString())) {
            throw new AccessDeniedException("Nuk keni qasje te ky lokacion");
        }

        // Lokacionet janë nën RLS — leximi kërkon kontekst.
        boolean exists = TenantContext.runAs(tenantId, () ->
                locations.findByIdAndTenantId(locationId, tenantId).isPresent());

        if (!exists) {
            throw new AccessDeniedException("Nuk keni qasje te ky lokacion");
        }
    }

    private UUID parseLocation(String destination) {
        try {
            return UUID.fromString(destination.substring(KITCHEN_PREFIX.length()));
        } catch (IllegalArgumentException e) {
            throw new AccessDeniedException("Destinacion i pavlefshëm");
        }
    }

    /** Përjashtim i thjeshtë — STOMP e kthen si kornizë ERROR te klienti. */
    static class AccessDeniedException extends RuntimeException {
        AccessDeniedException(String message) {
            super(message);
        }
    }
}