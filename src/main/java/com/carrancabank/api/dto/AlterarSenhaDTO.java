package com.carrancabank.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AlterarSenhaDTO {
    @NotBlank(message = "Informe a senha atual")
    private String senhaAtual;

    @NotBlank(message = "Informe a nova senha")
    @Size(min = 8, max = 60, message = "A nova senha deve ter entre 8 e 60 caracteres")
    @Pattern(regexp = "^(?=.*\\p{L})(?=.*\\d).*$", message = "A nova senha precisa ter letras e números")
    private String novaSenha;

    @NotBlank(message = "Confirme a nova senha")
    private String confirmarSenha;
}
