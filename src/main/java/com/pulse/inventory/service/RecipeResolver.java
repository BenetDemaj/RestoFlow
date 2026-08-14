package com.pulse.inventory.service;

import com.pulse.inventory.domain.Recipe;
import com.pulse.inventory.domain.RecipeItem;
import com.pulse.inventory.repository.RecipeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Përkthen artikujt e një porosie në sasi përbërësish.
 *
 * Rregulli i zgjidhjes për një produkt:
 *   1. Nëse produkti ËSHTË vetë artikull stoku (kola në shishe),
 *      konsumohet direkt 1:1 — s'ka nevojë për recetë.
 *   2. Përndryshe kërko recetën specifike të variantit (pica e madhe).
 *   3. Nëse s'ka variant, përdor recetën bazë të produktit.
 *
 * Modifikuesit shtojnë sasi mbi atë që del nga produkti.
 *
 * Rezultati kthehet I NDARË SIPAS RRESHTAVE, jo i mbledhur: pa këtë
 * nuk dihet se cili artikull sa kushtoi, dhe raporti "cili produkt ka
 * marzhin më të mirë" bëhet i pamundur.
 */
@Service
public class RecipeResolver {

    private final RecipeRepository recipes;

    public RecipeResolver(RecipeRepository recipes) {
        this.recipes = recipes;
    }

    /**
     * Një rresht porosie.
     *
     * lineId            — ID-ja e order_item-it, që kostoja të kthehet e ndarë
     * stockIngredientId — i mbushur vetëm kur produkti është vetë artikull stoku
     */
    public record OrderLine(UUID lineId, UUID productId, UUID variantId,
                            UUID stockIngredientId, List<UUID> modifierIds,
                            BigDecimal quantity) { }

    /** Sa nga një përbërës i vetëm. */
    public record IngredientUsage(UUID ingredientId, BigDecimal quantity) { }

    /**
     * Përbërësit e një rreshti, me sasitë tashmë të shumëzuara.
     *
     * resolved = false do të thotë se produkti s'ka as recetë as lidhje
     * me stok. Kostoja e tij është e panjohur, jo zero — dhe kjo duhet
     * të jetë e dukshme në raporte.
     */
    public record LineUsage(UUID lineId, boolean resolved, List<IngredientUsage> usages) { }

    /**
     * NJË query për të gjithë porosinë, sado artikuj të ketë.
     *
     * Mbledh ID-të e produkteve dhe modifikuesve, i çon bashkë në
     * databazë, pastaj llogarit në memorie. Kjo është ndryshimi mes
     * 1 query dhe 20 për një porosi të vetme.
     */
    @Transactional(readOnly = true)
    public List<LineUsage> resolve(UUID tenantId, List<OrderLine> lines) {
        if (lines.isEmpty()) {
            return List.of();
        }

        Set<UUID> productIds = new HashSet<>();
        Set<UUID> modifierIds = new HashSet<>();
        for (OrderLine line : lines) {
            if (line.stockIngredientId() == null) {
                productIds.add(line.productId());
            }
            if (line.modifierIds() != null) {
                modifierIds.addAll(line.modifierIds());
            }
        }

        Map<UUID, Recipe> byModifier = new HashMap<>();
        Map<UUID, Recipe> byVariant = new HashMap<>();
        Map<UUID, Recipe> byProductBase = new HashMap<>();

        // Nëse të gjitha rreshtat janë artikuj stoku, s'ka çfarë të kërkohet.
        if (!productIds.isEmpty() || !modifierIds.isEmpty()) {
            // Vlerat bosh do të prishnin klauzolën IN.
            if (productIds.isEmpty()) productIds.add(new UUID(0, 0));
            if (modifierIds.isEmpty()) modifierIds.add(new UUID(0, 0));

            for (Recipe r : recipes.findForOrder(tenantId, productIds, modifierIds)) {
                if (r.getModifierId() != null) {
                    byModifier.put(r.getModifierId(), r);
                } else if (r.getVariantId() != null) {
                    byVariant.put(r.getVariantId(), r);
                } else if (r.getProductId() != null) {
                    byProductBase.put(r.getProductId(), r);
                }
            }
        }

        List<LineUsage> result = new ArrayList<>(lines.size());

        for (OrderLine line : lines) {
            Map<UUID, BigDecimal> totals = new LinkedHashMap<>();
            boolean resolved;

            if (line.stockIngredientId() != null) {
                // Produkti është vetë artikull stoku: një njësi shitje
                // konsumon një njësi bazë të përbërësit.
                totals.merge(line.stockIngredientId(), line.quantity(), BigDecimal::add);
                resolved = true;
            } else {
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
                resolved = base != null;
            }

            if (line.modifierIds() != null) {
                for (UUID modifierId : line.modifierIds()) {
                    Recipe mod = byModifier.get(modifierId);
                    if (mod != null) {
                        accumulate(totals, mod, line.quantity());
                    }
                }
            }

            result.add(new LineUsage(line.lineId(), resolved,
                    totals.entrySet().stream()
                            .map(e -> new IngredientUsage(e.getKey(), e.getValue()))
                            .toList()));
        }

        return result;
    }

    /**
     * Mbledh sasitë e të gjithë rreshtave për zbritjen e stokut.
     * Nëse dy artikuj përdorin djathë, del një lëvizje e vetme me shumën —
     * pra një UPDATE në vend të dyve mbi të njëjtin rresht, dhe më pak
     * konkurrencë për atë rresht gjatë pikut.
     */
    public static List<IngredientUsage> aggregate(List<LineUsage> lineUsages) {
        Map<UUID, BigDecimal> totals = new LinkedHashMap<>();
        for (LineUsage line : lineUsages) {
            for (IngredientUsage usage : line.usages()) {
                totals.merge(usage.ingredientId(), usage.quantity(), BigDecimal::add);
            }
        }
        return totals.entrySet().stream()
                .map(e -> new IngredientUsage(e.getKey(), e.getValue()))
                .toList();
    }

    private void accumulate(Map<UUID, BigDecimal> totals, Recipe recipe,
                            BigDecimal multiplier) {
        for (RecipeItem item : recipe.getItems()) {
            BigDecimal amount = item.getQuantity().multiply(multiplier);
            totals.merge(item.getIngredient().getId(), amount, BigDecimal::add);
        }
    }
}