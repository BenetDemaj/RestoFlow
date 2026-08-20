package com.pulse.auth.service;

import com.pulse.auth.domain.LoginAttempt;
import com.pulse.auth.repository.LoginAttemptRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Ekziston si shërbim i veçantë për të njëjtën arsye si TenantLookup:
 * REQUIRES_NEW nëpër vetë-thirrje brenda AuthService do të injorohej,
 * sepse proxy-n e Spring-ut e kalojnë vetëm thirrjet mes bean-ëve.
 *
 * REQUIRES_NEW, jo transaksioni i kyçjes: nëse do të ishte pjesë e
 * atij transaksioni, rollback-u i një kyçjeje të dështuar (hedhur nga
 * BadCredentialsException/LockedException) do ta fshinte edhe vetë
 * rreshtin që regjistron dështimin — pikërisht atë që duhet të mbetet.
 *
 * Kjo do të thotë çdo kyçje mban përkohësisht DY lidhje me databazën
 * (atë të pezulluar të kyçjes, plus këtë). Në ngarkesë të lartë — p.sh.
 * fillimi i ndërrimit, kur shumë punonjës hyjnë me PIN njëri pas
 * tjetrit — kjo mund të mbushë pool-in. E kapim gabimin këtu, brenda
 * transaksionit të vet: një kyçje e vërtetë e vlefshme nuk duhet të
 * dështojë vetëm sepse regjistrimi i gjurmës dështoi.
 */
@Service
public class LoginAttemptRecorder {

    private static final Logger log = LoggerFactory.getLogger(LoginAttemptRecorder.class);

    private final LoginAttemptRepository attempts;

    public LoginAttemptRecorder(LoginAttemptRepository attempts) {
        this.attempts = attempts;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(UUID tenantId, UUID userId, String email, String method,
                       boolean success, String ipAddress) {
        try {
            attempts.save(new LoginAttempt(tenantId, userId, email, method, success, ipAddress));
        } catch (Exception e) {
            log.warn("S'u regjistrua përpjekja e kyçjes ({}): {}", method, e.getMessage());
        }
    }
}
