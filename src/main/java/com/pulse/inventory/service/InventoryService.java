package com.pulse.inventory.service;

import com.pulse.inventory.api.CreateRecipeRequest;
import com.pulse.inventory.domain.Ingredient;
import com.pulse.inventory.domain.Recipe;
import com.pulse.inventory.domain.RecipeItem;
import com.pulse.inventory.domain.StockLevel;
import com.pulse.inventory.repository.IngredientRepository;
import com.pulse.inventory.repository.RecipeRepository;
import com.pulse.inventory.repository.StockLevelRepository;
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
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class InventoryService {

    private final IngredientRepository ingredients;
    private final RecipeRepository recipes;
    private final StockLevelRepository levels;
    private final TenantRepository tenants;

    public InventoryService(IngredientRepository ingredients, RecipeRepository recipes,
                            StockLevelRepository levels, TenantRepository tenants) {
        this.ingredients = ingredients;
        this.recipes = recipes;
        this.levels = levels;
        this.tenants = tenants;
    }

    public record StockRow(StockLevel level, String ingredientName, String baseUnit) { }

    // ---------------- Përbërësit ----------------

    @Transactional
    public Ingredient createIngredient(UUID tenantId, String name, String baseUnit,
                                       String category, BigDecimal lowStock,
                                       Integer shelfLife, boolean prepItem) {

        Tenant tenant = tenants.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant nuk u gjet: " + tenantId));

        if (ingredients.existsByTenantIdAndName(tenantId, name)) {
            throw new DuplicateResourceException("Përbërësi ekziston: " + name);
        }

        Ingredient ingredient = new Ingredient(tenant, name, baseUnit);
        ingredient.describe(category, lowStock, shelfLife);
        if (prepItem) {
            ingredient.markAsPrepItem();
        }

        try {
            return ingredients.save(ingredient);
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateResourceException("Përbërësi ekziston: " + name);
        }
    }

    @Transactional(readOnly = true)
    public List<Ingredient> listIngredients(UUID tenantId) {
        return ingredients.findByTenantIdAndActiveTrueOrderByName(tenantId);
    }

    // ---------------- Recetat ----------------

    @Transactional
    public Recipe createRecipe(UUID tenantId, CreateRecipeRequest request) {
        Tenant tenant = tenants.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant nuk u gjet: " + tenantId));

        int owners = (request.productId() != null ? 1 : 0)
                + (request.modifierId() != null ? 1 : 0)
                + (request.prepIngredientId() != null ? 1 : 0);

        if (owners != 1) {
            throw new IllegalArgumentException(
                    "Receta duhet të ketë saktësisht një pronar: produkt, modifikues ose përbërës");
        }
        if (request.variantId() != null && request.productId() == null) {
            throw new IllegalArgumentException("variantId kërkon edhe productId");
        }

        Recipe recipe;
        if (request.productId() != null) {
            recipe = Recipe.forProduct(tenant, request.productId(), request.variantId());
        } else if (request.modifierId() != null) {
            recipe = Recipe.forModifier(tenant, request.modifierId());
        } else {
            recipe = Recipe.forPrepIngredient(tenant, request.prepIngredientId(),
                    request.yieldQuantity() == null ? BigDecimal.ONE : request.yieldQuantity());
        }

        // Një query për të gjithë përbërësit e recetës, jo një për secilin.
        List<UUID> ids = request.items().stream()
                .map(CreateRecipeRequest.RecipeItemRequest::ingredientId)
                .distinct()
                .toList();

        Map<UUID, Ingredient> byId = ingredients.findAllById(ids).stream()
                .filter(i -> i.getTenant().getId().equals(tenantId))
                .collect(Collectors.toMap(Ingredient::getId, Function.identity()));

        for (var item : request.items()) {
            Ingredient ingredient = byId.get(item.ingredientId());
            if (ingredient == null) {
                throw new ResourceNotFoundException(
                        "Përbërësi nuk u gjet: " + item.ingredientId());
            }
            recipe.addItem(new RecipeItem(tenant, recipe, ingredient,
                    item.quantity(), item.wasteFactor()));
        }

        try {
            return recipes.save(recipe);
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateResourceException(
                    "Ekziston tashmë një recetë aktive për këtë kombinim");
        }
    }

    @Transactional(readOnly = true)
    public Recipe findRecipe(UUID id, UUID tenantId) {
        return recipes.findByIdWithItems(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Receta nuk u gjet: " + id));
    }

    @Transactional(readOnly = true)
    public List<Recipe> recipesForProduct(UUID tenantId, UUID productId) {
        return recipes.findByProduct(tenantId, productId);
    }

    // ---------------- Gjendja ----------------

    /**
     * Gjendja e një lokacioni me emrat e përbërësve.
     * Dy query: një për gjendjet, një për emrat.
     */
    @Transactional(readOnly = true)
    public List<StockRow> stockAt(UUID locationId) {
        List<StockLevel> found = levels.findByLocationId(locationId);
        if (found.isEmpty()) {
            return List.of();
        }

        List<UUID> ids = found.stream().map(StockLevel::getIngredientId).toList();

        Map<UUID, Ingredient> byId = ingredients.findAllById(ids).stream()
                .collect(Collectors.toMap(Ingredient::getId, Function.identity()));

        return found.stream()
                .map(l -> {
                    Ingredient i = byId.get(l.getIngredientId());
                    return new StockRow(l,
                            i == null ? "?" : i.getName(),
                            i == null ? "?" : i.getBaseUnit());
                })
                .sorted((a, b) -> a.ingredientName().compareToIgnoreCase(b.ingredientName()))
                .toList();
    }
}