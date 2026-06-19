package com.client.service;

import com.client.entity.RtgConfig;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.milo.opcua.sdk.client.OpcUaClient;
import org.eclipse.milo.opcua.sdk.client.api.config.OpcUaClientConfigBuilder;
import org.eclipse.milo.opcua.stack.core.types.builtin.DataValue;
import org.eclipse.milo.opcua.stack.core.types.builtin.NodeId;
import org.eclipse.milo.opcua.stack.core.types.builtin.Variant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.milo.opcua.stack.client.DiscoveryClient;
import org.eclipse.milo.opcua.stack.core.types.structured.EndpointDescription;
import java.util.List;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Serviço responsável por toda a comunicação industrial OPC-UA.
 * Resolve dinamicamente IPs, Certificados e Tags buscando no banco de dados.
 */
@ApplicationScoped
public class OpcUaService {

    private static final Logger log = LoggerFactory.getLogger(OpcUaService.class);

    // Cache em memória para não recriar a conexão a cada comando
    private final Map<String, OpcUaClient> clients = new ConcurrentHashMap<>();

    /**
     * Pega a conexão ativa do cache ou cria uma nova de forma segura (thread-safe).
     */
    public OpcUaClient getClient(String equipmentCode) {
        return clients.computeIfAbsent(equipmentCode, this::createAndConnectClient);
    }

    private OpcUaClient createAndConnectClient(String equipmentCode) {
        RtgConfig config = RtgConfig.findByEquipment(equipmentCode);
        if (config == null) {
            throw new IllegalArgumentException("RTG não configurado no banco de dados: " + equipmentCode);
        }

        try {
            // 1. Busca os endpoints disponíveis no PLC alvo
            List<EndpointDescription> endpoints = DiscoveryClient.getEndpoints(config.opcEndpoint).get();

            // 2. Filtra pelo endpoint que bate com a política de segurança do banco (ex: Basic256Sha256)
            EndpointDescription endpoint = endpoints.stream()
                    .filter(e -> e.getSecurityPolicyUri().endsWith(config.securityPolicy))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("Nenhum endpoint OPC-UA aceita a política de segurança: " + config.securityPolicy));

            // 3. Inicializa o construtor da configuração da forma correta
            OpcUaClientConfigBuilder configBuilder = new OpcUaClientConfigBuilder()
                    .setEndpoint(endpoint)
                    .setApplicationName(org.eclipse.milo.opcua.stack.core.types.builtin.LocalizedText.english("Middleware ECN4"))
                    .setApplicationUri("urn:client:middleware:client");

            // 4. Se o banco possuir certificado criptografado, injeta no construtor
            if (config.keystoreBase64 != null && config.keystorePassword != null) {
                byte[] keystoreBytes = java.util.Base64.getDecoder().decode(config.keystoreBase64);

                java.security.KeyStore keyStore = java.security.KeyStore.getInstance("PKCS12");
                keyStore.load(new java.io.ByteArrayInputStream(keystoreBytes), config.keystorePassword.toCharArray());

                String alias = keyStore.aliases().nextElement();
                java.security.cert.X509Certificate certificate = (java.security.cert.X509Certificate) keyStore.getCertificate(alias);
                java.security.PrivateKey privateKey = (java.security.PrivateKey) keyStore.getKey(alias, config.keystorePassword.toCharArray());

                configBuilder.setCertificate(certificate);
                configBuilder.setKeyPair(new java.security.KeyPair(certificate.getPublicKey(), privateKey));
            }

            // 5. Cria o cliente e finaliza a conexão
            OpcUaClient client = OpcUaClient.create(configBuilder.build());
            client.connect().get();
            return client;

        } catch (Exception e) {
            throw new IllegalStateException("Falha ao conectar via OPC-UA com o equipamento: " + equipmentCode, e);
        }
    }

    public Object readTag(String equipmentCode, String logicalName) {
        NodeId nodeId = buildNodeId(equipmentCode, logicalName);

        try {
            OpcUaClient client = getClient(equipmentCode);
            DataValue value = client.readValue(0, org.eclipse.milo.opcua.stack.core.types.enumerated.TimestampsToReturn.Neither, nodeId).get();
            return value.getValue().getValue();
        } catch (Exception e) {
            throw new IllegalStateException("Erro ao ler tag física: " + nodeId.getIdentifier(), e);
        }
    }

    public void writeTag(String equipmentCode, String logicalName, Object value) {
        NodeId nodeId = buildNodeId(equipmentCode, logicalName);

        try {
            OpcUaClient client = getClient(equipmentCode);
            Variant variant = new Variant(value);
            DataValue dataValue = new DataValue(variant, null, null);

            // Armazena o retorno para checar se a escrita foi aceita
            org.eclipse.milo.opcua.stack.core.types.builtin.StatusCode statusCode = client.writeValue(nodeId, dataValue).get();

            if (!statusCode.isGood()) {
                throw new IllegalStateException("O CLP rejeitou a escrita na tag '" + nodeId.getIdentifier() +
                        "'. Status OPC-UA: " + statusCode);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Erro de rede/comunicação ao tentar escrever na tag: " + nodeId.getIdentifier(), e);
        }
    }

    /**
     * Inicia a operação no equipamento, repassando os dados do container.
     */
    public void sendJobCommand(String equipmentCode, String containerId, String eventId, String weighMode, boolean weighRequired) {
        try {
            writeTag(equipmentCode, "rtgId", equipmentCode);
            writeTag(equipmentCode, "containerId", containerId);
            writeTag(equipmentCode, "eventId", eventId);
            writeTag(equipmentCode, "weighMode", weighMode);
            writeTag(equipmentCode, "commandTimestamp", OffsetDateTime.now(ZoneId.of("America/Sao_Paulo")).toString());

            writeTag(equipmentCode, "activeJob", true);
            writeTag(equipmentCode, "weighRequired", weighRequired);

            log.info("Comando OPC-UA enviado -> RTG: {} | Container: {} | Exige Pesagem: {}",
                    equipmentCode, containerId, weighRequired);
        } catch (Exception e) {
            log.error("Falha de I/O ao escrever OPC-UA no RTG: {}", equipmentCode, e);
            throw new IllegalStateException("Falha na comunicação industrial", e);
        }
    }

    /**
     * Reseta a IHM do operador e aborta processos em andamento.
     */
    public void sendStopCommand(String equipmentCode) {
        try {
            writeTag(equipmentCode, "rtgId", "");
            writeTag(equipmentCode, "containerId", "");
            writeTag(equipmentCode, "eventId", "");
            writeTag(equipmentCode, "weighMode", "");
            writeTag(equipmentCode, "commandTimestamp", "");

            writeTag(equipmentCode, "activeJob", false);
            writeTag(equipmentCode, "weighRequired", false);

            log.info("Comando de STOP/Reset enviado -> RTG: {}", equipmentCode);
        } catch (Exception e) {
            log.error("Falha ao enviar comando de Reset para o RTG: {}", equipmentCode, e);
            throw new IllegalStateException("Falha na comunicação industrial ao tentar parar a máquina", e);
        }
    }

    /**
     * Helper que resolve endereços do banco.
     * Mapeado exclusivamente para tags do tipo String (s=).
     */
    private NodeId buildNodeId(String equipmentCode, String logicalName) {
        RtgConfig config = RtgConfig.findByEquipment(equipmentCode);
        if (config == null) {
            throw new IllegalArgumentException("RTG não configurado no banco de dados: " + equipmentCode);
        }

        String physicalAddress = config.tags.get(logicalName);
        if (physicalAddress == null) {
            throw new IllegalArgumentException("Tag lógica não mapeada no banco de dados: " + logicalName);
        }

        return new NodeId(config.opcNamespace, physicalAddress);
    }
}