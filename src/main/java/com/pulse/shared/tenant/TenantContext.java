package com.pulse.shared.tenant;

import java.util.UUID;

/**
 * Tenanti i kërkesës aktuale, i mbajtur për fillin e ekzekutimit.
 *
 * Vendoset nga filtri i sigurisë sapo token-i verifikohet, dhe lexohet
 * nga TenantAwareDataSource kur merret një lidhje me databazën.
 *
 * ScopedValue do të ishte më i pastër se ThreadLocal në Java 25, por
 * kërkon që i gjithë zinxhiri i thirrjeve të kalojë brenda një bind() —
 * gjë që s'kontrollohet nga ne kur Spring dhe Hikari janë në mes.
 * Me virtual threads, ThreadLocal mbetet i sigurt: çdo kërkesë ka
 * fillin e vet, dhe pastrimi bëhet gjithmonë në finally.
 */
public final class TenantContext {

    private static final ThreadLocal<UUID> CURRENT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void set(UUID tenantId) {
        CURRENT.set(tenantId);
    }

    public static UUID get() {
        return CURRENT.get();
    }

    public static void clear() {
        CURRENT.remove();
    }

    /**
     * Ekzekuton diçka në emër të një tenanti të caktuar.
     *
     * Përdoret nga procese që s'kanë kërkesë HTTP — publisher-i i
     * outbox-it, punët e planifikuara — sepse edhe ato duhet të kenë
     * kontekst, përndryshe RLS do t'i bllokonte.
     */
    public static <T> T runAs(UUID tenantId, java.util.function.Supplier<T> action) {
        UUID previous = CURRENT.get();
        try {
            CURRENT.set(tenantId);
            return action.get();
        } finally {
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        }
    }

    public static void runAs(UUID tenantId, Runnable action) {
        runAs(tenantId, () -> {
            action.run();
            return null;
        });
    }
}