package com.pulse.auth.api;

import com.pulse.auth.service.AuthService;
import com.pulse.shared.tenant.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    /**
     * Konteksti vendoset KËTU, jo brenda shërbimit.
     *
     * TenantAwareDataSource e lexon kontekstin kur merret lidhja me
     * databazën — dhe atë e merr Spring kur hap transaksionin, pra
     * para se kodi brenda metodës @Transactional të ekzekutohet.
     *
     * Pastrimi në finally është i detyrueshëm: TenantFilter nuk e
     * mbush kontekstin për këto endpoint-e (s'ka ende token), pra
     * askush tjetër nuk do ta pastronte.
     */
    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody PasswordLoginRequest request,
                               HttpServletRequest httpRequest) {
        TenantContext.set(request.tenantId());
        try {
            return TokenResponse.from(service.loginWithPassword(
                    request.tenantId(), request.email(), request.password(),
                    httpRequest.getRemoteAddr()));
        } finally {
            TenantContext.clear();
        }
    }

    /** Tenanti del nga përdoruesi — shërbimi e vendos vetë kontekstin. */
    @PostMapping("/login/pin")
    public TokenResponse loginWithPin(@Valid @RequestBody PinLoginRequest request,
                                      HttpServletRequest httpRequest) {
        try {
            return TokenResponse.from(service.loginWithPin(
                    request.userId(), request.pin(), httpRequest.getRemoteAddr()));
        } finally {
            TenantContext.clear();
        }
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        try {
            return TokenResponse.from(service.refresh(request.refreshToken()));
        } finally {
            TenantContext.clear();
        }
    }

    @PostMapping("/logout")
    public void logout(@Valid @RequestBody RefreshRequest request) {
        try {
            service.logout(request.refreshToken());
        } finally {
            TenantContext.clear();
        }
    }
}