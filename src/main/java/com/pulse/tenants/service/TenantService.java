package com.pulse.tenants.service;

import com.pulse.shared.api.DuplicateResourceException;
import com.pulse.shared.api.ResourceNotFoundException;
import com.pulse.tenants.domain.Tenant;
import com.pulse.tenants.repository.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class TenantService {

    private final TenantRepository repository;

    public TenantService(TenantRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public Tenant create(String name, String slug) {
        if (repository.existsBySlug(slug)) {
            throw new DuplicateResourceException("Slug-u është i zënë: " + slug);
        }
        return repository.save(new Tenant(name, slug));
    }


    @Transactional(readOnly = true)
    public Tenant findById(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant nuk u gjet: " + id));
    }
}