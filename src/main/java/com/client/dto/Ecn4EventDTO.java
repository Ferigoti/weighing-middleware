package com.client.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

/**
 * Payload imutável recebido do ECN4.
 * Funciona como o contrato de entrada do Middleware, garantindo que os dados
 * não sofram mutação durante o trânsito entre a API e o banco de dados.
 */

@Schema(
        name = "Ecn4EventDTO",
        description = "Payload recebido do ECN4"
)
public record Ecn4EventDTO(

        @JsonProperty("comando")
        @Schema(examples = "pesagem")
        String command,

        @JsonProperty("codEquip")
        @Schema(examples = "RTG-18")
        String equipmentCode,

        @JsonProperty("categoria")
        @Schema(examples = "0")
        Integer category,

        @JsonProperty("Scale_Wt")
        @Schema(examples = "0")
        Double scaleWeight,

        @JsonProperty("user")
        @Schema(examples = "Casemiro.Bonk")
        String user,

        @JsonProperty("tipo_pesagem")
        @Schema(examples = "PILHA")
        String weighingType,

        @JsonProperty("move_from")
        @Schema(examples = "CHC09.5")
        String moveFrom,

        @JsonProperty("carryCheKind")
        @Schema(examples = "TRUCK")
        String carryCheKind,

        @JsonProperty("frghtKind")
        @Schema(examples = "FCL")
        String freightKind,

        @JsonProperty("unidade")
        @Schema(examples = "WEFIOEFFIJEWI32")
        String unit,

        @JsonProperty("categoriaUnidade")
        @Schema(examples = "I")
        String unitCategory,

        @JsonProperty("stow1")
        @Schema(examples = "0")
        String stow1,

        @JsonProperty("stow2")
        @Schema(examples = "0")
        String stow2,

        @JsonProperty("stow3")
        @Schema(examples = "0")
        String stow3,

        @JsonProperty("posicao")
        @Schema(examples = "BCB21.3")
        String position,

        @JsonProperty("tipo_movimento")
        @Schema(examples = "LOAD")
        String movementType

) {}