package com.goldkeep.api.dto;

import com.goldkeep.api.domain.model.Transacao;

public record TransacaoView(Transacao transacao, boolean entrada, String descricao) {
}