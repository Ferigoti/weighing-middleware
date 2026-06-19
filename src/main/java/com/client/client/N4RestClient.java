package com.client.client;

import org.eclipse.microprofile.rest.client.annotation.RegisterProvider;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Map;

@RegisterRestClient(configKey = "n4-api")
@RegisterProvider(N4AuthFilter.class) // Delega a injeção de segurança para o filtro dinâmico
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public interface N4RestClient {

    @POST
    @Path("/api/n4/weights") // Ajuste o path exato da sua rota
    Response sendWeight(Map<String, Object> payload);
}