package com.client.service;

import com.client.entity.RtgConfig;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Mantém a comunicação ativa com os PLCs (Watchdog/Heartbeat).
 * Evita que a automação desarme a máquina por inatividade da rede.
 */
@ApplicationScoped
public class OpcUaHeartbeatWorker {

    private static final Logger log = LoggerFactory.getLogger(OpcUaHeartbeatWorker.class);

    @Inject
    OpcUaService opcUaService;

    // Alterna entre true/false a cada ciclo para simular um pulso elétrico
    private boolean heartbeatState = false;

    /**
     * Envia o pulso a cada 2 segundos para TODOS os equipamentos cadastrados.
     */
    @Scheduled(every = "2s")
    @Transactional
    public void pulseHeartbeat() {

        heartbeatState = !heartbeatState;

        List<RtgConfig> configs = RtgConfig.list("active", true);

        if (configs.isEmpty()) {
            return; // Nenhum equipamento cadastrado, ignora silenciosamente.
        }

        for (RtgConfig config : configs) {
            try {
                boolean currentState = (boolean) opcUaService.readTag(config.equipmentCode, "heartbeat");
                opcUaService.writeTag(config.equipmentCode, "heartbeat", !currentState);
            } catch (Exception e) {
                log.warn("Falha de rede ao enviar Heartbeat para {}. Erro: {}", config.equipmentCode, e.getMessage());
            }
        }
    }
}