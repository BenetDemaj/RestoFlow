package com.pulse.users.api;

import com.pulse.shared.security.CurrentUser;
import com.pulse.users.service.UserService;
import com.pulse.users.service.UserService.UserWithRoles;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public List<UserResponse> list(CurrentUser user) {
        return service.findByTenantWithRoles(user.tenantId()).stream()
                .map(u -> UserResponse.from(u.user(), u.roleCodes()))
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public UserResponse create(@Valid @RequestBody CreateUserRequest request,
                               CurrentUser user) {
        UserWithRoles created = service.create(
                user.tenantId(),
                request.fullName(), request.email(), request.password(),
                request.pin(), request.roleCode(), request.locationId());

        return UserResponse.from(created.user(), created.roleCodes());
    }
}