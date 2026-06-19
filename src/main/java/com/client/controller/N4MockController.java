package com.client.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * MOCK: Simulador da API do N4.
 * Agora configurado para exibir exatamente como o JSON está chegando na porta.
 */
@Path("/mock/api/n4/weights")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class N4MockController {

    private static final Logger log = LoggerFactory.getLogger(N4MockController.class);

    // Ferramenta para formatar o JSON no terminal
    private static final ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    @POST
    public Response receiveMockWeight(Map<String, Object> payload) {
        try {
            // Converte o objeto recebido para a string JSON exata
            String jsonFormatado = mapper.writeValueAsString(payload);

            log.info("🟢 [MOCK N4] JSON exato que chegou no destino:\n{}", jsonFormatado);

        } catch (Exception e) {
            log.error("Erro ao ler JSON recebido", e);
        }

        return Response.ok().entity(Map.of("message", "Peso registrado no N4 fictício")).build();
    }
}