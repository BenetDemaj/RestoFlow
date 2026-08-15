package com.pulse.tax.service;

import com.pulse.tax.domain.TaxRate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Llogarit taksën e një rreshti duke mbledhur normat e juridiksioneve.
 *
 * Dy rregulla që duken teknike por kanë pasoja financiare:
 *
 * 1. RRUMBULLAKIMI NJË HERË, PËR RRESHT. Nëse rrumbullakojmë çdo
 *    juridiksion veç e veç, katër normat prodhojnë deri në katër
 *    gabime qindarkash për rresht — dhe në një muaj ato bëhen shifra
 *    që s'përputhen me deklaratën.
 *
 * 2. TAKSA E PËRBËRË llogaritet mbi bazën që përfshin tashmë taksat
 *    e thjeshta. Kjo nuk është rast teorik: Quebec e ka pasur, dhe
 *    disa distrikte amerikane e kanë ende.
 */
@Component
public class TaxCalculator {

    private static final int TAX_SCALE = 4;

    /** Taksa e një juridiksioni të vetëm mbi një rresht. */
    public record TaxLine(UUID rateId, String level, String name,
                          BigDecimal rate, BigDecimal amount) { }

    /** Rezultati për një rresht: norma e kombinuar, shuma, zbërthimi. */
    public record TaxResult(BigDecimal totalRate, BigDecimal totalAmount,
                            List<TaxLine> lines) {

        public static TaxResult zero() {
            return new TaxResult(BigDecimal.ZERO, BigDecimal.ZERO, List.of());
        }
    }

    /**
     * @param taxable  baza e tatueshme — çmimi pas zbritjes
     * @param rates    të gjitha normat e tenantit, të pafiltruara
     * @param groupId  grupi i taksës së produktit
     */
    public TaxResult calculate(BigDecimal taxable, List<TaxRate> rates, UUID groupId,
                               UUID locationId, String orderType, LocalDate on) {

        if (taxable == null || taxable.signum() <= 0 || groupId == null) {
            return TaxResult.zero();
        }

        List<TaxRate> applicable = rates.stream()
                .filter(r -> groupId.equals(r.getTaxGroupId()))
                .filter(r -> r.appliesTo(locationId, orderType, on))
                // Të thjeshtat para të përbërave: baza e të dytave
                // varet nga rezultati i të parave.
                .sorted(Comparator.comparing(TaxRate::isCompound))
                .toList();

        if (applicable.isEmpty()) {
            return TaxResult.zero();
        }

        List<TaxLine> lines = new ArrayList<>(applicable.size());
        BigDecimal simpleRate = BigDecimal.ZERO;
        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal totalRate = BigDecimal.ZERO;

        for (TaxRate rate : applicable) {
            BigDecimal base = rate.isCompound()
                    ? taxable.add(taxable.multiply(simpleRate))
                    : taxable;

            BigDecimal amount = base.multiply(rate.getRate())
                    .setScale(TAX_SCALE, RoundingMode.HALF_UP);

            lines.add(new TaxLine(rate.getId(), rate.getJurisdictionLevel(),
                    rate.getJurisdictionName(), rate.getRate(), amount));

            totalAmount = totalAmount.add(amount);
            totalRate = totalRate.add(rate.getRate());

            if (!rate.isCompound()) {
                simpleRate = simpleRate.add(rate.getRate());
            }
        }

        return new TaxResult(totalRate, totalAmount, lines);
    }
}