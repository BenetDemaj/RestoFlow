package com.pulse.kitchen.service;

import com.pulse.shared.metrics.PulseMetrics;
import com.pulse.shared.tenant.TenantContext;
import com.pulse.tenants.repository.TenantRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Lexon eventet nga outbox dhe i shtyn te ekranet përmes WebSocket.
 *
 * Pse outbox dhe jo dërgim direkt nga OrderService:
 *
 * Eventi shkruhet në TË NJËJTIN transaksion me porosinë. Nëse serveri
 * bie mes ruajtjes dhe dërgimit, eventi mbetet në tabelë dhe dërgohet
 * kur serveri kthehet. Me dërgim direkt, ajo porosi do të humbte
 * rrugën për në kuzhinë pa e vënë re askush.
 *
 * 500ms është kompromisi: mjaftueshëm shpejt sa kuzhinieri ta ndjejë
 * si të menjëhershme, mjaftueshëm rrallë sa të mos ngarkojë databazën.
 *
 * PSE PUNOHET TENANT PAS TENANTI
 *
 * Tabela outbox_events është nën Row-Level Security si çdo tabelë me
 * tenant_id (V14). Një proces i planifikuar s'ka kërkesë HTTP, pra as
 * kontekst tenanti — dhe pa kontekst RLS nuk kthen asnjë rresht. Nuk
 * gabim, nuk përjashtim: thjesht një listë bosh, që duket njësoj si
 * "s'ka punë për të bërë".
 *
 * Prandaj cikli fillon me listën e tenant-ëve dhe pastaj hyn NJË HERË
 * për secilin, me kontekstin e vendosur PARA se të nisë transaksioni.
 * Kjo është kushti që s'mund të shkelet: konteksti duhet të ekzistojë
 * para se të merret lidhja, jo pasi ajo është marrë.
 */
@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final TenantRepository tenants;
    private final OutboxDispatcher dispatcher;
    private final PulseMetrics metrics;

    public OutboxPublisher(TenantRepository tenants, OutboxDispatcher dispatcher,
                           PulseMetrics metrics) {
        this.tenants = tenants;
        this.dispatcher = dispatcher;
        this.metrics = metrics;
    }

    /**
     * PA @Transactional me qëllim.
     *
     * Një transaksion i vetëm rreth gjithçkaje do ta merrte lidhjen këtu,
     * pa kontekst tenanti, dhe çdo runAs i mëvonshëm do të ishte i kotë:
     * TenantContext ndryshon vetëm ThreadLocal-in, ndërsa `app.tenant_id`
     * vendoset një herë të vetme, kur lidhja del nga pool-i.
     */
    @Scheduled(fixedDelay = 500)
    public void publishPending() {
        List<UUID> tenantIds = tenants.findAllIds();

        long backlog = 0;

        for (UUID tenantId : tenantIds) {
            try {
                backlog += TenantContext.runAs(tenantId,
                        () -> dispatcher.publishForTenant(tenantId));
            } catch (Exception e) {
                // Një tenant i prishur nuk i ndalon të tjerët.
                log.warn("Përpunimi i outbox-it dështoi për tenantin {}: {}",
                        tenantId, e.getMessage());
            }
        }

        // Nëse kjo nuk zbret kurrë, publisher-i s'po mban ritmin —
        // dhe kuzhina po merr porositë me vonesë.
        metrics.setOutboxBacklog(backlog);
    }
}
