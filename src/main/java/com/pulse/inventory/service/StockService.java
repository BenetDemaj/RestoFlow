package com.pulse.inventory.service;

import com.pulse.inventory.domain.MovementType;
import com.pulse.inventory.domain.StockLevel;
import com.pulse.inventory.domain.StockMovement;
import com.pulse.inventory.repository.StockLevelRepository;
import com.pulse.inventory.repository.StockMovementRepository;
import com.pulse.inventory.service.RecipeResolver.IngredientUsage;
import com.pulse.inventory.service.RecipeResolver.OrderLine;
import com.pulse.tenants.domain.Tenant;
import com.pulse.tenants.repository.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class StockService {

    private final StockLevelRepository levels;
    private final StockMovementRepository movements;
    private final RecipeResolver resolver;
    private final TenantRepository tenants;

    public StockService(StockLevelRepository levels, StockMovementRepository movements,
                        RecipeResolver resolver, TenantRepository tenants) {
        this.levels = levels;
        this.movements = movements;
        this.resolver = resolver;
        this.tenants = tenants;
    }

    /** Lëvizjet e shkruara plus kostoja totale e përbërësve. */
    public record ConsumptionResult(List<StockMovement> movements, BigDecimal totalCost) { }

    /**
     * ZBRITJA E STOKUT PËR NJË POROSI.
     *
     * MANDATORY: duhet të ekzekutohet BRENDA transaksionit të porosisë,
     * kurrë e veçuar. Nëse porosia dështon pas zbritjes, stoku kthehet
     * automatikisht — dhe kjo ndodh vetëm nëse janë në një transaksion.
     *
     * Kostoja llogaritet me çmimet AKTUALE mesatare dhe kthehet, që
     * porosia ta ngrijë. Prandaj raporti i marzhit mbetet i saktë edhe
     * pas dy vitesh, kur çmimet e furnitorëve kanë ndryshuar disa herë.
     *
     * Kosto: 1 query për recetat + 1 për kostot + N INSERT + N UPDATE,
     * ku N është numri i përbërësve UNIKË — jo i artikujve të porosisë.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public ConsumptionResult consumeForOrder(UUID tenantId, UUID locationId,
                                             UUID orderId, UUID userId,
                                             List<OrderLine> lines) {

        List<IngredientUsage> usages = resolver.resolve(tenantId, lines);
        if (usages.isEmpty()) {
            return new ConsumptionResult(List.of(), BigDecimal.ZERO);
        }

        // Kostot aktuale me një query, para se t'i prekim gjendjet.
        Map<UUID, BigDecimal> costByIngredient = levels.findByLocationId(locationId).stream()
                .collect(Collectors.toMap(
                        StockLevel::getIngredientId,
                        StockLevel::getAvgUnitCost,
                        (a, b) -> a));

        Tenant tenant = tenants.getReferenceById(tenantId);
        List<StockMovement> written = new ArrayList<>(usages.size());
        BigDecimal totalCost = BigDecimal.ZERO;

        for (IngredientUsage usage : usages) {
            BigDecimal delta = usage.quantity().negate();
            BigDecimal unitCost = costByIngredient.getOrDefault(
                    usage.ingredientId(), BigDecimal.ZERO);

            totalCost = totalCost.add(usage.quantity().multiply(unitCost));

            written.add(movements.save(new StockMovement(
                    tenant, locationId, usage.ingredientId(), delta,
                    MovementType.SALE, "ORDER", orderId, unitCost, userId)));

            levels.applyDelta(tenantId, locationId, usage.ingredientId(), delta);
        }

        return new ConsumptionResult(written, totalCost);
    }

    /**
     * Anulimi: lëvizje të kundërta, jo fshirje.
     * Regjistri mbetet i plotë — sheh edhe shitjen edhe kthimin.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void reverseForOrder(UUID tenantId, UUID locationId,
                                UUID orderId, UUID userId) {

        List<StockMovement> original = movements
                .findByReferenceTypeAndReferenceId("ORDER", orderId);

        Tenant tenant = tenants.getReferenceById(tenantId);

        for (StockMovement m : original) {
            if (!MovementType.SALE.name().equals(m.getMovementType())) {
                continue;   // mos i kthej lëvizjet që janë tashmë kthime
            }
            BigDecimal reverse = m.getQuantityDelta().negate();

            movements.save(new StockMovement(
                    tenant, locationId, m.getIngredientId(), reverse,
                    MovementType.RETURN, "ORDER_VOID", orderId, null, userId));

            levels.applyDelta(tenantId, locationId, m.getIngredientId(), reverse);
        }
    }

    /** Hyrja e mallit, me rillogaritje të kostos mesatare të ponderuar. */
    @Transactional
    public StockMovement receiveStock(UUID tenantId, UUID locationId, UUID ingredientId,
                                      BigDecimal quantity, BigDecimal unitCost,
                                      UUID userId, String note) {

        Tenant tenant = tenants.getReferenceById(tenantId);

        StockMovement movement = movements.save(new StockMovement(
                tenant, locationId, ingredientId, quantity,
                MovementType.PURCHASE, "MANUAL", null, unitCost, userId));

        levels.applyPurchase(tenantId, locationId, ingredientId, quantity,
                unitCost == null ? BigDecimal.ZERO : unitCost);

        return movement;
    }
}