package com.pulse.auth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                // CSRF nuk vlen për një API pa cookies: token-i shkon në
                // header, pra browser-i nuk e dërgon automatikisht.
                .csrf(csrf -> csrf.disable())

                // Pa sesione në server — gjithçka është në token.
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/**").permitAll()

                        // PËRKOHËSISHT: krijimi i tenantit duhet të bëhet nga
                        // platforma, jo publikisht. Mbyllet para prodhimit.
                        .requestMatchers(HttpMethod.POST, "/api/v1/tenants").permitAll()

                        // Handshake-u i hapur me qëllim: browser-at s'dërgojnë
                        // dot header-a gjatë tij. Token-i verifikohet te
                        // korniza STOMP CONNECT, nga StompAuthInterceptor.
                        .requestMatchers("/ws/**").permitAll()

                        // Faqe prove — hiqet para prodhimit.
                        .requestMatchers("/kds.html", "/favicon.ico").permitAll()

                        .requestMatchers("/actuator/health").permitAll()

                        // Prometheus e lexon këtë çdo 15 sekonda. Në prodhim
                        // kufizohet me rrjet ose me API key — jo publik.
                        .requestMatchers("/actuator/prometheus").permitAll()

                        .anyRequest().authenticated()
                )

                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(converter()))
                );

        return http.build();
    }

    /** Lexon rolet nga claim-i "roles" dhe u vë prefiksin ROLE_. */
    private JwtAuthenticationConverter converter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("roles");
        authorities.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }
}