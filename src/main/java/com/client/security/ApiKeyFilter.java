package com.client.security;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Intercepta as requisições HTTP para validar a API Key antes de processar a rota.
 */
@Provider
public class ApiKeyFilter implements ContainerRequestFilter {

    private static final String API_KEY_HEADER = "x-api-key";

    @ConfigProperty(name = "api.security.key")
    String internalApiKey;

    @Override
    public void filter(ContainerRequestContext requestContext) {
        // Ignora rotas de sistema (health check, swagger, etc) se existirem
        String path = requestContext.getUriInfo().getPath();
        if (path.startsWith("/q/")) {
            return;
        }

        String clientApiKey = requestContext.getHeaderString(API_KEY_HEADER);

        // Valida se o cabeçalho existe e bate com a chave do .env
        if (clientApiKey == null || !clientApiKey.equals(internalApiKey)) {
            requestContext.abortWith(
                    Response.status(Response.Status.UNAUTHORIZED)
                            .entity("{\"error\": \"Acesso negado. API Key inválida ou ausente.\"}")
                            .type("application/json")
                            .build()
            );
        }
    }
}