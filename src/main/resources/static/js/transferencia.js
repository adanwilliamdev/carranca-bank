// Dois passos: o primeiro envio mostra quem vai receber; o segundo transfere.
(function () {
    const form = document.getElementById('form-transferencia');
    const botao = form.querySelector('button[type=submit]');
    const aviso = document.getElementById('confirmacao');
    const campo = (nome) => form.elements[nome].value.trim();
    let confirmado = false;

    // O rótulo do destino acompanha o tipo: PIX aceita chave ou conta; TED, só conta.
    const destino = form.elements['numeroContaDestino'];
    const rotulo = document.getElementById('rotulo-destino');
    function ajustarDestino() {
        const ted = campo('tipo') === 'TED';
        rotulo.textContent = ted ? 'Conta destino' : 'Chave PIX ou conta destino';
        destino.placeholder = ted ? 'Ex.: 123456-7' : 'CPF, e-mail, telefone, chave aleatória ou conta';
    }
    form.elements['tipo'].addEventListener('change', ajustarDestino);
    ajustarDestino();

    function reiniciar() {
        confirmado = false;
        aviso.hidden = true;
    }
    form.addEventListener('input', reiniciar);
    form.addEventListener('change', reiniciar);

    form.addEventListener('submit', async (e) => {
        if (confirmado) {
            botao.disabled = true;
            return;
        }
        e.preventDefault();
        botao.disabled = true;
        const d = await consultarDestinatario(campo('numeroContaDestino'), campo('tipo') === 'TED');
        botao.disabled = false;
        if (!d.ok) { toast(d.mensagem, 'erro'); return; }
        aviso.textContent = textoConfirmacao(campo('valor'), d) + ' Clique em Confirmar de novo.';
        aviso.hidden = false;
        confirmado = true;
    });

    // Voltar pelo histórico restaura a página com o botão desabilitado; reabilita.
    window.addEventListener('pageshow', () => { botao.disabled = false; });
})();
