package com.pulse.inventory.service;

import com.pulse.inventory.domain.MovementType;
import com.pulse.inventory.domain.StockLevel;
import com.pulse.inventory.domain.StockMovement;
import com.pulse.inventory.repository.StockLevelRepository;
import com.pulse.inventory.repository.StockMovementRepository;
import com.pulse.inventory.service.RecipeResolver.IngredientUsage;
import com.pulse.inventory.service.RecipeResolver.LineUsage;
import com.pulse.inventory.service.RecipeResolver.OrderLine;
import com.pulse.tenants.domain.Tenant;
import com.pulse.tenants.repository.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class StockService {

    /** Të gjitha kostot ruhen me katër shifra dhjetore. */
    private static final int COST_SCALE = 4;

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

    /**
     * Kostoja e një rreshti të vetëm.
     * resolved = false do të thotë kosto e panjohur, jo zero.
     */
    public record LineConsumption(UUID lineId, BigDecimal cost, boolean resolved) { }

    public record ConsumptionResult(List<StockMovement> movements,
                                    BigDecimal totalCost,
                                    List<LineConsumption> lines) { }

    /**
     * ZBRITJA E STOKUT PËR NJË POROSI.
     *
     * MANDATORY: duhet të ekzekutohet BRENDA transaksionit të porosisë,
     * kurrë e veçuar. Nëse porosia dështon pas zbritjes, stoku kthehet
     * automatikisht — dhe kjo ndodh vetëm nëse janë në një transaksion.
     *
     * Kostoja llogaritet me çmimet AKTUALE mesatare dhe kthehet e ndarë
     * sipas rreshtave. Çdo kosto rrumbullakohet NJË HERË, në momentin e
     * llogaritjes; totali del nga mbledhja e tyre, jo nga një pjesëtim
     * i mëvonshëm. Prandaj shuma e rreshtave përputhet gjithmonë me
     * totalin, pa asnjë qindarkë të humbur.
     *
     * Kosto: 1 query për recetat + 1 për kostot + N INSERT + N UPDATE,
     * ku N është numri i përbërësve UNIKË — jo i artikujve të porosisë.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public ConsumptionResult consumeForOrder(UUID tenantId, UUID locationId,
                                             UUID orderId, UUID userId,
                                             List<OrderLine> lines) {

        List<LineUsage> perLine = resolver.resolve(tenantId, lines);
        if (perLine.isEmpty()) {
            return new ConsumptionResult(List.of(), BigDecimal.ZERO, List.of());
        }

        Set<UUID> ingredientIds = perLine.stream()
                .flatMap(l -> l.usages().stream())
                .map(IngredientUsage::ingredientId)
                .collect(Collectors.toSet());

        // Asnjë rresht nuk u zgjidh: të gjitha produktet janë pa recetë.
        if (ingredientIds.isEmpty()) {
            return new ConsumptionResult(List.of(), BigDecimal.ZERO,
                    perLine.stream()
                            .map(l -> new LineConsumption(
                                    l.lineId(), BigDecimal.ZERO, l.resolved()))
                            .toList());
        }

        // Vetëm përbërësit që na duhen, jo i gjithë stoku i lokacionit.
        Map<UUID, BigDecimal> costByIngredient =
                levels.findByLocationAndIngredients(locationId, ingredientIds).stream()
                        .collect(Collectors.toMap(
                                StockLevel::getIngredientId,
                                StockLevel::getAvgUnitCost,
                                (a, b) -> a));

        // Kostoja për rresht — llogaritet para zbritjes, me të njëjtat çmime.
        List<LineConsumption> lineCosts = new ArrayList<>(perLine.size());
        BigDecimal totalCost = BigDecimal.ZERO;

        for (LineUsage line : perLine) {
            BigDecimal lineCost = BigDecimal.ZERO;
            for (IngredientUsage usage : line.usages()) {
                BigDecimal unitCost = costByIngredient.getOrDefault(
                        usage.ingredientId(), BigDecimal.ZERO);
                lineCost = lineCost.add(usage.quantity().multiply(unitCost));
            }
            // Rrumbullakim një herë të vetme, këtu.
            lineCost = lineCost.setScale(COST_SCALE, RoundingMode.HALF_UP);

            lineCosts.add(new LineConsumption(line.lineId(), lineCost, line.resolved()));
            totalCost = totalCost.add(lineCost);
        }

        // Zbritja bëhet mbi sasitë e mbledhura: nëse dy artikuj përdorin
        // djathë, del një lëvizje e vetme, jo dy mbi të njëjtin rresht.
        List<IngredientUsage> aggregated = RecipeResolver.aggregate(perLine);

        Tenant tenant = tenants.getReferenceById(tenantId);
        List<StockMovement> written = new ArrayList<>(aggregated.size());

        for (IngredientUsage usage : aggregated) {
            BigDecimal delta = usage.quantity().negate();
            BigDecimal unitCost = costByIngredient.getOrDefault(
                    usage.ingredientId(), BigDecimal.ZERO);

            written.add(movements.save(new StockMovement(
                    tenant, locationId, usage.ingredientId(), delta,
                    MovementType.SALE, "ORDER", orderId, unitCost, userId)));

            levels.applyDelta(tenantId, locationId, usage.ingredientId(), delta);
        }

        return new ConsumptionResult(written, totalCost, lineCosts);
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