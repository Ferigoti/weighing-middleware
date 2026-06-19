package com.client.service;

import com.client.entity.N4WeightOutbox;
import com.client.entity.RtgConfig;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import org.eclipse.milo.opcua.sdk.client.OpcUaClient;
import org.eclipse.milo.opcua.sdk.client.api.subscriptions.UaMonitoredItem;
import org.eclipse.milo.opcua.sdk.client.api.subscriptions.UaSubscription;
import org.eclipse.milo.opcua.stack.core.AttributeId;
import org.eclipse.milo.opcua.stack.core.types.builtin.NodeId;
import org.eclipse.milo.opcua.stack.core.types.builtin.QualifiedName;
import org.eclipse.milo.opcua.stack.core.types.builtin.unsigned.UInteger;
import org.eclipse.milo.opcua.stack.core.types.enumerated.MonitoringMode;
import org.eclipse.milo.opcua.stack.core.types.enumerated.TimestampsToReturn;
import org.eclipse.milo.opcua.stack.core.types.structured.MonitoredItemCreateRequest;
import org.eclipse.milo.opcua.stack.core.types.structured.MonitoringParameters;
import org.eclipse.milo.opcua.stack.core.types.structured.ReadValueId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import io.vertx.core.Vertx;
import java.util.concurrent.CompletableFuture;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Worker responsável por manter assinaturas (subscriptions) ativas nas tags do CLP.
 * Reage a eventos de finalização de pesagem em tempo real, evitando pooling desnecessário.
 */
@ApplicationScoped
public class OpcUaSubscriptionWorker {

    @Inject
    Vertx vertx;

    private static final Logger log = LoggerFactory.getLogger(OpcUaSubscriptionWorker.class);

    // Garante IDs únicos para cada monitoramento criado na sessão OPC-UA
    private static final AtomicInteger clientHandles = new AtomicInteger(1);

    @Inject
    OpcUaService opcUaService;

    /**
     * Inicializa a escuta de eventos automaticamente no startup da aplicação.
     */
    void onStart(@Observes StartupEvent ev) {
        log.info("Iniciando assinaturas OPC-UA para captura de pesagem...");
        QuarkusTransaction.requiringNew().run(() -> {
            // Busca nativa do Panache filtrando apenas os ativos
            List<RtgConfig> configs = RtgConfig.list("active", true);

            for (RtgConfig config : configs) {
                createSubscriptionForRtg(config);
            }
        });
    }

    public void createSubscriptionForRtg(RtgConfig config) {
        try {
            OpcUaClient client = opcUaService.getClient(config.equipmentCode);
            String physicalAddress = config.tags.get("weighReady");

            if (physicalAddress == null) {
                log.warn("Ignorando assinatura: Tag 'weighReady' não mapeada no banco para o RTG {}", config.equipmentCode);
                return;
            }

            // Flexibiliza a construção do NodeId (suporta índices numéricos ou endereços em string)
            NodeId nodeId = physicalAddress.matches("\\d+")
                    ? new NodeId(config.opcNamespace, Integer.parseInt(physicalAddress))
                    : new NodeId(config.opcNamespace, physicalAddress);

            // Cria a assinatura com intervalo de atualização de 500ms
            UaSubscription subscription = client.getSubscriptionManager().createSubscription(500.0).get();

            ReadValueId readValueId = new ReadValueId(nodeId, AttributeId.Value.uid(), null, QualifiedName.NULL_VALUE);

            MonitoringParameters parameters = new MonitoringParameters(
                    UInteger.valueOf(clientHandles.getAndIncrement()),
                    500.0, null, UInteger.valueOf(10), true
            );

            MonitoredItemCreateRequest request = new MonitoredItemCreateRequest(readValueId, MonitoringMode.Reporting, parameters);
            List<UaMonitoredItem> items = subscription.createMonitoredItems(TimestampsToReturn.Both, List.of(request)).get();

            // Callback disparado sempre que o CLP alterar o valor da tag monitorada
            items.get(0).setValueConsumer((item, value) -> {
                Object rawValue = value.getValue().getValue();

                log.info("DEBUG: Valor recebido na tag weighReady do RTG {}: {} (Tipo: {})",
                        config.equipmentCode, rawValue, rawValue != null ? rawValue.getClass().getSimpleName() : "null");

                // 1. Validação flexível que aceita boolean, string ou número
                String valStr = String.valueOf(rawValue).trim().toLowerCase();
                if ("true".equals(valStr) || "1".equals(valStr)) {
                    log.info("Gatilho weighReady=TRUE detectado no RTG: {}", config.equipmentCode);

                    // Usa o pool de workers oficial do Quarkus (mantém o contexto do banco e configurações)
                    vertx.executeBlocking(() -> {
                        try {
                            processWeightResult(config.equipmentCode);
                        } catch (Throwable t) {
                            log.error("ERRO FATAL NA THREAD DO RTG " + config.equipmentCode, t);
                        }
                        return null;
                    }, false); // false = permite rodar em paralelo se vierem vários ao mesmo tempo
                }
            });

            log.info("Assinatura (Subscription) criada para {} -> {}", config.equipmentCode, physicalAddress);

        } catch (Exception e) {
            log.error("Falha ao assinar tag weighReady no RTG: {}", config.equipmentCode, e);
        }
    }

    /**
     * Executa a coleta final dos dados, persistência e encerramento do ciclo com o equipamento.
     */
    private void processWeightResult(String equipmentCode) {
        try {
            QuarkusTransaction.requiringNew().run(() -> {
                try {
                // 1. Coleta os dados estáticos que acompanham o gatilho
                    Object rawEventId = opcUaService.readTag(equipmentCode, "eventId");
                    Object rawContainerId = opcUaService.readTag(equipmentCode, "containerId");
                    Object rawWeighMode = opcUaService.readTag(equipmentCode, "weighMode");
                    Object rawWeight = opcUaService.readTag(equipmentCode, "weighValue");

                    if (rawEventId == null || rawWeight == null) {
                        throw new IllegalStateException("Dados cruciais (eventId ou weighValue) estão nulos no PLC");
                    }

                    String eventId = String.valueOf(rawEventId);
                    String containerId = String.valueOf(rawContainerId);
                    String weighMode = String.valueOf(rawWeighMode);
                    Double weighValue = Double.valueOf(rawWeight.toString());

                    // 2. Persiste na Outbox para garantir entrega resiliente ao N4
                    N4WeightOutbox outbox = new N4WeightOutbox(eventId, equipmentCode, containerId, weighValue, weighMode);
                    outbox.persist();

                    log.info("Peso do container {} salvo com sucesso na Outbox ({} kg). Status: PENDING", containerId, weighValue);
                    // 3. Handshake com o CLP
                    // Informa que os dados foram lidos com sucesso e libera a máquina para o próximo container
                    opcUaService.writeTag(equipmentCode, "commandAck", true);
                    opcUaService.writeTag(equipmentCode, "weighReady", false);
                    log.info("Handshake concluído no RTG {}: commandAck=true, weighReady=false", equipmentCode);

                } catch (Exception e) {
                    log.error("Erro ao processar e salvar peso do RTG: {}", equipmentCode, e);
                }
            });
        } catch (Throwable t) {
            log.error("Erro estrutural ao tentar abrir transação no banco para o RTG: " + equipmentCode, t);
        }
    }
}