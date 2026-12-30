    async function carregarChaves() {
        const lista = document.getElementById('listaChaves');
        const sem = document.getElementById('semChaves');
        lista.innerHTML = '';
        const res = await fetch('/api/pix/keys');
        const chaves = await res.json();

        if (!chaves.length) { sem.classList.remove('d-none'); return; }
        sem.classList.add('d-none');

        chaves.forEach(k => {
            const card = document.createElement('div');
            card.className = 'pix-key-card';
            // Monta o card via DOM + textContent: a chave PIX é dado do usuário (anti-XSS)
            const info = document.createElement('div');
            const tipoEl = document.createElement('div');
            tipoEl.className = 'pix-key-tipo';
            tipoEl.textContent = k.tipoDescricao;
            const chaveEl = document.createElement('div');
            chaveEl.className = 'fw-semibold';
            chaveEl.textContent = k.chave;
            info.append(tipoEl, chaveEl);

            const actions = document.createElement('div');
            actions.className = 'pix-actions';

            const copy = document.createElement('button');
            copy.className = 'btn btn-sm btn-outline-metal d-flex align-items-center gap-1';
            copy.innerHTML = '<i class="bi bi-copy"></i> Copiar'; // HTML estático, sem dados externos
            copy.onclick = async () => {
                try { await navigator.clipboard.writeText(k.chave); } catch (e) { toast('Não foi possível copiar', 'erro'); return; }
                copy.innerHTML = '<i class="bi bi-check2 text-accent"></i> Copiado!';
                setTimeout(() => { copy.innerHTML = '<i class="bi bi-copy"></i> Copiar'; }, 2000);
            };

            const btn = document.createElement('button');
            btn.className = 'btn btn-sm btn-outline-danger';
            btn.title = 'Remover';
            btn.innerHTML = '<i class="bi bi-trash"></i>'; // HTML estático, sem dados externos
            btn.onclick = async () => {
                if (!confirm('Remover esta chave PIX?')) return;
                const r = await deleteJson('/api/pix/keys/' + k.id);
                if (r.ok) { toast(r.mensagem, 'sucesso'); carregarChaves(); }
                else toast(r.mensagem || 'Erro', 'erro');
            };
            actions.append(copy, btn);
            card.append(info, actions);
            lista.appendChild(card);
        });
    }

    async function adicionarChave() {
        const tipo = document.getElementById('pix-tipo').value;
        const chave = document.getElementById('pix-chave').value.trim();
        if (!chave && tipo !== 'ALEATORIA') { toast('Informe a chave', 'erro'); return; }
        const r = await postJson('/api/pix/keys', { tipo, chave });
        if (r.ok) {
            bootstrap.Modal.getInstance(document.getElementById('modalNovaChave')).hide();
            document.getElementById('pix-chave').value = '';
            toast(r.mensagem, 'sucesso');
            carregarChaves();
        } else toast(r.mensagem, 'erro');
    }

    carregarChaves();
    document.getElementById('btn-adicionar-chave').addEventListener('click', adicionarChave);
