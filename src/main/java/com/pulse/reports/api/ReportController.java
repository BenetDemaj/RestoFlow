package com.pulse.reports.api;

import com.pulse.reports.service.ReportService;
import com.pulse.shared.security.CurrentUser;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Raportet janë vetëm për pronarë dhe menaxherë.
 * Kamarieri s'duhet të shohë marzhet dhe kostot.
 */
@RestController
@RequestMapping("/api/v1/reports")
@PreAuthorize("hasAnyRole('OWNER','MANAGER')")
public class ReportController {

    private final ReportService service;

    public ReportController(ReportService service) {
        this.service = service;
    }

    /** Pamja kryesore e dashboard-it. */
    @GetMapping("/daily")
    public DailySummary daily(@RequestParam UUID locationId,
                              @RequestParam(required = false)
                              @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                              CurrentUser user) {
        check(user, locationId);
        return service.daily(locationId, user.tenantId(), date);
    }

    /** Cili produkt sjell më shumë fitim — jo cili shitet më shumë. */
    @GetMapping("/products")
    public List<ProductPerformance> products(
            @RequestParam UUID locationId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            CurrentUser user) {
        check(user, locationId);
        return service.products(locationId, user.tenantId(), from, to);
    }

    /** Barazimi i ditës: sa me kartë, sa me para në dorë. */
    @GetMapping("/payments")
    public List<PaymentBreakdown> payments(
            @RequestParam UUID locationId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            CurrentUser user) {
        check(user, locationId);
        return service.payments(locationId, user.tenantId(), date);
    }

    /** Gjendja e depos me alarme — pamja e mëngjesit. */
    @GetMapping("/stock")
    public List<StockReport> stock(@RequestParam UUID locationId, CurrentUser user) {
        check(user, locationId);
        return service.stock(locationId, user.tenantId());
    }

    /** "Ku më shkuan 3 kg djathë" — rresht për rresht. */
    @GetMapping("/movements")
    public List<MovementRow> movements(
            @RequestParam UUID locationId,
            @RequestParam(required = false) UUID ingredientId,
            @RequestParam(defaultValue = "7") int days,
            @RequestParam(defaultValue = "100") int limit,
            CurrentUser user) {
        check(user, locationId);
        return service.movements(locationId, user.tenantId(), ingredientId, days,
                Math.min(limit, 500));
    }

    private void check(CurrentUser user, UUID locationId) {
        if (!user.canAccessLocation(locationId)) {
            throw new AccessDeniedException("Nuk keni qasje te ky lokacion");
        }
    }
}