package com.client.controller;

import com.client.dto.RtgConfigRequest;
import com.client.entity.RtgConfig;
import com.client.service.OpcUaSubscriptionWorker;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.enums.ParameterIn;
import org.eclipse.microprofile.openapi.annotations.parameters.Parameter;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.ExampleObject;
import org.eclipse.microprofile.openapi.annotations.parameters.RequestBody;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

@Path("/api/v1/config/rtgs")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "1. Configuração de Equipamentos", description = "Gerenciamento de conexões OPC UA e credenciais das máquinas (RTGs)")
public class RtgConfigController {

    private static final Logger log = LoggerFactory.getLogger(RtgConfigController.class);

    @Inject
    OpcUaSubscriptionWorker subscriptionWorker;

    @POST
    @Transactional
    @Parameter(
            name = "x-api-key",
            in = ParameterIn.HEADER,
            required = true,
            example = "valor-da-chave"
    )
    @Operation(
            summary = "Cadastra ou atualiza um RTG",
            description = """
        É necessário enviar o header `x-api-key` com a chave de autenticação.
        
        Não é necessário enviar parâmetros.
        
        Permite Atualização Parcial: Se o equipamento já existir e você enviar apenas alguns campos (ex: active: false), os outros dados serão preservados no banco.
        """
    )
    @APIResponse(
            responseCode = "201",
            description = "RTG configurado/atualizado com sucesso",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, examples = {
                    @ExampleObject(name = "Sucesso", value = """
            {
                "message": "RTG configurado com sucesso.",
                "equipment": "RTG-18"
            }
            """)
            })
    )
    @APIResponse(
            responseCode = "400",
            description = "Campos obrigatórios ausentes",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, examples = {
                    @ExampleObject(name = "Erro de Validação", value = """
            {
                "error": "O campo equipmentCode é obrigatório."
            }
            """)
            })
    )
    public Response createOrUpdateRtg(
            @RequestBody(
                    required = true,
                    description = "Payload de configuração do RTG"
            ) RtgConfigRequest dto
    ) {
        if (dto.equipmentCode() == null || dto.equipmentCode().isBlank()) {
            return buildBadRequest("O campo equipmentCode é obrigatório.");
        }

        // 1. Busca o equipamento para saber se é Criação ou Atualização
        RtgConfig config = RtgConfig.findByEquipment(dto.equipmentCode());
        boolean isNew = (config == null);

        if (isNew) {
            config = new RtgConfig();
            config.equipmentCode = dto.equipmentCode();

            // opcEndpoint só é estritamente obrigatório se o RTG for novo
            if (dto.opcEndpoint() == null || dto.opcEndpoint().isBlank()) {
                return buildBadRequest("O campo opcEndpoint é obrigatório para criar um novo RTG.");
            }
        }

        // 2. Atualização Parcial (Só aplica se o campo vier no JSON)
        if (dto.opcEndpoint() != null) {
            config.opcEndpoint = dto.opcEndpoint();
        }

        if (dto.opcNamespace() != null) {
            config.opcNamespace = dto.opcNamespace();
        } else if (isNew) {
            config.opcNamespace = 3; // Default apenas para criação
        }

        if (dto.securityPolicy() != null) {
            config.securityPolicy = dto.securityPolicy();
        } else if (isNew) {
            config.securityPolicy = "Basic256Sha256"; // Default apenas para criação
        }

        if (dto.keystorePassword() != null) {
            config.keystorePassword = dto.keystorePassword();
        }
        if (dto.keystoreBase64() != null) {
            config.keystoreBase64 = dto.keystoreBase64();
        }

        if (dto.active() != null) {
            config.active = dto.active();
        } else if (isNew) {
            config.active = true; // Default apenas para criação
        }

        // 3. Protege as tags: Só gera do zero se for novo ou estiver vazio.
        // Se for um update, não apaga as tags já customizadas no banco.
        if (isNew || config.tags == null || config.tags.isEmpty()) {
            config.tags = new HashMap<>();
            config.tags.putAll(generateDefaultTags());
        }

        // 4. Persiste as alterações no banco de dados
        config.persist();

        // 5. Inicia conexão ou apenas loga
        if (config.active) {
            subscriptionWorker.createSubscriptionForRtg(config);
        } else {
            log.info("RTG {} salvo como INATIVO. Nenhuma conexão OPC UA foi iniciada.", config.equipmentCode);
        }

        return Response.status(Response.Status.CREATED)
                .entity(Map.of(
                        "message", isNew ? "RTG criado com sucesso." : "RTG atualizado com sucesso.",
                        "equipment", dto.equipmentCode()
                ))
                .build();
    }

    private Response buildBadRequest(String logMessage) {
        return Response.status(Response.Status.BAD_REQUEST)
                .entity(Map.of("error", logMessage))
                .build();
    }

    private Map<String, String> generateDefaultTags() {
        Map<String, String> tags = new HashMap<>();
        tags.put("rtgId", "RT_OPC_PESAGEM_Data.rtgId");
        tags.put("containerId", "RT_OPC_PESAGEM_Data.containerId");
        tags.put("eventId", "RT_OPC_PESAGEM_Data.eventId");
        tags.put("weighMode", "RT_OPC_PESAGEM_Data.weighMode");
        tags.put("commandTimestamp", "RT_OPC_PESAGEM_Data.commandTimestamp");
        tags.put("heartbeat", "RT_OPC_PESAGEM_Data.heartbeat");
        tags.put("activeJob", "RT_OPC_PESAGEM_Data.activeJob");
        tags.put("weighRequired", "RT_OPC_PESAGEM_Data.weighRequired");
        tags.put("weighReady", "RT_OPC_PESAGEM_Data.weighReady");
        tags.put("weighValue", "RT_OPC_PESAGEM_Data.weighValue");
        tags.put("commandAck", "RT_OPC_PESAGEM_Data.commandAck");
        return tags;
    }
}