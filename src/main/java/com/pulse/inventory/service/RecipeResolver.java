package com.pulse.inventory.service;

import com.pulse.inventory.domain.Recipe;
import com.pulse.inventory.domain.RecipeItem;
import com.pulse.inventory.repository.RecipeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

/**
 * Përkthen artikujt e një porosie në sasi përbërësish.
 *
 * Rregulli i zgjidhjes së recetës për një produkt:
 *   1. Kërko recetën specifike të variantit (pica e madhe)
 *   2. Nëse s'ka, përdor recetën bazë të produktit (variant_id NULL)
 *
 * Modifikuesit shtojnë sasi mbi atë që del nga produkti.
 */
@Service
public class RecipeResolver {

    private final RecipeRepository recipes;

    public RecipeResolver(RecipeRepository recipes) {
        this.recipes = recipes;
    }

    /** Një rresht porosie: çfarë u shit dhe sa. */
    public record OrderLine(UUID productId, UUID variantId,
                            List<UUID> modifierIds, BigDecimal quantity) { }

    /** Rezultati: sa nga secili përbërës duhet zbritur. */
    public record IngredientUsage(UUID ingredientId, BigDecimal quantity) { }

    /**
     * NJË query për të gjithë porosinë, sado artikuj të ketë.
     *
     * Mbledh të gjitha ID-të e produkteve dhe modifikuesve, i çon
     * bashkë në databazë, pastaj llogarit në memorie. Kjo është
     * ndryshimi mes 1 query dhe 20 për një porosi të vetme.
     */
    @Transactional(readOnly = true)
    public List<IngredientUsage> resolve(UUID tenantId, List<OrderLine> lines) {
        if (lines.isEmpty()) {
            return List.of();
        }

        Set<UUID> productIds = new HashSet<>();
        Set<UUID> modifierIds = new HashSet<>();
        for (OrderLine line : lines) {
            productIds.add(line.productId());
            if (line.modifierIds() != null) {
                modifierIds.addAll(line.modifierIds());
            }
        }

        // Vlerat bosh do të prishnin klauzolën IN — vendos një UUID që s'ekziston.
        if (productIds.isEmpty()) productIds.add(new UUID(0, 0));
        if (modifierIds.isEmpty()) modifierIds.add(new UUID(0, 0));

        List<Recipe> found = recipes.findForOrder(tenantId, productIds, modifierIds);

        // Indeksim në memorie për kërkim O(1) gjatë llogaritjes.
        Map<UUID, Recipe> byModifier = new HashMap<>();
        Map<UUID, Recipe> byVariant = new HashMap<>();
        Map<UUID, Recipe> byProductBase = new HashMap<>();

        for (Recipe r : found) {
            if (r.getModifierId() != null) {
                byModifier.put(r.getModifierId(), r);
            } else if (r.getVariantId() != null) {
                byVariant.put(r.getVariantId(), r);
            } else if (r.getProductId() != null) {
                byProductBase.put(r.getProductId(), r);
            }
        }

        // Mbledh sasitë për çdo përbërës — nëse dy artikuj përdorin
        // djathë, del një rresht i vetëm me shumën.
        Map<UUID, BigDecimal> totals = new LinkedHashMap<>();

        for (OrderLine line : lines) {
            Recipe base = null;
            if (line.variantId() != null) {
                base = byVariant.get(line.variantId());
            }
            if (base == null) {
                base = byProductBase.get(line.productId());
            }
            if (base != null) {
                accumulate(totals, base, line.quantity());
            }

            if (line.modifierIds() != null) {
                for (UUID modifierId : line.modifierIds()) {
                    Recipe mod = byModifier.get(modifierId);
                    if (mod != null) {
                        accumulate(totals, mod, line.quantity());
                    }
                }
            }
        }

        return totals.entrySet().stream()
                .map(e -> new IngredientUsage(e.getKey(), e.getValue()))
                .toList();
    }

    private void accumulate(Map<UUID, BigDecimal> totals, Recipe recipe, BigDecimal multiplier) {
        for (RecipeItem item : recipe.getItems()) {
            BigDecimal amount = item.getQuantity().multiply(multiplier);
            totals.merge(item.getIngredient().getId(), amount, BigDecimal::add);
        }
    }
}