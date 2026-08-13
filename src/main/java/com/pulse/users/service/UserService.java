package com.pulse.users.service;

import com.pulse.shared.api.DuplicateResourceException;
import com.pulse.shared.api.ResourceNotFoundException;
import com.pulse.tenants.domain.Location;
import com.pulse.tenants.domain.Tenant;
import com.pulse.tenants.repository.LocationRepository;
import com.pulse.tenants.repository.TenantRepository;
import com.pulse.users.domain.Role;
import com.pulse.users.domain.User;
import com.pulse.users.domain.UserRole;
import com.pulse.users.repository.RoleRepository;
import com.pulse.users.repository.UserRepository;
import com.pulse.users.repository.UserRoleRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class UserService {

    private final UserRepository users;
    private final UserRoleRepository userRoles;
    private final RoleRepository roles;
    private final TenantRepository tenants;
    private final LocationRepository locations;
    private final PasswordEncoder encoder;

    public UserService(UserRepository users, UserRoleRepository userRoles,
                       RoleRepository roles, TenantRepository tenants,
                       LocationRepository locations, PasswordEncoder encoder) {
        this.users = users;
        this.userRoles = userRoles;
        this.roles = roles;
        this.tenants = tenants;
        this.locations = locations;
        this.encoder = encoder;
    }

    /** Përdoruesi bashkë me kodet e roleve — që controller-i të mos bëjë query të dytë. */
    public record UserWithRoles(User user, List<String> roleCodes) { }

    @Transactional
    public UserWithRoles create(UUID tenantId, String fullName, String email,
                                String password, String pin,
                                String roleCode, UUID locationId) {

        Tenant tenant = tenants.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant nuk u gjet: " + tenantId));

        String normalized = (email == null || email.isBlank())
                ? null : email.trim().toLowerCase();

        if (normalized != null && users.existsByTenantIdAndEmail(tenantId, normalized)) {
            throw new DuplicateResourceException("Email-i është i zënë: " + email);
        }

        Role role = roles.findByCodeAndTenantIdIsNull(roleCode)
                .orElseThrow(() -> new ResourceNotFoundException("Roli nuk u gjet: " + roleCode));

        Location location = null;
        if (locationId != null) {
            location = locations.findById(locationId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Lokacioni nuk u gjet: " + locationId));
            if (!location.getTenant().getId().equals(tenantId)) {
                // Mos e lejo lidhjen e një përdoruesi me lokacionin e një tenanti tjetër.
                throw new ResourceNotFoundException("Lokacioni nuk u gjet: " + locationId);
            }
        }

        User user = new User(tenant, fullName, normalized);
        if (password != null && !password.isBlank()) {
            user.setPasswordHash(encoder.encode(password));
        }
        if (pin != null && !pin.isBlank()) {
            user.setPinHash(encoder.encode(pin));
        }

        try {
            User saved = users.save(user);
            userRoles.save(new UserRole(tenant, saved, role, location));
            return new UserWithRoles(saved, List.of(role.getCode()));
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateResourceException("Email-i është i zënë: " + email);
        }
    }

    /** Dy query gjithsej, pavarësisht sa punonjës ka tenanti. */
    @Transactional(readOnly = true)
    public List<UserWithRoles> findByTenantWithRoles(UUID tenantId) {
        List<User> found = users.findByTenantIdAndStatusOrderByFullName(tenantId, "ACTIVE");
        if (found.isEmpty()) {
            return List.of();
        }

        List<UUID> ids = found.stream().map(User::getId).toList();

        Map<UUID, List<String>> byUser = userRoles.findAllByUserIds(ids).stream()
                .collect(Collectors.groupingBy(
                        ur -> ur.getUser().getId(),
                        Collectors.mapping(ur -> ur.getRole().getCode(), Collectors.toList())
                ));

        return found.stream()
                .map(u -> new UserWithRoles(u, byUser.getOrDefault(u.getId(), List.of())))
                .toList();
    }
}