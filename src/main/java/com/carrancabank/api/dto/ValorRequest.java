package com.carrancabank.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.DecimalMax;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/** Corpo das requisições de depósito. */
@Schema(description = "Valor da operação")
public record ValorRequest(
        @Schema(description = "Valor em reais, até 2 casas decimais (máx. R$ 1.000.000,00)", example = "150.75")
        @NotNull(message = "Valor é obrigatório")
        @DecimalMin(value = "0.01", message = "Valor mínimo é R$ 0,01")
        @DecimalMax(value = "1000000.00", message = "Valor máximo é R$ 1.000.000,00")
        BigDecimal valor) {
}
