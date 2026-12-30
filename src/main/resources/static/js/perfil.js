    (function () {
        const confirma = document.getElementById('encerrarConfirma');
        const senha = document.getElementById('encerrarSenha');
        const btn = document.getElementById('btnEncerrarConta');
        const atualizar = () => { btn.disabled = confirma.value.trim() !== 'EXCLUIR' || senha.value === ''; };
        confirma.addEventListener('input', atualizar);
        senha.addEventListener('input', atualizar);

        document.getElementById('modalEncerrarConta').addEventListener('hidden.bs.modal', () => {
            confirma.value = ''; senha.value = ''; atualizar();
        });

        btn.addEventListener('click', async () => {
            btn.disabled = true;
            const r = await postJson('/api/conta/encerrar', { senha: senha.value });
            if (r.ok) {
                window.location.href = '/login?contaEncerrada';
            } else {
                toast(r.mensagem, 'erro', 6000);
                senha.value = '';
                atualizar();
            }
        });
    })();
