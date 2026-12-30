package com.carrancabank.api.dto;

import jakarta.validation.constraints.NotBlank;

/** Corpo do pedido de encerramento de conta: a senha confirma a identidade do titular. */
public record EncerrarContaRequest(@NotBlank(message = "Senha é obrigatória para confirmar") String senha) {
}
