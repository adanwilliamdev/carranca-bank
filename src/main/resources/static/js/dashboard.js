    document.addEventListener('DOMContentLoaded', () => {
        const canvas = document.getElementById('graficoMov');
        if (!canvas) return;

        const dados = JSON.parse(document.getElementById('dados-grafico').textContent);
        const labels = dados.labels;
        const entradas = dados.entradas.map(Number);
        const saidas = dados.saidas.map(Number);

        if (labels.length === 0) {
            canvas.parentElement.innerHTML = '<div class="text-center text-muted py-5"><i class="bi bi-bar-chart" style="font-size:3rem;opacity:0.3;"></i><p class="mt-2">Sem dados para exibir no gráfico.</p></div>';
            return;
        }

        Chart.defaults.color = '#566377';
        Chart.defaults.font.family = "'IBM Plex Sans', system-ui, sans-serif";
        Chart.defaults.font.size = 12;
        Chart.defaults.borderColor = '#e1e6ed';
        new Chart(canvas, {
            type: 'bar',
            data: {
                labels: labels,
                datasets: [
                    { label: 'Entradas', data: entradas, backgroundColor: '#17663f', hoverBackgroundColor: '#124f31', borderRadius: 2 },
                    { label: 'Saídas',   data: saidas,   backgroundColor: '#a12b2b', hoverBackgroundColor: '#7d1f1f', borderRadius: 2 }
                ]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: {
                    legend: { position: 'top', labels: { usePointStyle: true } },
                    tooltip: { callbacks: { label: c => c.dataset.label + ': ' + formatBRL(c.parsed.y) } }
                },
                scales: { y: { beginAtZero: true, ticks: { callback: v => formatBRL(v) } } }
            }
        });
    });

    // Uma chave por operação: repetir o mesmo pedido (clique duplo, rede instável) reaproveita a chave
    // e o servidor não movimenta de novo. Muda o conteúdo, ou a operação dá certo, muda a chave.
    const chaves = {};
    const ocupado = new Set();

    async function enviar(botao, operacao, url, body, modal) {
        const conteudo = JSON.stringify(body);
        if (!chaves[operacao] || chaves[operacao].conteudo !== conteudo) {
            chaves[operacao] = { conteudo, chave: novaChaveIdempotencia() };
        }
        const r = await postJson(url, body, { 'Idempotency-Key': chaves[operacao].chave });
        if (r.ok) {
            delete chaves[operacao];
            bootstrap.Modal.getInstance(document.getElementById(modal)).hide();
            toast(r.mensagem, 'sucesso');
            setTimeout(() => location.reload(), 1200);
        } else toast(r.mensagem, 'erro');
    }

    function aoClicar(id, acao) {
        const botao = document.getElementById(id);
        if (!botao) return;
        botao.addEventListener('click', async () => {
            if (ocupado.has(id)) return;
            ocupado.add(id);
            botao.disabled = true;
            try { await acao(botao); }
            finally { ocupado.delete(id); botao.disabled = false; }
        });
    }

    // Transferência em dois passos: o primeiro clique mostra quem vai receber.
    const aviso = document.getElementById('tr-confirmacao');
    let confirmado = null;
    document.getElementById('modalTransferir').addEventListener('input', () => { confirmado = null; aviso.hidden = true; });
    document.getElementById('modalTransferir').addEventListener('change', () => { confirmado = null; aviso.hidden = true; });

    aoClicar('btn-transferir', async (botao) => {
        const body = {
            tipo: document.getElementById('tr-tipo').value,
            numeroContaDestino: document.getElementById('tr-destino').value.trim(),
            valor: extrairValorMoeda('tr-valor'),
            senha: document.getElementById('tr-senha').value
        };
        const conteudo = JSON.stringify(body);
        if (confirmado !== conteudo) {
            const d = await consultarDestinatario(body.numeroContaDestino, false);
            if (!d.ok) { toast(d.mensagem, 'erro'); return; }
            aviso.textContent = textoConfirmacao(body.valor, d) + ' Clique em Confirmar de novo.';
            aviso.hidden = false;
            confirmado = conteudo;
            return;
        }
        await enviar(botao, 'transferencia', '/api/transferencia', body, 'modalTransferir');
    });

    aoClicar('btn-depositar', (b) => enviar(b, 'deposito', '/api/deposito',
        { valor: extrairValorMoeda('dep-valor') }, 'modalDeposito'));

    aoClicar('btn-sacar', async (b) => {
        const senha = document.getElementById('saq-senha');
        await enviar(b, 'saque', '/api/saque', { valor: extrairValorMoeda('saq-valor'), senha: senha.value }, 'modalSaque');
        senha.value = '';
    });
