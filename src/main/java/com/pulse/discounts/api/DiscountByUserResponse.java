package com.pulse.discounts.api;

import com.pulse.discounts.service.DiscountService.DiscountByUser;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Kush jep më shumë zbritje.
 *
 * Nuk është dëshmi vjedhjeje — një kamarier i mirë mund të zgjidhë më
 * shumë ankesa. Por një person që jep dhjetëfishin e kolegëve, dhe
 * shumicën pa miratim, është pikërisht ajo që menaxheri duhet ta shohë.
 */
public record DiscountByUserResponse(
        UUID userId,
        String fullName,
        long count,
        BigDecimal total,
        long withoutApproval
) {
    public static DiscountByUserResponse from(DiscountByUser d) {
        return new DiscountByUserResponse(
                d.userId(), d.fullName(), d.count(), d.total(), d.withoutApproval());
    }
}