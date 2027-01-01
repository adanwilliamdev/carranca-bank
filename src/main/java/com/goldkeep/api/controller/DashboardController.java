package com.goldkeep.api.controller;

import org.springframework.beans.factory.annotation.Value;
import com.goldkeep.api.domain.model.Usuario;
import com.goldkeep.api.service.TransacaoService;
import com.goldkeep.api.service.UsuarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class DashboardController {

    private final UsuarioService usuarioService;
    private final TransacaoService transacaoService;

    @Value("${goldkeep.deposito-livre:false}")
    private boolean depositoLivre;

    @GetMapping("/dashboard")
    public String dashboard(Authentication auth, Model model) {
        Usuario u = usuarioService.buscarPorEmail(auth.getName());
        model.addAttribute("usuario", u);
        model.addAttribute("conta", u.getConta());
        model.addAttribute("ultimas", transacaoService.ultimasTransacoes(u.getConta().getId(), 5));
        model.addAttribute("chart", transacaoService.chartData(u.getConta().getId()));
        model.addAttribute("depositoLivre", depositoLivre);
        return "dashboard";
    }
}