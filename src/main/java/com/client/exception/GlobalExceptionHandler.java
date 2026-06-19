package com.client.exception;

import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * Interceptador global de falhas.
 * Impede a aplicação de retornar erro HTML ou stacktrace no caso de falhas críticas.
 */
@Provider
public class GlobalExceptionHandler implements ExceptionMapper<Exception> {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @Override
    public Response toResponse(Exception exception) {
        // Log interno para desenvolvedores
        log.error("Exceção não tratada capturada pelo interceptador global", exception);

        // JSON de resposta padrão RFC para o cliente
        Map<String, Object> errorResponse = Map.of(
                "timestamp", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                "status", Response.Status.INTERNAL_SERVER_ERROR.getStatusCode(),
                "error", Response.Status.INTERNAL_SERVER_ERROR.getReasonPhrase(),
                "message", "Ocorreu um erro interno inesperado durante o processamento."
        );

        return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(errorResponse)
                .build();
    }
}