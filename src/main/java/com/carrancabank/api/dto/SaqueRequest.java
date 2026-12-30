package com.carrancabank.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotBlank;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/** Corpo do saque: como toda saída de dinheiro, exige a senha do titular. */
@Schema(description = "Valor do saque e senha de confirmação")
public record SaqueRequest(
        @Schema(description = "Valor em reais, até 2 casas decimais", example = "150.75") @NotNull(message = "Valor é obrigatório")
        @DecimalMin(value = "0.01", message = "Valor mínimo é R$ 0,01")
        @DecimalMax(value = "1000000.00", message = "Valor máximo é R$ 1.000.000,00")
        BigDecimal valor,
        @Schema(description = "Senha do titular") @NotBlank(message = "Senha é obrigatória para confirmar") String senha) {
}
