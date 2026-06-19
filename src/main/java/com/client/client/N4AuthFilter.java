package com.client.client;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import jakarta.ws.rs.client.ClientRequestContext;
import jakarta.ws.rs.client.ClientRequestFilter;
import java.io.IOException;
import java.util.Base64;
import java.nio.charset.StandardCharsets;

/**
 * Intercepta as chamadas HTTP que saem para o N4.
 * Injeta o cabeçalho de autenticação dinamicamente conforme configurado no ambiente.
 */

public class N4AuthFilter implements ClientRequestFilter {

    @ConfigProperty(name = "n4.api.auth.type", defaultValue = "NONE")
    String authType;

    @ConfigProperty(name = "n4.api.auth.value", defaultValue = "")
    String authValue;

    @Override
    public void filter(ClientRequestContext requestContext) throws IOException {

        if (authValue == null || authValue.isBlank() && !authType.equalsIgnoreCase("NONE")) {
            return; // Previne NullPointerException caso o valor não esteja preenchido
        }

        switch (authType.toUpperCase()) {
            case "API_KEY":
                requestContext.getHeaders().add("x-api-key", authValue);
                break;

            case "BEARER":
                requestContext.getHeaders().add("Authorization", "Bearer " + authValue);
                break;

            case "BASIC":
                // Converte a string "usuario:senha" para o formato Base64 exigido pelo HTTP Basic
                String base64 = Base64.getEncoder().encodeToString(authValue.getBytes(StandardCharsets.UTF_8));
                requestContext.getHeaders().add("Authorization", "Basic " + base64);
                break;

            case "NONE":
            default:
                // Rota pública, não injeta cabeçalhos de segurança
                break;
        }
    }
}