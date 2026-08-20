package com.pulse.auth.service;

import com.pulse.users.domain.User;
import com.pulse.users.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Ekziston si shërbim i veçantë për të njëjtën arsye si TenantLookup
 * dhe LoginAttemptRecorder: REQUIRES_NEW nëpër vetë-thirrje brenda
 * AuthService do të injorohej.
 *
 * DEFEKT I VJETËR (para këtij shërbimi): authenticate() thërriste
 * user.recordFailedLogin(); users.save(user); brenda TË NJËJTIT
 * transaksion që pastaj hidhte BadCredentialsException. Rollback-u i
 * Spring-ut e fshinte edhe vetë numëruesin — d.m.th. bllokimi pas 5
 * përpjekjeve praktikisht s'ka funksionuar kurrë. Ngarkohet përsëri
 * User këtu (jo instanca e transaksionit të jashtëm, që tashmë do të
 * hidhet poshtë) dhe ruhet në transaksionin e vet, të pavarur.
 */
@Service
public class LockoutRecorder {

    private final UserRepository users;

    public LockoutRecorder(UserRepository users) {
        this.users = users;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(UUID userId) {
        users.findById(userId).ifPresent(u -> {
            u.recordFailedLogin();
            users.save(u);
        });
    }
}
