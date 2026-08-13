package com.pulse.orders.api;

import com.pulse.orders.service.OrderService;
import com.pulse.shared.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','WAITER','CASHIER')")
    public OrderResponse create(@Valid @RequestBody CreateOrderRequest request,
                                CurrentUser user) {
        if (!user.canAccessLocation(request.locationId())) {
            throw new AccessDeniedException("Nuk keni qasje te ky lokacion");
        }
        return OrderResponse.from(service.create(user.tenantId(), user.userId(), request));
    }

    /** Çasti kur stoku zbritet. */
    @PostMapping("/{id}/send")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','WAITER','CASHIER')")
    public OrderResponse send(@PathVariable UUID id, CurrentUser user) {
        return OrderResponse.from(service.sendToKitchen(id, user.tenantId(), user.userId()));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public OrderResponse cancel(@PathVariable UUID id,
                                @Valid @RequestBody CancelOrderRequest request,
                                CurrentUser user) {
        return OrderResponse.from(
                service.cancel(id, user.tenantId(), user.userId(), request.reason()));
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','CASHIER')")
    public OrderResponse close(@PathVariable UUID id, CurrentUser user) {
        return OrderResponse.from(service.close(id, user.tenantId()));
    }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable UUID id, CurrentUser user) {
        return OrderResponse.from(service.find(id, user.tenantId()));
    }

    /** Pamja e sallës: porositë e hapura të një lokacioni. */
    @GetMapping
    public List<OrderResponse> open(@RequestParam UUID locationId, CurrentUser user) {
        if (!user.canAccessLocation(locationId)) {
            throw new AccessDeniedException("Nuk keni qasje te ky lokacion");
        }
        return service.openAt(locationId).stream()
                .map(OrderResponse::from)
                .toList();
    }
}