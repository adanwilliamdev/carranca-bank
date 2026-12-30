package com.carrancabank.api.service;

import com.carrancabank.api.domain.model.Conta;
import com.carrancabank.api.domain.model.Usuario;
import com.carrancabank.api.domain.repository.ContaRepository;
import com.carrancabank.api.domain.repository.UsuarioRepository;
import com.carrancabank.api.dto.DestinatarioResposta;
import com.carrancabank.api.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consulta de quem vai receber, para o cliente conferir antes de confirmar. */
@Service
@RequiredArgsConstructor
public class DestinatarioService {

    private final TransacaoService transacaoService;
    private final ContaRepository contaRepository;
    private final UsuarioRepository usuarioRepository;

    @Transactional(readOnly = true)
    public DestinatarioResposta consultar(String identificador, boolean somenteConta) {
        String id = identificador == null ? "" : identificador.trim();
        Conta conta = somenteConta
                ? contaRepository.findByNumeroConta(id)
                        .orElseThrow(() -> new BusinessException("Conta destino não encontrada"))
                : transacaoService.resolverDestino(id);
        Usuario titular = usuarioRepository.findByContaId(conta.getId())
                .orElseThrow(() -> new BusinessException("Destinatário não encontrado"));
        return new DestinatarioResposta(true, titular.getNomeCompleto(), mascarar(titular.getCpfCnpj()));
    }

    static String mascarar(String doc) {
        if (doc.length() == 11) {
            return "***." + doc.substring(3, 6) + "." + doc.substring(6, 9) + "-**";
        }
        if (doc.length() == 14) {
            return "**." + doc.substring(2, 5) + "." + doc.substring(5, 8) + "/****-**";
        }
        return "***";
    }
}
