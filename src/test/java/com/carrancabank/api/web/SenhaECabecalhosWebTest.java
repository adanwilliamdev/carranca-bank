package com.carrancabank.api.web;

import com.carrancabank.api.TestData;
import com.carrancabank.api.domain.model.Usuario;
import com.carrancabank.api.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SenhaECabecalhosWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioService usuarioService;
    @Autowired PasswordEncoder encoder;

    private void trocar(Usuario u, String atual, String destino) throws Exception {
        mvc.perform(post("/perfil/senha").with(user(u.getEmail())).with(csrf())
                        .param("senhaAtual", atual)
                        .param("novaSenha", "outraSenha456")
                        .param("confirmarSenha", "outraSenha456"))
                .andExpect(redirectedUrl(destino));
    }

    private boolean senhaEh(Usuario u, String senha) {
        return encoder.matches(senha, usuarioService.buscarPorEmail(u.getEmail()).getSenha());
    }

    @Test
    void trocaDeSenhaExigeASenhaAtual() throws Exception {
        Usuario u = TestData.novoUsuario(usuarioService, "senha123");
        trocar(u, "errada999", "/perfil");
        assertThat(senhaEh(u, "senha123")).isTrue();
        trocar(u, "senha123", "/login?senhaAlterada");
        assertThat(senhaEh(u, "outraSenha456")).isTrue();
    }

    @Test
    void paginaDeLoginEnviaCabecalhosDeSeguranca() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(header().exists("Content-Security-Policy"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"));
    }

    @Test
    void extratoComTipoInvalidoNaoQuebra() throws Exception {
        Usuario u = TestData.novoUsuario(usuarioService, "senha123");
        mvc.perform(get("/extrato").param("tipo", "XYZ").with(user(u.getEmail())))
                .andExpect(status().isOk());
    }
}
