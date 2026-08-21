package com.pulse.tables.service;

import com.pulse.orders.domain.Order;
import com.pulse.orders.repository.OrderRepository;
import com.pulse.shared.api.DuplicateResourceException;
import com.pulse.shared.api.ResourceNotFoundException;
import com.pulse.tables.domain.DiningArea;
import com.pulse.tables.domain.DiningTable;
import com.pulse.tables.repository.DiningAreaRepository;
import com.pulse.tables.repository.DiningTableRepository;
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
public class TableService {

    private final DiningAreaRepository areas;
    private final DiningTableRepository tables;
    private final OrderRepository orders;
    private final TenantRepository tenants;

    public TableService(DiningAreaRepository areas, DiningTableRepository tables,
                        OrderRepository orders, TenantRepository tenants) {
        this.areas = areas;
        this.tables = tables;
        this.orders = orders;
        this.tenants = tenants;
    }

    /** Një tavolinë me porosinë e saj aktive — rreshti i monitorit. */
    public record FloorTable(DiningTable table, String areaName,
                             UUID orderId, Long orderNumber,
                             BigDecimal total, BigDecimal paid,
                             boolean sentToKitchen) { }

    // ---------------- Zonat ----------------

    @Transactional
    public DiningArea createArea(UUID tenantId, UUID locationId, String name, int sortOrder) {
        Tenant tenant = requireTenant(tenantId);
        try {
            return areas.save(new DiningArea(tenant, locationId, name, sortOrder));
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateResourceException("Zona ekziston: " + name);
        }
    }

    @Transactional(readOnly = true)
    public List<DiningArea> listAreas(UUID locationId) {
        return areas.findByLocationIdOrderBySortOrderAscNameAsc(locationId);
    }

    // ---------------- Tavolinat ----------------

    @Transactional
    public DiningTable createTable(UUID tenantId, UUID locationId, UUID areaId,
                                   String label, Integer seats) {
        Tenant tenant = requireTenant(tenantId);

        if (tables.existsByLocationIdAndLabel(locationId, label)) {
            throw new DuplicateResourceException("Tavolina ekziston: " + label);
        }
        try {
            return tables.save(new DiningTable(tenant, locationId, areaId, label, seats));
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateResourceException("Tavolina ekziston: " + label);
        }
    }

    /**
     * PAMJA E SALLËS — query-ja që monitori i kamarierit e thërret
     * çdo pak sekonda.
     *
     * Tri query gjithsej, pavarësisht sa tavolina ka: tavolinat, zonat,
     * dhe porositë e hapura. Pastaj bashkohen në memorie.
     *
     * Alternativa e dukshme — një query për porosinë e çdo tavoline —
     * do të bënte 50 query për një sallë me 50 tavolina, çdo pak sekonda.
     */
    @Transactional(readOnly = true)
    public List<FloorTable> floorView(UUID locationId) {
        List<DiningTable> allTables = tables.findByLocationIdAndActiveTrueOrderByLabel(locationId);
        if (allTables.isEmpty()) {
            return List.of();
        }

        Map<UUID, String> areaNames = areas
                .findByLocationIdOrderBySortOrderAscNameAsc(locationId).stream()
                .collect(Collectors.toMap(DiningArea::getId, DiningArea::getName));

        // Porositë e hapura, të indeksuara sipas tavolinës.
        Map<UUID, Order> orderByTable = orders.findOpenAtLocation(locationId).stream()
                .filter(o -> o.getTableId() != null)
                .collect(Collectors.toMap(
                        Order::getTableId,
                        Function.identity(),
                        // Nëse një tavolinë ka disa porosi të hapura,
                        // shfaqet më e vjetra — ajo që klienti pret.
                        (a, b) -> a.getOpenedAt().isBefore(b.getOpenedAt()) ? a : b));

        return allTables.stream()
                .map(t -> {
                    // Tavolina e bashkuar e mban faturën te kryesorja.
                    UUID lookup = t.isMerged() ? t.getMergedIntoId() : t.getId();
                    Order order = orderByTable.get(lookup);

                    return new FloorTable(
                            t,
                            t.getAreaId() == null ? null : areaNames.get(t.getAreaId()),
                            order == null ? null : order.getId(),
                            order == null ? null : order.getOrderNumber(),
                            order == null ? null : order.getTotal(),
                            order == null ? null : order.getPaidTotal(),
                            order != null && order.isSent());
                })
                .toList();
    }

    // ---------------- Veprimet ----------------

    @Transactional
    public DiningTable occupy(UUID tableId, UUID tenantId, UUID waiterId) {
        DiningTable table = requireTable(tableId, tenantId);
        table.occupy(waiterId);
        return tables.save(table);
    }

    /**
     * Lirimi i tavolinës pas mbylljes së faturës.
     * Prek edhe tavolinat e bashkuara: nëse grupi zinte tri, të trija
     * lirohen njëherësh.
     */
    @Transactional
    public DiningTable release(UUID tableId, UUID tenantId) {
        DiningTable table = requireTable(tableId, tenantId);

        /*
         * Lirimi me faturë të papaguar është rruga më e zakonshme si
         * humbet një faturë: tavolina duket e lirë, klienti iku, dhe
         * askush s'e kujton më. Porta vendoset këtu, jo te ekrani.
         */
        orders.findOpenAtLocation(table.getLocationId()).stream()
                .filter(o -> tableId.equals(o.getTableId()))
                .filter(o -> o.balanceDue().signum() > 0)
                .findFirst()
                .ifPresent(o -> {
                    throw new IllegalStateException(
                            "Fatura #" + o.getOrderNumber() + " ka mbetje "
                                    + o.balanceDue());
                });

        for (DiningTable merged : tables.findByMergedIntoId(tableId)) {
            merged.release();
            tables.save(merged);
        }

        table.release();
        return tables.save(table);
    }

    @Transactional
    public DiningTable markClean(UUID tableId, UUID tenantId) {
        DiningTable table = requireTable(tableId, tenantId);
        table.markClean();
        return tables.save(table);
    }

    @Transactional
    public DiningTable reserve(UUID tableId, UUID tenantId) {
        DiningTable table = requireTable(tableId, tenantId);
        table.reserve();
        return tables.save(table);
    }

    /** Bashkon një tavolinë me një tjetër për një grup të madh. */
    @Transactional
    public DiningTable merge(UUID tableId, UUID primaryId, UUID tenantId) {
        DiningTable table = requireTable(tableId, tenantId);
        DiningTable primary = requireTable(primaryId, tenantId);

        if (!table.getLocationId().equals(primary.getLocationId())) {
            throw new IllegalArgumentException(
                    "Tavolinat e lokacioneve të ndryshme nuk bashkohen");
        }

        table.mergeInto(primary);

        if (primary.getStatus() != com.pulse.tables.domain.TableStatus.OCCUPIED) {
            primary.occupy(table.getAssignedWaiterId());
            tables.save(primary);
        }

        return tables.save(table);
    }

    @Transactional
    public DiningTable unmerge(UUID tableId, UUID tenantId) {
        DiningTable table = requireTable(tableId, tenantId);
        table.unmerge();
        return tables.save(table);
    }

    @Transactional
    public DiningTable assignWaiter(UUID tableId, UUID tenantId, UUID waiterId) {
        DiningTable table = requireTable(tableId, tenantId);
        table.assignWaiter(waiterId);
        return tables.save(table);
    }

    // ---------------- ndihmëse ----------------

    private DiningTable requireTable(UUID tableId, UUID tenantId) {
        return tables.findByIdAndTenantId(tableId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Tavolina nuk u gjet: " + tableId));
    }

    private Tenant requireTenant(UUID tenantId) {
        return tenants.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Tenant nuk u gjet: " + tenantId));
    }
}