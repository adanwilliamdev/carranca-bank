package com.carrancabank.api.domain.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.carrancabank.api.domain.enums.TipoTransacao;
import com.carrancabank.api.domain.model.Transacao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransacaoRepository extends JpaRepository<Transacao, UUID> {

    @EntityGraph(attributePaths = {"contaOrigem", "contaDestino"})
    Optional<Transacao> findByComprovanteCodigo(String comprovanteCodigo);

    /** Transferência já registrada para esta conta de origem com a chave de idempotência informada. */
    @EntityGraph(attributePaths = {"contaOrigem", "contaDestino"})
    Optional<Transacao> findByContaOrigemIdAndChaveIdempotencia(UUID contaOrigemId, String chaveIdempotencia);

    @EntityGraph(attributePaths = {"contaOrigem", "contaDestino"})
    @Query("""
            SELECT t FROM Transacao t
            WHERE (t.contaOrigem.id = :contaId OR t.contaDestino.id = :contaId)
              AND t.dataHora BETWEEN :inicio AND :fim
              AND (:tipo IS NULL OR t.tipo = :tipo)
            ORDER BY t.dataHora DESC
            """)
    List<Transacao> buscarExtrato(@Param("contaId") UUID contaId,
                                  @Param("inicio") LocalDateTime inicio,
                                  @Param("fim") LocalDateTime fim,
                                  @Param("tipo") TipoTransacao tipo);

    @EntityGraph(attributePaths = {"contaOrigem", "contaDestino"})
    @Query("""
            SELECT t FROM Transacao t
            WHERE (t.contaOrigem.id = :contaId OR t.contaDestino.id = :contaId)
            ORDER BY t.dataHora DESC
            """)
    List<Transacao> buscarUltimas(@Param("contaId") UUID contaId,
                                  org.springframework.data.domain.Pageable pageable);

    @EntityGraph(attributePaths = {"contaOrigem", "contaDestino"})
    Optional<Transacao> findByContaDestinoIdAndChaveDeposito(UUID contaDestinoId, String chaveDeposito);

    @EntityGraph(attributePaths = {"contaOrigem", "contaDestino"})
    @Query(value = """
            SELECT t FROM Transacao t
            WHERE (t.contaOrigem.id = :contaId OR t.contaDestino.id = :contaId)
              AND t.dataHora BETWEEN :inicio AND :fim
              AND (:tipo IS NULL OR t.tipo = :tipo)
            ORDER BY t.dataHora DESC, t.id
            """, countQuery = """
            SELECT count(t) FROM Transacao t
            WHERE (t.contaOrigem.id = :contaId OR t.contaDestino.id = :contaId)
              AND t.dataHora BETWEEN :inicio AND :fim
              AND (:tipo IS NULL OR t.tipo = :tipo)
            """)
    Page<Transacao> paginarExtrato(@Param("contaId") UUID contaId,
                                   @Param("inicio") LocalDateTime inicio,
                                   @Param("fim") LocalDateTime fim,
                                   @Param("tipo") TipoTransacao tipo,
                                   Pageable pageable);

    /** Linhas [ano, mês, soma]. */
    @Query("""
            SELECT year(t.dataHora), month(t.dataHora), sum(t.valor) FROM Transacao t
            WHERE t.contaDestino.id = :contaId AND t.dataHora >= :inicio
            GROUP BY year(t.dataHora), month(t.dataHora)
            """)
    List<Object[]> somarEntradasPorMes(@Param("contaId") UUID contaId, @Param("inicio") LocalDateTime inicio);

    @Query("""
            SELECT year(t.dataHora), month(t.dataHora), sum(t.valor) FROM Transacao t
            WHERE t.contaOrigem.id = :contaId AND t.dataHora >= :inicio
            GROUP BY year(t.dataHora), month(t.dataHora)
            """)
    List<Object[]> somarSaidasPorMes(@Param("contaId") UUID contaId, @Param("inicio") LocalDateTime inicio);
}
