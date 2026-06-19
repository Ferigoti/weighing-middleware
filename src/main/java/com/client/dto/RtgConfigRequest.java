package com.client.dto;

import org.eclipse.microprofile.openapi.annotations.media.Schema;
/**
 * Objeto de transferência de dados para a criação/atualização de um RTG via API.
 */
@Schema(name = "RtgConfigRequest", description = "Payload para cadastro e atualização das configurações de um RTG")
public record RtgConfigRequest(

        @Schema(required = true, description = "Código identificador único do equipamento no porto", examples = "RTG-18")
        String equipmentCode,

        @Schema(required = true, description = "URL de conexão TCP com o servidor OPC UA", examples = "opc.tcp://172.0.0.1:53530/OPCUA")
        String opcEndpoint,

        @Schema(description = "Namespace numérico onde as tags estão alocadas no servidor OPC", examples = "3")
        Integer opcNamespace,

        @Schema(description = "Política de segurança do OPC UA", examples = "Basic256Sha256")
        String securityPolicy,

        @Schema(description = "Senha do certificado keystore para conexão segura", examples = "Senha123")
        String keystorePassword,

        @Schema(description = "Certificado digital em formato Base64", examples = "MIIB...")
        String keystoreBase64,

        @Schema(description = "Define se o middleware deve conectar e escutar este RTG", examples = "true", defaultValue = "true")
        Boolean active
) {}