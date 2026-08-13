package com.pulse.auth.api;

import com.pulse.auth.service.AuthService;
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

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody PasswordLoginRequest request) {
        return TokenResponse.from(
                service.loginWithPassword(request.tenantId(), request.email(), request.password()));
    }

    @PostMapping("/login/pin")
    public TokenResponse loginWithPin(@Valid @RequestBody PinLoginRequest request) {
        return TokenResponse.from(service.loginWithPin(request.userId(), request.pin()));
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return TokenResponse.from(service.refresh(request.refreshToken()));
    }

    @PostMapping("/logout")
    public void logout(@Valid @RequestBody RefreshRequest request) {
        service.logout(request.refreshToken());
    }
}