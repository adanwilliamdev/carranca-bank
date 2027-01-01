package com.goldkeep.api.controller.api;

import com.goldkeep.api.dto.DestinatarioRequest;
import com.goldkeep.api.dto.DestinatarioResposta;
import com.goldkeep.api.service.DestinatarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Transações")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class DestinatarioApiController {

    private final DestinatarioService destinatarioService;

    // POST: a chave PIX (CPF, e-mail, telefone) não deve ir para a URL nem para os logs
    @Operation(summary = "Mostra o titular de uma chave PIX ou conta, com o documento mascarado")
    @PostMapping("/destinatario")
    public DestinatarioResposta consultar(@Valid @RequestBody DestinatarioRequest body) {
        return destinatarioService.consultar(body.identificador(), body.somenteConta());
    }
}
