package com.carrancabank.api.service;

import org.springframework.data.domain.Page;
import com.carrancabank.api.audit.Auditado;
import com.carrancabank.api.domain.enums.AcaoAuditoria;
import com.carrancabank.api.domain.enums.StatusConta;
import com.carrancabank.api.domain.enums.TipoTransacao;
import com.carrancabank.api.domain.model.Conta;
import com.carrancabank.api.domain.model.Transacao;
import com.carrancabank.api.domain.model.Usuario;
import com.carrancabank.api.domain.repository.ContaRepository;
import com.carrancabank.api.domain.repository.TransacaoRepository;
import com.carrancabank.api.dto.ExtratoFiltroDTO;
import com.carrancabank.api.dto.TransacaoView;
import com.carrancabank.api.dto.TransferenciaDTO;
import com.carrancabank.api.exception.BusinessException;
import com.carrancabank.api.exception.SenhaIncorretaException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TransacaoService {

    private final TransacaoRepository transacaoRepository;
    private final ContaRepository contaRepository;
    private final PixKeyService pixKeyService;
    private final ConfirmacaoSenha confirmacao;

    @PersistenceContext
    private EntityManager em;

    private static final BigDecimal LIMITE_OPERACAO = new BigDecimal("1000000.00");
    private static final int TAMANHO_MAX_CHAVE = 64;
    private static final int ITENS_POR_PAGINA = 20;

    /** Formulário web: PIX aceita chave ou número de conta; TED, só número de conta. */
    @Auditado(AcaoAuditoria.TRANSFERENCIA)
    @Transactional(noRollbackFor = SenhaIncorretaException.class) // a falha de senha é validada primeiro e precisa ser contada
    public Transacao transferir(Usuario usuario, TransferenciaDTO dto) {
        confirmacao.exigir(usuario, dto.getSenha());
        Conta destino = dto.getTipo() == TipoTransacao.PIX
                ? resolverDestino(dto.getNumeroContaDestino())
                : contaRepository.findByNumeroConta(normalizar(dto.getNumeroContaDestino()))
                        .orElseThrow(() -> new BusinessException("Conta destino não encontrada"));
        return executarTransferencia(usuario, destino.getId(), dto.getValor(), dto.getTipo(),
                dto.getChaveIdempotencia());
    }

    /** Transferência por chave PIX ou número de conta (API). */
    @Auditado(AcaoAuditoria.TRANSFERENCIA)
    @Transactional(noRollbackFor = SenhaIncorretaException.class)
    public Transacao transferirPorIdentificador(Usuario usuario, TransferenciaDTO dto) {
        confirmacao.exigir(usuario, dto.getSenha());
        Conta destino = resolverDestino(dto.getNumeroContaDestino());
        return executarTransferencia(usuario, destino.getId(), dto.getValor(), dto.getTipo(),
                dto.getChaveIdempotencia());
    }

    @Auditado(AcaoAuditoria.DEPOSITO)
    @Transactional
    public Transacao depositar(Usuario usuario, BigDecimal valor) {
        return depositar(usuario, valor, null);
    }

    /** Com chave de idempotência, repetir o pedido devolve o mesmo depósito sem creditar de novo. */
    @Auditado(AcaoAuditoria.DEPOSITO)
    @Transactional
    public Transacao depositar(Usuario usuario, BigDecimal valor, String chaveInformada) {
        String chave = normalizarChave(chaveInformada);
        BigDecimal v = validarValor(valor, "Valor inválido para depósito");
        Conta conta = lockar(usuario.getConta().getId());
        if (chave != null) {
            Optional<Transacao> anterior =
                    transacaoRepository.findByContaDestinoIdAndChaveDeposito(conta.getId(), chave);
            if (anterior.isPresent()) {
                return mesmaOperacao(anterior.get(), v, TipoTransacao.DEPOSITO);
            }
        }
        if (conta.getStatus() != StatusConta.ATIVA) {
            throw new BusinessException("Conta não está ativa");
        }
        conta.setSaldo(conta.getSaldo().add(v));
        contaRepository.save(conta);
        Transacao t = montar(null, conta, v, TipoTransacao.DEPOSITO);
        t.setChaveDeposito(chave);
        return transacaoRepository.save(t);
    }

    @Auditado(AcaoAuditoria.SAQUE)
    @Transactional(noRollbackFor = SenhaIncorretaException.class)
    public Transacao sacar(Usuario usuario, BigDecimal valor, String senha) {
        return sacar(usuario, valor, senha, null);
    }

    @Auditado(AcaoAuditoria.SAQUE)
    @Transactional(noRollbackFor = SenhaIncorretaException.class)
    public Transacao sacar(Usuario usuario, BigDecimal valor, String senha, String chaveInformada) {
        confirmacao.exigir(usuario, senha);
        BigDecimal v = validarValor(valor, "Valor inválido para saque");
        String chave = normalizarChave(chaveInformada);
        Conta conta = lockar(usuario.getConta().getId());
        if (chave != null) {
            Optional<Transacao> anterior =
                    transacaoRepository.findByContaOrigemIdAndChaveIdempotencia(conta.getId(), chave);
            if (anterior.isPresent()) {
                return mesmaOperacao(anterior.get(), v, TipoTransacao.SAQUE);
            }
        }
        if (conta.getStatus() != StatusConta.ATIVA) {
            throw new BusinessException("Conta não está ativa");
        }
        if (conta.getSaldo().compareTo(v) < 0) {
            throw new BusinessException("Saldo insuficiente");
        }
        conta.setSaldo(conta.getSaldo().subtract(v));
        contaRepository.save(conta);
        return registrar(conta, null, v, TipoTransacao.SAQUE, chave);
    }

    /**
     * Núcleo único da transferência. Bloqueia as DUAS contas com lock pessimista
     * sempre em ordem crescente de ID (evita deadlock em transferências cruzadas
     * A→B e B→A) e só então valida status e saldo sobre os dados frescos do banco.
     *
     * <p><b>Idempotência:</b> se o cliente enviou uma chave, ela é consultada DEPOIS do lock da conta de
     * origem. Duas requisições iguais disputando o lock são serializadas: a segunda acorda, enxerga a
     * transação que a primeira acabou de commitar e devolve a mesma, sem debitar de novo. A constraint
     * única (conta_origem_id, chave_idempotencia) é a última barreira no banco.
     */
    private Transacao executarTransferencia(Usuario usuario, UUID destinoId,
                                            BigDecimal valorInformado, TipoTransacao tipo,
                                            String chaveInformada) {
        if (tipo != TipoTransacao.PIX && tipo != TipoTransacao.TED) {
            throw new BusinessException("Tipo de transferência inválido");
        }
        BigDecimal valor = validarValor(valorInformado, "Valor deve ser maior que zero");
        String chave = normalizarChave(chaveInformada);

        UUID origemId = usuario.getConta().getId();
        if (destinoId.equals(origemId)) {
            throw new BusinessException("Não é possível transferir para a própria conta");
        }

        boolean origemPrimeiro = origemId.compareTo(destinoId) < 0;
        Conta primeira = lockar(origemPrimeiro ? origemId : destinoId);
        Conta segunda = lockar(origemPrimeiro ? destinoId : origemId);
        Conta origem = origemPrimeiro ? primeira : segunda;
        Conta destino = origemPrimeiro ? segunda : primeira;

        if (chave != null) {
            Optional<Transacao> anterior =
                    transacaoRepository.findByContaOrigemIdAndChaveIdempotencia(origemId, chave);
            if (anterior.isPresent()) {
                return reaproveitar(anterior.get(), destinoId, valor, tipo);
            }
        }

        if (origem.getStatus() != StatusConta.ATIVA) {
            throw new BusinessException("Conta origem não está ativa");
        }
        if (destino.getStatus() != StatusConta.ATIVA) {
            throw new BusinessException("Conta destino não está ativa");
        }
        if (origem.getSaldo().compareTo(valor) < 0) {
            throw new BusinessException("Saldo insuficiente");
        }

        origem.setSaldo(origem.getSaldo().subtract(valor));
        destino.setSaldo(destino.getSaldo().add(valor));
        contaRepository.save(origem);
        contaRepository.save(destino);
        return registrar(origem, destino, valor, tipo, chave);
    }

    /**
     * Repetição de uma chave já usada: devolve a transação original (mesmo comprovante, sem novo débito).
     * Se o conteúdo for diferente, a chave está sendo reutilizada por engano e a requisição é recusada.
     */
    private Transacao reaproveitar(Transacao anterior, UUID destinoId, BigDecimal valor, TipoTransacao tipo) {
        boolean mesmoDestino = anterior.getContaDestino() != null
                && anterior.getContaDestino().getId().equals(destinoId);
        boolean mesmoValor = anterior.getValor().compareTo(valor) == 0;
        if (!mesmoDestino || !mesmoValor || anterior.getTipo() != tipo) {
            throw new BusinessException("Chave de idempotência já foi usada em outra transferência");
        }
        return anterior;
    }

    /** Vazia vira null (sem proteção); acima de 64 caracteres ou com caracteres fora do padrão é recusada. */
    private String normalizarChave(String chave) {
        if (chave == null || chave.isBlank()) {
            return null;
        }
        String c = chave.trim();
        if (c.length() > TAMANHO_MAX_CHAVE || !c.matches("[A-Za-z0-9._:-]+")) {
            throw new BusinessException("Chave de idempotência inválida");
        }
        return c;
    }

    private Conta lockar(UUID contaId) {
        Conta conta = contaRepository.findByIdForUpdate(contaId)
                .orElseThrow(() -> new BusinessException("Conta não encontrada"));
        // Se a conta já estava no contexto de persistência (ex.: carregada por findByNumeroConta antes do lock),
        // o Hibernate devolve a instância em cache, com o saldo de ANTES da espera pelo lock => atualização perdida.
        // Recarregar com o lock já adquirido garante o saldo mais recente commitado.
        em.refresh(conta);
        return conta;
    }

    /** Valor positivo, no máximo 2 casas decimais e dentro do limite por operação. */
    private BigDecimal validarValor(BigDecimal valor, String mensagem) {
        if (valor == null || valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(mensagem);
        }
        if (valor.stripTrailingZeros().scale() > 2) {
            throw new BusinessException("Valor deve ter no máximo 2 casas decimais");
        }
        if (valor.compareTo(LIMITE_OPERACAO) > 0) {
            throw new BusinessException("Valor acima do limite por operação (R$ 1.000.000,00)");
        }
        return valor.setScale(2, RoundingMode.UNNECESSARY);
    }

    private Transacao mesmaOperacao(Transacao anterior, BigDecimal valor, TipoTransacao tipo) {
        if (anterior.getTipo() != tipo || anterior.getValor().compareTo(valor) != 0) {
            throw new BusinessException("Chave de idempotência já foi usada em outra operação");
        }
        return anterior;
    }

    private Transacao registrar(Conta origem, Conta destino, BigDecimal valor, TipoTransacao tipo,
                                String chaveIdempotencia) {
        Transacao t = montar(origem, destino, valor, tipo);
        t.setChaveIdempotencia(chaveIdempotencia);
        return transacaoRepository.save(t);
    }

    private Transacao montar(Conta origem, Conta destino, BigDecimal valor, TipoTransacao tipo) {
        return Transacao.builder()
                .contaOrigem(origem)
                .contaDestino(destino)
                .valor(valor)
                .tipo(tipo)
                .dataHora(LocalDateTime.now())
                .comprovanteCodigo(gerarComprovante())
                .build();
    }

    private String normalizar(String s) {
        return s == null ? "" : s.trim();
    }

    /** Resolve o destino: tenta chave PIX; se não achar, tenta número de conta. */
    public Conta resolverDestino(String identificador) {
        String id = normalizar(identificador);
        return pixKeyService.buscarOpcional(id)
                .map(pk -> pk.getUsuario().getConta())
                .or(() -> contaRepository.findByNumeroConta(id))
                .orElseThrow(() -> new BusinessException("Destinatário não encontrado (chave PIX ou conta)"));
    }

    /** Dados para gráfico (últimos 6 meses) */
    public com.carrancabank.api.dto.ChartDataDTO chartData(UUID contaId) {
        LocalDateTime inicio = LocalDateTime.now().minusMonths(5)
                .withDayOfMonth(1).toLocalDate().atStartOfDay();
        java.util.LinkedHashMap<String, BigDecimal[]> meses = new java.util.LinkedHashMap<>();
        java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("MM/yyyy");
        for (int i = 5; i >= 0; i--) {
            meses.put(LocalDateTime.now().minusMonths(i).format(fmt),
                    new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
        }
        somar(meses, transacaoRepository.somarEntradasPorMes(contaId, inicio), 0);
        somar(meses, transacaoRepository.somarSaidasPorMes(contaId, inicio), 1);
        var labels = new java.util.ArrayList<String>();
        var entradas = new java.util.ArrayList<BigDecimal>();
        var saidas = new java.util.ArrayList<BigDecimal>();
        meses.forEach((k, v) -> {
            labels.add(k); entradas.add(v[0]); saidas.add(v[1]);
        });
        return new com.carrancabank.api.dto.ChartDataDTO(labels, entradas, saidas);
    }

    public List<TransacaoView> buscarExtrato(UUID contaId, ExtratoFiltroDTO filtro) {
        return transacaoRepository.buscarExtrato(contaId, inicio(filtro), fim(filtro), tipo(filtro))
                .stream().map(t -> toView(t, contaId)).toList();
    }

    public Page<TransacaoView> paginarExtrato(UUID contaId, ExtratoFiltroDTO filtro, int pagina) {
        return transacaoRepository.paginarExtrato(contaId, inicio(filtro), fim(filtro), tipo(filtro),
                        PageRequest.of(Math.max(pagina, 0), ITENS_POR_PAGINA))
                .map(t -> toView(t, contaId));
    }

    private static LocalDateTime inicio(ExtratoFiltroDTO filtro) {
        return filtro.getDataInicio() != null
                ? filtro.getDataInicio().atStartOfDay()
                : LocalDateTime.now().minusDays(30);
    }

    private static LocalDateTime fim(ExtratoFiltroDTO filtro) {
        return filtro.getDataFim() != null
                ? filtro.getDataFim().atTime(23, 59, 59, 999_999_000)
                : LocalDateTime.now();
    }

    /** Valor desconhecido na URL vale como "todos", em vez de derrubar a página com erro 500. */
    private static TipoTransacao tipo(ExtratoFiltroDTO filtro) {
        return java.util.Arrays.stream(TipoTransacao.values())
                .filter(t -> t.name().equals(filtro.getTipo()))
                .findFirst().orElse(null);
    }

    private static void somar(java.util.Map<String, BigDecimal[]> meses, List<Object[]> linhas, int coluna) {
        for (Object[] l : linhas) {
            String mes = String.format("%02d/%d", ((Number) l[1]).intValue(), ((Number) l[0]).intValue());
            BigDecimal[] v = meses.get(mes);
            if (v != null) v[coluna] = v[coluna].add((BigDecimal) l[2]);
        }
    }

    public List<TransacaoView> ultimasTransacoes(UUID contaId, int limite) {
        return transacaoRepository.buscarUltimas(contaId, PageRequest.of(0, limite))
                .stream().map(t -> toView(t, contaId)).toList();
    }

    private TransacaoView toView(Transacao t, UUID contaId) {
        boolean entrada;
        String descricao;
        if (t.getTipo() == TipoTransacao.DEPOSITO) {
            entrada = true;
            descricao = "Depósito";
        } else if (t.getTipo() == TipoTransacao.SAQUE) {
            entrada = false;
            descricao = "Saque";
        } else {
            entrada = t.getContaDestino() != null && t.getContaDestino().getId().equals(contaId);
            Conta contraparte = entrada ? t.getContaOrigem() : t.getContaDestino();
            String num = contraparte != null ? contraparte.getNumeroConta() : "-";
            descricao = (entrada ? "Recebido de " : "Enviado para ") + "conta " + num;
        }
        return new TransacaoView(t, entrada, descricao);
    }

    public Transacao buscarPorComprovante(String codigo) {
        return transacaoRepository.findByComprovanteCodigo(codigo)
                .orElseThrow(() -> new BusinessException("Comprovante não encontrado"));
    }

    /** Devolve o comprovante só a quem é origem ou destino da transação. */
    public Transacao buscarComprovanteDoUsuario(String codigo, UUID contaId) {
        Transacao t = buscarPorComprovante(codigo);
        boolean pertence = (t.getContaOrigem() != null && t.getContaOrigem().getId().equals(contaId))
                || (t.getContaDestino() != null && t.getContaDestino().getId().equals(contaId));
        if (!pertence) {
            throw new BusinessException("Sem acesso ao comprovante");
        }
        return t;
    }

    private String gerarComprovante() {
        return "CMP-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }
}