package com.pulse.menu.api;

import com.pulse.menu.domain.Category;

import java.util.UUID;

public record CategoryResponse(UUID id, String name, int sortOrder, boolean active) {

    public static CategoryResponse from(Category c) {
        return new CategoryResponse(c.getId(), c.getName(), c.getSortOrder(), c.isActive());
    }
}