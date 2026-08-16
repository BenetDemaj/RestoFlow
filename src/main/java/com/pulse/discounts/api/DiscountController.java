package com.pulse.discounts.api;

import com.pulse.discounts.service.DiscountService;
import com.pulse.orders.api.OrderResponse;
import com.pulse.shared.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class DiscountController {

    private final DiscountService service;

    public DiscountController(DiscountService service) {
        this.service = service;
    }

    // ---------------- Llojet ----------------

    /** Kamarieri i lexon që të zgjedhë; vetëm pronari i krijon. */
    @GetMapping("/discounts")
    public List<DiscountResponse> list(CurrentUser user) {
        return service.list(user.tenantId()).stream()
                .map(DiscountResponse::from)
                .toList();
    }

    @PostMapping("/discounts")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public DiscountResponse create(@Valid @RequestBody CreateDiscountRequest request,
                                   CurrentUser user) {
        return DiscountResponse.from(service.create(
                user.tenantId(), request.name(), request.discountType(),
                request.value(), request.scopeOrDefault(),
                request.approvalRequired(), request.reasonRequired(),
                request.maxAmount()));
    }

    // ---------------- Zbatimi ----------------

    @PostMapping("/orders/{orderId}/discounts")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','CASHIER','WAITER')")
    public OrderResponse apply(@PathVariable UUID orderId,
                               @Valid @RequestBody ApplyDiscountRequest request,
                               CurrentUser user) {
        // Nëse e zbaton vetë një menaxher, miratimi konsiderohet i dhënë.
        boolean isManager = user.hasRole("OWNER") || user.hasRole("MANAGER");

        return OrderResponse.from(service.apply(
                user.tenantId(), orderId, request.discountId(),
                request.orderItemId(), request.reason(),
                user.userId(), request.approvedBy(), isManager));
    }

    @GetMapping("/orders/{orderId}/discounts")
    public List<AppliedDiscountResponse> forOrder(@PathVariable UUID orderId,
                                                  CurrentUser user) {
        return service.forOrder(orderId).stream()
                .map(AppliedDiscountResponse::from)
                .toList();
    }

    /** Heqja vetëm nga menaxherët — përndryshe gjurma fshihet lehtë. */
    @DeleteMapping("/orders/{orderId}/discounts/{discountId}")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public OrderResponse remove(@PathVariable UUID orderId,
                                @PathVariable UUID discountId,
                                CurrentUser user) {
        return OrderResponse.from(service.remove(user.tenantId(), orderId, discountId));
    }

    // ---------------- Raporti ----------------

    @GetMapping("/reports/discounts")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public List<DiscountByUserResponse> byUser(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            CurrentUser user) {

        OffsetDateTime start = from.atStartOfDay().atOffset(ZoneOffset.UTC);
        OffsetDateTime end = to.plusDays(1).atStartOfDay().atOffset(ZoneOffset.UTC);

        return service.byUser(user.tenantId(), start, end).stream()
                .map(DiscountByUserResponse::from)
                .toList();
    }
}