package com.client.service;

import com.client.client.N4RestClient;
import com.client.entity.N4WeightOutbox;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Worker despachante (Outbox Pattern).
 * Varre o banco em busca de pesagens retidas e tenta enviá-las de forma persistente.
 */
@ApplicationScoped
public class N4OutboxScheduler {

    private static final Logger log = LoggerFactory.getLogger(N4OutboxScheduler.class);

    @Inject
    @RestClient
    N4RestClient n4RestClient;

    /**
     * Roda a cada 5 segundos buscando registros pendentes no banco.
     */
    @Scheduled(every = "5s")
    @Transactional
    public void processPendingWeights() {
        List<N4WeightOutbox> pendingRecords = N4WeightOutbox.find("status", N4WeightOutbox.Status.PENDING).list();

        if (pendingRecords.isEmpty()) {
            return;
        }

        for (N4WeightOutbox record : pendingRecords) {
            try {
                Map<String, Object> payload = buildPayload(record);

                n4RestClient.sendWeight(payload);

                // Marca como enviado apenas se não ocorrer exceção no disparo REST
                record.markAsSent();
                record.persist();

                log.info("✅ Peso enviado ao N4 com sucesso: Container {}", record.containerId);

            } catch (Exception e) {
                log.error("❌ Falha ao enviar peso para o N4 (Container {}). Tentando novamente no próximo ciclo. Erro: {}",
                        record.containerId, e.getMessage());
            }
        }
    }

    /**
     * Formata o JSON exato exigido pelo ECN4 na entrega.
     */
    private Map<String, Object> buildPayload(N4WeightOutbox record) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("eventId", record.eventId);
        payload.put("codeEquip", record.equipmentCode);
        payload.put("containerId", record.containerId);
        payload.put("weighValue", record.weighValue);
        payload.put("timestamp", record.createdAt.toString());
        payload.put("weighMode", record.weighMode);
        payload.put("source", "SV-JAVA");

        return payload;
    }
}