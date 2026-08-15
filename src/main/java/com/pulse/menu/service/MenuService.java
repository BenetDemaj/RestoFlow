package com.pulse.menu.service;

import com.pulse.menu.api.CreateProductRequest;
import com.pulse.menu.domain.Category;
import com.pulse.menu.domain.Product;
import com.pulse.menu.domain.ProductVariant;
import com.pulse.menu.repository.CategoryRepository;
import com.pulse.menu.repository.ProductModifierGroupRepository;
import com.pulse.menu.repository.ProductRepository;
import com.pulse.shared.api.DuplicateResourceException;
import com.pulse.shared.api.ResourceNotFoundException;
import com.pulse.tenants.domain.Tenant;
import com.pulse.tenants.repository.TenantRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class MenuService {

    private final CategoryRepository categories;
    private final ProductRepository products;
    private final ProductModifierGroupRepository productModifierGroups;
    private final TenantRepository tenants;

    public MenuService(CategoryRepository categories, ProductRepository products,
                       ProductModifierGroupRepository productModifierGroups,
                       TenantRepository tenants) {
        this.categories = categories;
        this.products = products;
        this.productModifierGroups = productModifierGroups;
        this.tenants = tenants;
    }

    /** Produkti bashkë me ID-të e grupeve të modifikuesve. */
    public record ProductWithModifiers(Product product, List<UUID> modifierGroupIds) { }

    // ---------------- Kategoritë ----------------

    @Transactional
    public Category createCategory(UUID tenantId, String name, int sortOrder) {
        Tenant tenant = requireTenant(tenantId);

        if (categories.existsByTenantIdAndName(tenantId, name)) {
            throw new DuplicateResourceException("Kategoria ekziston: " + name);
        }
        try {
            return categories.save(new Category(tenant, name, sortOrder));
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateResourceException("Kategoria ekziston: " + name);
        }
    }

    @Transactional(readOnly = true)
    public List<Category> listCategories(UUID tenantId) {
        return categories.findByTenantIdAndActiveTrueOrderBySortOrderAscNameAsc(tenantId);
    }

    // ---------------- Produktet ----------------

    @Transactional
    public Product createProduct(UUID tenantId, CreateProductRequest request) {
        Tenant tenant = requireTenant(tenantId);

        if (request.sku() != null && !request.sku().isBlank()
                && products.existsByTenantIdAndSku(tenantId, request.sku())) {
            throw new DuplicateResourceException("SKU është i zënë: " + request.sku());
        }

        Product product = new Product(tenant, request.name(), request.basePrice());
        product.describe(request.description(), request.sku(),
                request.imageUrl(), request.order());

        if (request.categoryId() != null) {
            Category category = categories
                    .findByIdAndTenantId(request.categoryId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Kategoria nuk u gjet: " + request.categoryId()));
            product.assignCategory(category);
        }

        if (request.prepStationId() != null) {
            product.assignPrepStation(request.prepStationId());
        }

        // NULL këtu do të thotë "përdor grupin e parazgjedhur të tenantit",
        // që zgjidhet gjatë krijimit të porosisë — jo "pa taksë".
        if (request.taxGroupId() != null) {
            product.assignTaxGroup(request.taxGroupId());
        }

        if (request.variants() != null) {
            boolean anyDefault = request.variants().stream()
                    .anyMatch(CreateProductRequest.VariantRequest::asDefault);

            for (int i = 0; i < request.variants().size(); i++) {
                var v = request.variants().get(i);
                // Nëse asnjëri s'është shënuar si parazgjedhje, i pari bëhet —
                // përndryshe terminali s'do të dinte cilin çmim të shfaqë.
                boolean isDefault = v.asDefault() || (!anyDefault && i == 0);

                product.addVariant(new ProductVariant(
                        tenant, product, v.name(),
                        v.priceDelta() == null ? BigDecimal.ZERO : v.priceDelta(),
                        isDefault, v.order()));
            }
        }

        try {
            return products.save(product);
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateResourceException(
                    "Produkti nuk u ruajt — SKU ose varianti është i dyfishtë");
        }
    }

    /**
     * Menuja e plotë: dy query gjithsej, pavarësisht sa produkte ka.
     *
     * E para sjell produktet me variantet dhe kategoritë; e dyta sjell
     * lidhjet me grupet e modifikuesve. Kjo është query-ja më e nxehtë
     * e sistemit — terminali e thërret sa herë hapet.
     */
    @Transactional(readOnly = true)
    public List<ProductWithModifiers> fullMenu(UUID tenantId) {
        List<Product> found = products.findMenuByTenant(tenantId);
        if (found.isEmpty()) {
            return List.of();
        }

        List<UUID> ids = found.stream().map(Product::getId).toList();

        Map<UUID, List<UUID>> groupsByProduct = productModifierGroups.findByProductIds(ids)
                .stream()
                .collect(Collectors.groupingBy(
                        pmg -> pmg.getProduct().getId(),
                        Collectors.mapping(pmg -> pmg.getModifierGroup().getId(),
                                Collectors.toList())));

        return found.stream()
                .map(p -> new ProductWithModifiers(
                        p, groupsByProduct.getOrDefault(p.getId(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    public Product findProduct(UUID id, UUID tenantId) {
        return products.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Produkti nuk u gjet: " + id));
    }

    private Tenant requireTenant(UUID tenantId) {
        return tenants.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Tenant nuk u gjet: " + tenantId));
    }
}