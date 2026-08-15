package com.pulse.reports.service;

import com.pulse.reports.api.DailySummary;
import com.pulse.reports.api.MovementRow;
import com.pulse.reports.api.PaymentBreakdown;
import com.pulse.reports.api.ProductPerformance;
import com.pulse.reports.api.StockReport;
import com.pulse.reports.repository.ReportRepository;
import com.pulse.shared.api.ResourceNotFoundException;
import com.pulse.tenants.domain.Location;
import com.pulse.tenants.repository.LocationRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
public class ReportService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final ReportRepository reports;
    private final LocationRepository locations;

    public ReportService(ReportRepository reports, LocationRepository locations) {
        this.reports = reports;
        this.locations = locations;
    }

    // ---------------- Përmbledhja ditore ----------------

    @Transactional(readOnly = true)
    public DailySummary daily(UUID locationId, UUID tenantId, LocalDate date) {
        Location location = requireLocation(locationId, tenantId);
        LocalDate businessDate = date != null ? date : businessDateNow(location);

        Object[] raw = reports.dailySummary(locationId, businessDate);

        // Query-ja native me një rresht kthehet e mbështjellë në disa versione.
        Object[] r = (raw.length == 1 && raw[0] instanceof Object[] inner) ? inner : raw;

        long orders = num(r[0]).longValue();
        long guests = num(r[1]).longValue();
        BigDecimal gross = num(r[2]);
        BigDecimal discounts = num(r[3]);
        BigDecimal net = num(r[4]);
        BigDecimal tax = num(r[5]);
        BigDecimal tips = num(r[6]);
        BigDecimal cost = num(r[7]);
        boolean complete = r[8] == null || Boolean.TRUE.equals(r[8]);

        return new DailySummary(
                businessDate, orders, guests, gross, discounts, net, tax, tips, cost,
                pct(gross.subtract(cost), gross),
                pct(cost, gross),
                orders == 0
                        ? BigDecimal.ZERO
                        : net.divide(BigDecimal.valueOf(orders), 2, RoundingMode.HALF_UP),
                complete);
    }

    // ---------------- Produktet ----------------

    @Transactional(readOnly = true)
    public List<ProductPerformance> products(UUID locationId, UUID tenantId,
                                             LocalDate from, LocalDate to) {
        requireLocation(locationId, tenantId);

        return reports.productPerformance(locationId, from, to).stream()
                .map(r -> {
                    BigDecimal revenue = num(r[4]);
                    BigDecimal cost = num(r[5]);
                    return new ProductPerformance(
                            toUuid(r[0]),
                            (String) r[1],
                            (String) r[2],
                            num(r[3]),
                            revenue,
                            cost,
                            revenue.subtract(cost),
                            pct(revenue.subtract(cost), revenue),
                            r[6] == null || Boolean.TRUE.equals(r[6]));
                })
                .toList();
    }

    // ---------------- Pagesat ----------------

    @Transactional(readOnly = true)
    public List<PaymentBreakdown> payments(UUID locationId, UUID tenantId, LocalDate date) {
        Location location = requireLocation(locationId, tenantId);
        LocalDate businessDate = date != null ? date : businessDateNow(location);

        // Dita e punës fillon në orën e caktuar të restorantit, jo në mesnatë.
        ZoneId zone = ZoneId.of(location.getTimezone());
        OffsetDateTime from = businessDate.atTime(location.getBusinessDayStart())
                .atZone(zone).toOffsetDateTime();
        OffsetDateTime to = from.plusDays(1);

        return reports.paymentBreakdown(locationId, from, to).stream()
                .map(r -> new PaymentBreakdown(
                        String.valueOf(r[0]), num(r[1]).longValue(), num(r[2]), num(r[3])))
                .toList();
    }

    // ---------------- Stoku ----------------

    @Transactional(readOnly = true)
    public List<StockReport> stock(UUID locationId, UUID tenantId) {
        requireLocation(locationId, tenantId);

        return reports.stockReport(locationId).stream()
                .map(r -> new StockReport(
                        toUuid(r[0]),
                        (String) r[1],
                        (String) r[2],
                        num(r[3]),
                        r[4] == null ? null : num(r[4]),
                        num(r[5]),
                        num(r[6]),
                        String.valueOf(r[7])))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MovementRow> movements(UUID locationId, UUID tenantId,
                                       UUID ingredientId, int days, int limit) {
        requireLocation(locationId, tenantId);
        OffsetDateTime from = OffsetDateTime.now().minusDays(days);
        var page = PageRequest.of(0, limit);

        List<Object[]> rows = ingredientId == null
                ? reports.movementsAll(locationId, from, page)
                : reports.movementsFor(locationId, ingredientId, from, page);

        return rows.stream()
                .map(r -> new MovementRow(
                        toUuid(r[0]),
                        (String) r[1],
                        num(r[2]),
                        String.valueOf(r[3]),
                        r[4] == null ? null : String.valueOf(r[4]),
                        toUuid(r[5]),
                        r[6] == null ? null : num(r[6]),
                        toOffset(r[7])))
                .toList();
    }

    // ---------------- ndihmëse ----------------

    private Location requireLocation(UUID locationId, UUID tenantId) {
        return locations.findByIdAndTenantId(locationId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Lokacioni nuk u gjet: " + locationId));
    }

    private LocalDate businessDateNow(Location location) {
        ZoneId zone = ZoneId.of(location.getTimezone());
        return OffsetDateTime.now()
                .atZoneSameInstant(zone)
                .toLocalDateTime()
                .minusHours(location.getBusinessDayStart().getHour())
                .minusMinutes(location.getBusinessDayStart().getMinute())
                .toLocalDate();
    }

    private static BigDecimal num(Object value) {
        if (value == null) return BigDecimal.ZERO;
        if (value instanceof BigDecimal bd) return bd;
        return new BigDecimal(value.toString());
    }

    private static BigDecimal pct(BigDecimal part, BigDecimal whole) {
        if (whole == null || whole.signum() == 0) return BigDecimal.ZERO;
        return part.divide(whole, 4, RoundingMode.HALF_UP).multiply(HUNDRED);
    }

    /**
     * Postgres e kthen timestamptz herë si Instant, herë si Timestamp,
     * varësisht nga versioni i drejtuesit. Cast-i direkt dështon —
     * prandaj konvertimi bëhet me kontroll tipi.
     */
    private static OffsetDateTime toOffset(Object value) {
        if (value == null) return null;
        if (value instanceof OffsetDateTime odt) return odt;
        if (value instanceof Instant instant) {
            return instant.atOffset(OffsetDateTime.now().getOffset());
        }
        if (value instanceof java.sql.Timestamp ts) {
            return ts.toInstant().atOffset(OffsetDateTime.now().getOffset());
        }
        return OffsetDateTime.parse(value.toString());
    }

    /** UUID-të kthehen si varchar nga query-t native — konvertim i sigurt. */
    private static UUID toUuid(Object value) {
        if (value == null) return null;
        if (value instanceof UUID uuid) return uuid;
        return UUID.fromString(value.toString());
    }
}