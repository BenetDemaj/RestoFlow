package com.pulse.orders.service;

import com.pulse.inventory.service.RecipeResolver.OrderLine;
import com.pulse.inventory.service.StockService;
import com.pulse.menu.domain.Modifier;
import com.pulse.menu.domain.Product;
import com.pulse.menu.domain.ProductVariant;
import com.pulse.menu.repository.ModifierGroupRepository;
import com.pulse.menu.repository.ProductRepository;
import com.pulse.orders.api.CreateOrderRequest;
import com.pulse.orders.domain.LineCost;
import com.pulse.orders.domain.Order;
import com.pulse.orders.domain.OrderItem;
import com.pulse.orders.domain.OrderItemModifier;
import com.pulse.orders.domain.OrderItemStatus;
import com.pulse.orders.domain.OrderItemTax;
import com.pulse.orders.domain.OutboxEvent;
import com.pulse.orders.repository.OrderCounterRepository;
import com.pulse.orders.repository.OrderRepository;
import com.pulse.orders.repository.OutboxRepository;
import com.pulse.shared.api.ResourceNotFoundException;
import com.pulse.shared.metrics.PulseMetrics;
import com.pulse.tax.domain.TaxGroup;
import com.pulse.tax.domain.TaxRate;
import com.pulse.tax.repository.TaxGroupRepository;
import com.pulse.tax.repository.TaxRateRepository;
import com.pulse.tax.service.TaxCalculator;
import com.pulse.tenants.domain.Location;
import com.pulse.tenants.domain.Tenant;
import com.pulse.tenants.repository.LocationRepository;
import com.pulse.tenants.repository.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class OrderService {

    private final OrderRepository orders;
    private final OrderCounterRepository counters;
    private final OutboxRepository outbox;
    private final ProductRepository products;
    private final ModifierGroupRepository modifierGroups;
    private final LocationRepository locations;
    private final TenantRepository tenants;
    private final StockService stock;
    private final TaxCalculator taxCalculator;
    private final TaxRateRepository taxRates;
    private final TaxGroupRepository taxGroups;
    private final PulseMetrics metrics;

    public OrderService(OrderRepository orders, OrderCounterRepository counters,
                        OutboxRepository outbox, ProductRepository products,
                        ModifierGroupRepository modifierGroups,
                        LocationRepository locations, TenantRepository tenants,
                        StockService stock, TaxCalculator taxCalculator,
                        TaxRateRepository taxRates, TaxGroupRepository taxGroups,
                        PulseMetrics metrics) {
        this.orders = orders;
        this.counters = counters;
        this.outbox = outbox;
        this.products = products;
        this.modifierGroups = modifierGroups;
        this.locations = locations;
        this.tenants = tenants;
        this.stock = stock;
        this.taxCalculator = taxCalculator;
        this.taxRates = taxRates;
        this.taxGroups = taxGroups;
        this.metrics = metrics;
    }

    /**
     * KRIJIMI I POROSISË.
     *
     * Idempotenca: nëse handheld-i e ritenton pas një ndërprerjeje,
     * kthejmë porosinë ekzistuese në vend që të krijojmë dublikatë.
     */
    @Transactional
    public Order create(UUID tenantId, UUID userId, CreateOrderRequest request) {

        if (request.idempotencyKey() != null) {
            Optional<Order> existing = orders.findByTenantIdAndIdempotencyKey(
                    tenantId, request.idempotencyKey());
            if (existing.isPresent()) {
                Order found = existing.get();
                initialize(found);
                return found;
            }
        }

        Location location = locations.findByIdAndTenantId(request.locationId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Lokacioni nuk u gjet: " + request.locationId()));

        Tenant tenant = tenants.getReferenceById(tenantId);

        // Dita e punës nga ora e restorantit, jo e serverit.
        LocalDate businessDate = businessDateFor(location);

        long number = counters.nextNumber(location.getId(), businessDate);

        UUID orderId = request.orderId() != null ? request.orderId() : UUID.randomUUID();

        Order order = new Order(orderId, tenant, location.getId(),
                number, businessDate, userId);
        order.setTable(request.tableId(), request.guestCount());
        order.setOrderType(request.orderType());
        order.setOfflineMetadata(request.clientCreatedAt(), request.deviceId(),
                request.idempotencyKey());

        buildItems(tenant, tenantId, order, request);

        order.recalculate();
        Order saved = orders.save(order);
        initialize(saved);

        metrics.orderCreated();
        return saved;
    }

    /**
     * Ngarkon artikujt dhe modifikuesit BRENDA transaksionit.
     * Pa këtë, serializimi te controller-i dështon me
     * LazyInitializationException — open-in-view është i çaktivizuar.
     */
    private void initialize(Order order) {
        order.getItems().forEach(item -> item.getModifiers().size());
    }

    /**
     * Një query për produktet, një për modifikuesit, një për normat e
     * taksave — pavarësisht sa artikuj ka porosia.
     */
    private void buildItems(Tenant tenant, UUID tenantId, Order order,
                            CreateOrderRequest request) {

        List<UUID> productIds = request.items().stream()
                .map(CreateOrderRequest.ItemRequest::productId)
                .distinct()
                .toList();

        Map<UUID, Product> productsById = products.findAllById(productIds).stream()
                .filter(p -> p.getTenant().getId().equals(tenantId))
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        Map<UUID, Modifier> modifiersById = loadMenuModifiers(tenantId, request);

        // Normat ngarkohen NJË herë për të gjithë porosinë, jo për rresht.
        List<TaxRate> rates = taxRates.findActiveForTenant(tenantId);
        UUID defaultGroupId = taxGroups.findByTenantIdAndDefaultGroupTrue(tenantId)
                .map(TaxGroup::getId)
                .orElse(null);
        LocalDate businessDate = order.getBusinessDate();

        for (var itemRequest : request.items()) {
            Product product = productsById.get(itemRequest.productId());
            if (product == null) {
                throw new ResourceNotFoundException(
                        "Produkti nuk u gjet: " + itemRequest.productId());
            }

            ProductVariant variant = null;
            if (itemRequest.variantId() != null) {
                variant = product.getVariants().stream()
                        .filter(v -> v.getId().equals(itemRequest.variantId()))
                        .findFirst()
                        .orElseThrow(() -> new ResourceNotFoundException(
                                "Varianti nuk u gjet: " + itemRequest.variantId()));
            }

            OrderItem item = new OrderItem(
                    tenant, order,
                    product.getId(),
                    variant == null ? null : variant.getId(),
                    product.getName(),                    // SNAPSHOT
                    variant == null ? null : variant.getName(),
                    product.priceFor(variant),            // SNAPSHOT
                    itemRequest.quantity(),
                    product.getPrepStationId(),
                    itemRequest.note(),
                    itemRequest.clientItemKey());

            if (itemRequest.modifierIds() != null) {
                for (UUID modifierId : itemRequest.modifierIds()) {
                    Modifier modifier = modifiersById.get(modifierId);
                    if (modifier == null) {
                        throw new ResourceNotFoundException(
                                "Modifikuesi nuk u gjet: " + modifierId);
                    }
                    item.addModifier(new OrderItemModifier(
                            tenant, item, modifier.getId(),
                            modifier.getName(),           // SNAPSHOT
                            modifier.getPriceDelta(), 1));
                }
            }

            item.recalculate();

            // Taksa llogaritet mbi bazën pas modifikuesve dhe zbritjes.
            UUID groupId = product.getTaxGroupId() != null
                    ? product.getTaxGroupId() : defaultGroupId;

            var tax = taxCalculator.calculate(
                    item.getLineTotal(), rates, groupId,
                    order.getLocationId(), order.getOrderType(), businessDate);

            item.applyTax(tax.totalRate(), tax.totalAmount(),
                    tax.lines().stream()
                            .map(l -> new OrderItemTax(
                                    tenant, item, l.rateId(), l.level(),
                                    l.name(), l.rate(), l.amount()))
                            .toList());

            order.addItem(item);
        }
    }

    private Map<UUID, Modifier> loadMenuModifiers(UUID tenantId, CreateOrderRequest request) {
        Set<UUID> ids = new HashSet<>();
        for (var item : request.items()) {
            if (item.modifierIds() != null) {
                ids.addAll(item.modifierIds());
            }
        }
        if (ids.isEmpty()) {
            return Map.of();
        }
        return modifierGroups.findAllWithModifiers(tenantId).stream()
                .flatMap(g -> g.getModifiers().stream())
                .filter(m -> ids.contains(m.getId()))
                .collect(Collectors.toMap(Modifier::getId, Function.identity(), (a, b) -> a));
    }

    /**
     * DËRGIMI NË KUZHINË — rruga e nxehtë e gjithë sistemit.
     *
     * Matja mbështjell të gjithë veprimin, sepse objektivi ynë ishte
     * nga shtypja e "dërgo" deri te eventi për KDS: nën 300ms.
     * Percentili 95 i kësaj metrike është shifra që e dëshmon.
     */
    @Transactional
    public Order sendToKitchen(UUID orderId, UUID tenantId, UUID userId) {
        return metrics.timeOrderSend(() -> doSendToKitchen(orderId, tenantId, userId));
    }

    /**
     * Të katërta ndodhin brenda TË NJËJTIT transaksion:
     *   1. Porosia kalon në status SENT
     *   2. Stoku zbritet sipas recetave ose lidhjes direkte
     *   3. Kostoja ngrihet për çdo rresht
     *   4. Eventi shkruhet për KDS-në
     */
    private Order doSendToKitchen(UUID orderId, UUID tenantId, UUID userId) {

        Order order = orders.findByIdWithItems(orderId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Porosia nuk u gjet: " + orderId));
        fetchOrderModifiers(List.of(order));

        if (!order.markSent()) {
            return order;   // tashmë e dërguar — mos e zbrit stokun dy herë
        }

        List<OrderItem> active = order.getItems().stream()
                .filter(i -> i.getStatus() != OrderItemStatus.VOID)
                .toList();

        Map<UUID, UUID> stockLinkByProduct = stockLinks(tenantId, active);

        List<OrderLine> lines = active.stream()
                .map(i -> new OrderLine(
                        i.getId(),
                        i.getProductId(),
                        i.getVariantId(),
                        stockLinkByProduct.get(i.getProductId()),
                        i.getModifiers().stream()
                                .map(OrderItemModifier::getModifierId)
                                .toList(),
                        i.getQuantity()))
                .toList();

        var consumption = stock.consumeForOrder(
                tenantId, order.getLocationId(), order.getId(), userId, lines);

        Map<UUID, LineCost> costByLine = new HashMap<>();
        for (var line : consumption.lines()) {
            if (line.resolved()) {
                costByLine.put(line.lineId(), LineCost.costed(line.cost()));
            } else {
                costByLine.put(line.lineId(), LineCost.noRecipe());
                // Produkt pa recetë: marzhi i raportuar do të jetë i pjesshëm.
                metrics.costUnknown();
            }
        }
        order.applyCosts(costByLine);

        outbox.save(new OutboxEvent(
                tenantId, "ORDER", order.getId(), "OrderSent",
                """
                {"orderId":"%s","orderNumber":%d,"locationId":"%s","itemCount":%d}
                """.formatted(order.getId(), order.getOrderNumber(),
                        order.getLocationId(), lines.size())));

        return orders.save(order);
    }

    /** Një query: cilat produkte të kësaj porosie lidhen direkt me stok. */
    private Map<UUID, UUID> stockLinks(UUID tenantId, List<OrderItem> items) {
        List<UUID> productIds = items.stream()
                .map(OrderItem::getProductId)
                .distinct()
                .toList();

        if (productIds.isEmpty()) {
            return Map.of();
        }

        return products.findAllById(productIds).stream()
                .filter(p -> p.getTenant().getId().equals(tenantId))
                .filter(p -> p.isStockItem() && p.getStockIngredientId() != null)
                .collect(Collectors.toMap(Product::getId, Product::getStockIngredientId));
    }

    @Transactional
    public Order cancel(UUID orderId, UUID tenantId, UUID userId, String reason) {
        Order order = orders.findByIdWithItems(orderId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Porosia nuk u gjet: " + orderId));
        fetchOrderModifiers(List.of(order));

        if (order.isSent()) {
            stock.reverseForOrder(tenantId, order.getLocationId(), order.getId(), userId);
        }

        order.cancel(userId, reason);

        outbox.save(new OutboxEvent(
                tenantId, "ORDER", order.getId(), "OrderCancelled",
                """
                {"orderId":"%s","reason":"%s"}
                """.formatted(order.getId(), reason == null ? "" : reason)));

        metrics.orderCancelled();
        return orders.save(order);
    }

    @Transactional
    public Order close(UUID orderId, UUID tenantId) {
        Order order = orders.findByIdWithItems(orderId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Porosia nuk u gjet: " + orderId));
        fetchOrderModifiers(List.of(order));
        order.close();
        return orders.save(order);
    }

    @Transactional(readOnly = true)
    public List<Order> openAt(UUID locationId) {
        List<Order> found = orders.findOpenAtLocation(locationId);
        fetchOrderModifiers(found);
        return found;
    }

    @Transactional(readOnly = true)
    public Order find(UUID orderId, UUID tenantId) {
        Order order = orders.findByIdWithItems(orderId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Porosia nuk u gjet: " + orderId));
        fetchOrderModifiers(List.of(order));
        return order;
    }

    /**
     * Mbush modifikuesit me një query të dytë.
     * Hibernate nuk lejon JOIN FETCH mbi dy koleksione njëherësh.
     */
    private void fetchOrderModifiers(List<Order> orderList) {
        if (orderList.isEmpty()) {
            return;
        }
        orders.fetchModifiers(orderList.stream().map(Order::getId).toList());
    }

    /**
     * Dita e punës nuk fillon në mesnatë: porosia e orës 01:30
     * i takon mbrëmjes së kaluar.
     */
    private LocalDate businessDateFor(Location location) {
        ZoneId zone = ZoneId.of(location.getTimezone());
        return OffsetDateTime.now()
                .atZoneSameInstant(zone)
                .toLocalDateTime()
                .minusHours(location.getBusinessDayStart().getHour())
                .minusMinutes(location.getBusinessDayStart().getMinute())
                .toLocalDate();
    }
}