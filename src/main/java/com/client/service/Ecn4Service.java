package com.client.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.client.dto.Ecn4EventDTO;
import com.client.entity.Ecn4AuditLog;
import com.client.entity.RtgActiveJob;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/**
 * Orquestrador da regra de negócio.
 * Faz a ponte segura entre o ECN4, banco de dados (Travas/Auditoria) e o PLC.
 */
@ApplicationScoped
public class Ecn4Service {

    private static final Logger log = LoggerFactory.getLogger(Ecn4Service.class);

    @Inject
    ObjectMapper objectMapper;

    @Inject
    OpcUaService opcUaService;

    /**
     * Garante que a auditoria seja salva mesmo se a máquina física estiver inacessível.
     */
    @Transactional
    public void processEvent(Ecn4EventDTO payload) {
        String processingStatus = determineStatusByCategory(payload.category());
        String rawJsonPayload = convertPayloadToJson(payload);

        Ecn4AuditLog auditLog = new Ecn4AuditLog(
                payload.equipmentCode(), payload.category(), processingStatus, rawJsonPayload
        );

        try {
            switch (processingStatus) {
                case "WEIGHING_START" -> handleWeighingStart(payload, auditLog);
                case "WEIGHING_STOP", "CANCELED" -> handleJobTermination(payload, auditLog, processingStatus);
                case "IGNORED" -> handleInstructionOnly(payload, auditLog);
                default -> auditLog.registerFailure("Categoria desconhecida recebida: " + payload.category());
            }
        } finally {
            auditLog.persist(); // Salva o rastro independentemente de falhas internas
        }
    }

    /**
     * Categoria 0: Bloqueia a máquina no banco e exige pesagem no PLC.
     */
    private void handleWeighingStart(Ecn4EventDTO payload, Ecn4AuditLog auditLog) {
        RtgActiveJob activeJob = RtgActiveJob.findByEquipment(payload.equipmentCode());

        // Fail-Fast: Impede que dois comandos operem a mesma máquina ao mesmo tempo.
        if (activeJob != null) {
            log.warn("RTG {} já está ocupado (Container: {}). Comando de início rejeitado.", payload.equipmentCode(), activeJob.unitId);
            auditLog.registerFailure("BLOQUEADO: RTG em uso pelo container " + activeJob.unitId);
            return;
        }

        try {
            String eventId = UUID.randomUUID().toString();

            opcUaService.sendJobCommand(payload.equipmentCode(), payload.unit(), eventId, payload.weighingType(), true);

            new RtgActiveJob(payload.equipmentCode(), payload.unit(), "WEIGHING", eventId, payload.weighingType()).persist();
            log.info("Trava de segurança ativada. RTG: {} | Container: {}", payload.equipmentCode(), payload.unit());

        } catch (Exception e) {
            log.error("Falha ao acionar comando no RTG: {}", payload.equipmentCode(), e);
            auditLog.registerFailure("FALHA OPC-UA: " + e.getMessage());
        }
    }

    /**
     * Categorias 1 e 2 (Parar/Cancelar): Limpa o PLC e remove a trava lógica.
     */
    private void handleJobTermination(Ecn4EventDTO payload, Ecn4AuditLog auditLog, String status) {
        RtgActiveJob activeJob = RtgActiveJob.findByEquipment(payload.equipmentCode());

        if (activeJob != null && activeJob.unitId.equals(payload.unit())) {

            opcUaService.sendStopCommand(payload.equipmentCode());
            activeJob.delete();
            log.info("Operação [{}] concluída. Trava removida e máquina resetada: {}", status, payload.equipmentCode());

        } else if (activeJob == null) {
            log.info("Comando [{}] recebido para o container {}. Não havia pesagem ativa para cancelar.", status, payload.unit());
            auditLog.systemMessage = "Apenas informativo. Nenhuma pesagem em andamento.";

        } else {
            String warningMsg = String.format("ALERTA: O RTG %s está processando o container %s, operação de %s ignorada para %s.",
                    payload.equipmentCode(), activeJob.unitId, status, payload.unit());
            log.warn(warningMsg);
            auditLog.registerFailure(warningMsg);
        }
    }

    /**
     * Categoria 3: Atualiza dados na tela sem bloquear a máquina.
     */
    private void handleInstructionOnly(Ecn4EventDTO payload, Ecn4AuditLog auditLog) {
        try {
            String eventId = UUID.randomUUID().toString();

            opcUaService.sendJobCommand(payload.equipmentCode(), payload.unit(), eventId, payload.weighingType(), false);

            log.info("Instrução visual enviada ao RTG: {} | Container: {}", payload.equipmentCode(), payload.unit());
            auditLog.systemMessage = "Sucesso: Dados enviados para a IHM sem gerar trava de operação.";

        } catch (Exception e) {
            log.error("Falha ao enviar instrução visual para o RTG: {}", payload.equipmentCode(), e);
            auditLog.registerFailure("FALHA OPC-UA: " + e.getMessage());
        }
    }

    private String determineStatusByCategory(Integer category) {
        return switch (category) {
            case 0 -> "WEIGHING_START";
            case 1 -> "WEIGHING_STOP";
            case 2 -> "CANCELED";
            case 3 -> "IGNORED";
            default -> "UNKNOWN_CATEGORY";
        };
    }

    private String convertPayloadToJson(Ecn4EventDTO payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            log.error("Falha ao serializar o payload do ECN4", e);
            return "{\"erro\": \"Falha ao serializar o payload original\"}";
        }
    }
}