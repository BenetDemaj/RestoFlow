package com.pulse.menu.api;

import com.pulse.menu.service.MenuService;
import com.pulse.shared.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/menu")
public class MenuController {

    private final MenuService service;

    public MenuController(MenuService service) {
        this.service = service;
    }

    // ---------------- Kategoritë ----------------

    @GetMapping("/categories")
    public List<CategoryResponse> categories(CurrentUser user) {
        return service.listCategories(user.tenantId()).stream()
                .map(CategoryResponse::from)
                .toList();
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public CategoryResponse createCategory(@Valid @RequestBody CreateCategoryRequest request,
                                           CurrentUser user) {
        return CategoryResponse.from(
                service.createCategory(user.tenantId(), request.name(), request.sortOrder()));
    }

    // ---------------- Produktet ----------------

    /**
     * Menuja e plotë — endpoint-i që thërret terminali sa herë hapet.
     * Çdo rol e lexon: kamarieri s'merr dot porosi pa menunë.
     */
    @GetMapping("/products")
    public List<ProductResponse> products(CurrentUser user) {
        return service.fullMenu(user.tenantId()).stream()
                .map(p -> ProductResponse.from(p.product(), p.modifierGroupIds()))
                .toList();
    }

    @GetMapping("/products/{id}")
    public ProductResponse product(@PathVariable UUID id, CurrentUser user) {
        return ProductResponse.from(service.findProduct(id, user.tenantId()), List.of());
    }

    @PostMapping("/products")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public ProductResponse createProduct(@Valid @RequestBody CreateProductRequest request,
                                         CurrentUser user) {
        return ProductResponse.from(service.createProduct(user.tenantId(), request), List.of());
    }
}