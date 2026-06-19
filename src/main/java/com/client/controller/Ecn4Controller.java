package com.client.controller;

import com.client.dto.Ecn4EventDTO;
import com.client.service.Ecn4Service;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.enums.ParameterIn;
import org.eclipse.microprofile.openapi.annotations.parameters.Parameter;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.ExampleObject;

import java.util.Map;

/**
 * Endpoint REST responsável por receber eventos (webhooks) do ECN4.
 */
@Path("/api/v1/ecn4")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "2. Integração ECN4", description = "Endpoints consumidos pelo sistema operacional do porto")
public class Ecn4Controller {

    private static final Logger log = LoggerFactory.getLogger(Ecn4Controller.class);

    @Inject
    Ecn4Service ecn4Service;

    /**
     * Recebe eventos de pesagem.
     * Retorna HTTP 202 (Accepted) para liberar o chamador imediatamente,
     * enquanto o processamento com o PLC ocorre de forma assíncrona/desacoplada.
     */
    @POST
    @Path("/events")
    @Parameter(
            name = "x-api-key",
            in = ParameterIn.HEADER,
            required = true,
            example = "valor-da-chave"
    )
    @Operation(
            summary = "Recebe evento de operação do ECN4",
            description = """
        É necessário enviar o header `x-api-key` com a chave de autenticação.
        
        Não é necessário enviar parâmetros.
        
        Fazer o envio do payload como no exemplo
        """
    )

    @APIResponse(
            responseCode = "202",
            description = "Evento recebido com sucesso",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, examples = {
                    @ExampleObject(name = "Sucesso", value = """
            {
                "status": "Evento recebido e enviado para processamento"
            }
            """)
            })
    )
    @APIResponse(
            responseCode = "400",
            description = "Payload inválido ou incompleto",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, examples = {
                    @ExampleObject(name = "Erro de Validação", value = """
            {
                "error": "equipmentCode é obrigatório"
            }
            """)
            })
    )
    public Response receiveEvent(Ecn4EventDTO payload) {
        // 1. Validações Fail-Fast
        if (payload.equipmentCode() == null || payload.equipmentCode().isBlank()) {
            return buildBadRequest("equipmentCode", "Código do equipamento não informado");
        }
        if (payload.category() == null) {
            return buildBadRequest("category", "Categoria (0, 1, 2 ou 3) não informada para o equipamento: " + payload.equipmentCode());
        }
        if (payload.unit() == null || payload.unit().isBlank()) {
            return buildBadRequest("unit", "Identificador do container não informado para o equipamento: " + payload.equipmentCode());
        }

        // 2. Registro do Evento
        log.info("Evento ECN4 recebido -> Equipamento: [{}] | Categoria: [{}] | Container: [{}]",
                payload.equipmentCode(), payload.category(), payload.unit());

        // 3. Encaminhamento
        ecn4Service.processEvent(payload);

        // 4. Resposta (Accepted)
        return Response.accepted()
                .entity(Map.of("status", "Evento recebido e enviado para processamento"))
                .build();
    }

    /**
     * Cria respostas de erro padronizadas (HTTP 400).
     */
    private Response buildBadRequest(String field, String logMessage) {
        log.warn("Rejecting payload: {}", logMessage);
        return Response.status(Response.Status.BAD_REQUEST)
                .entity(Map.of("error", field + " é obrigatório"))
                .build();
    }
}