package com.pulse.shared.metrics;

import io.micrometer.core.aop.TimedAspect;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.config.MeterFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MetricsConfig {

    /** Aktivizon @Timed mbi metodat e shërbimeve. */
    @Bean
    public TimedAspect timedAspect(MeterRegistry registry) {
        return new TimedAspect(registry);
    }

    /**
     * Mbron nga shpërthimi i kardinalitetit.
     *
     * Çdo kombinim etiketash krijon një seri të re kohore. Nëse dikush
     * shton pa dashje `tenantId` ose `orderId` si etiketë, me 1000
     * restorante dhe mijëra porosi kjo bëhen miliona seri — dhe
     * Prometheus bie përpara aplikacionit.
     *
     * Filtri zbatohet direkt mbi regjistrin, jo me MeterRegistryCustomizer:
     * ajo klasë ndryshoi paketë në Spring Boot 4.
     */
    @Bean
    public MeterFilter uriCardinalityGuard() {
        return MeterFilter.maximumAllowableTags(
                "http.server.requests", "uri", 100, MeterFilter.deny());
    }
}