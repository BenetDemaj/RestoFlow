package com.pulse.shared;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Planifikimi i punëve periodike — në praktikë, OutboxPublisher-i.
 *
 * I ndarë nga klasa kryesore që testet ta çaktivizojnë: me planifikuesin
 * aktiv, cikli i 500ms-shit do të përpunonte eventet vetë, në një fill
 * tjetër, dhe testi s'do të dinte kurrë nëse i dërgoi ai apo kodi që po
 * mat. Aty publishPending() thirret drejtpërdrejt.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "pulse.scheduling.enabled", havingValue = "true",
        matchIfMissing = true)
public class SchedulingConfig {
}
