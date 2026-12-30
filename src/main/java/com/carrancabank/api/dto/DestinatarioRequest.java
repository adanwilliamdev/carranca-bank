package com.carrancabank.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DestinatarioRequest(
        @NotBlank(message = "Conta destino é obrigatória") @Size(max = 120) String identificador,
        boolean somenteConta) {
}
