package com.carrancabank.api.service;

import com.carrancabank.api.domain.model.Usuario;
import com.carrancabank.api.exception.SenhaIncorretaException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Regra única da senha de confirmação: bloqueado, nem a senha certa passa; errada, a falha é contada.
 * Quem chama de dentro de uma transação deve usar {@code noRollbackFor = SenhaIncorretaException.class}.
 */
@Component
@RequiredArgsConstructor
public class ConfirmacaoSenha {

    private final PasswordEncoder passwordEncoder;
    private final ProtecaoForcaBrutaService protecao;

    public void exigir(Usuario usuario, String senha) {
        protecao.exigirOperacaoLiberada(usuario.getEmail());
        if (senha == null || !passwordEncoder.matches(senha, usuario.getSenha())) {
            protecao.registrarFalhaSenhaOp(usuario.getEmail());
            throw new SenhaIncorretaException();
        }
        protecao.registrarSucessoSenhaOp(usuario.getEmail());
    }
}
