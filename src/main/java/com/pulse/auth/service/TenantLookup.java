package com.pulse.auth.service;

import com.pulse.auth.repository.RefreshTokenRepository;
import com.pulse.users.repository.UserRepository;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Gjen tenantin PARA se të vendoset konteksti.
 *
 * Ekziston si shërbim i veçantë sepse thirrjet brenda së njëjtës klasë
 * nuk kalojnë nëpër proxy-n e Spring-ut — pra @Transactional do të
 * injorohej dhe të dyja leximet do të ndanin një lidhje të vetme me
 * kontekst bosh.
 *
 * Tabelat që lexon (users, refresh_tokens) janë me qëllim jashtë RLS-së:
 * në këtë pikë tenanti ende nuk dihet.
 */
@Service
public class TenantLookup {

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;

    public TenantLookup(UserRepository users, RefreshTokenRepository refreshTokens) {
        this.users = users;
        this.refreshTokens = refreshTokens;
    }

    @Transactional(readOnly = true)
    public UUID byUserId(UUID userId) {
        return users.findById(userId)
                .map(u -> u.getTenant().getId())
                .orElseThrow(() -> new BadCredentialsException("Kredenciale të pasakta"));
    }

    @Transactional(readOnly = true)
    public UUID byRefreshTokenHash(String tokenHash) {
        return refreshTokens.findByTokenHash(tokenHash)
                .map(rt -> rt.getTenant().getId())
                .orElseThrow(() -> new BadCredentialsException("Token i pavlefshëm"));
    }
}