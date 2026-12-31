<div align="center">

# Carranca Bank

**Internet banking em Java e Spring Boot, com foco em segurança e consistência das transações.**

Como as carrancas do Rio São Francisco guardam as embarcações, o projeto foi pensado para proteger cada operação.

[![CI/CD](https://github.com/adanwilliamdev/carranca-bank/actions/workflows/ci.yml/badge.svg)](https://github.com/adanwilliamdev/carranca-bank/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)
[![Licença](https://img.shields.io/badge/Licen%C3%A7a-AGPL--3.0-blue)](LICENSE)

[Telas](#telas) · [Funcionalidades](#funcionalidades) · [Como executar](#como-executar) · [API](#api) · [Arquitetura](#arquitetura) · [Licença](#licença)

</div>

> Projeto fictício de estudo. Não é uma instituição financeira: não informe dados reais.

![Painel da conta](docs/screenshots/dashboard.png)

## Telas

| Login | Extrato |
|---|---|
| ![Login](docs/screenshots/login.png) | ![Extrato](docs/screenshots/extrato.png) |
| **Chaves PIX** | **Atividade da conta** |
| ![Chaves PIX](docs/screenshots/pix.png) | ![Histórico de atividade](docs/screenshots/atividade.png) |

<div align="center">
  <img src="docs/screenshots/comprovante.png" alt="Comprovante de transferência" width="70%">
</div>

## Funcionalidades

- Abertura e encerramento de conta, com validação de CPF/CNPJ.
- Depósito e saque.
- Transferência por PIX (chave ou conta) e TED, com confirmação do destinatário.
- Troca de senha e atualização do perfil.
- Painel com saldo, gráfico de entradas e saídas e notificações.
- Extrato paginado, com filtros e comprovante imprimível.
- Cadastro e remoção de chaves PIX (até 5 por conta).
- Histórico de atividade, com filtro de falhas.

## Como executar

O projeto roda localmente. Com Docker e Compose v2:

```bash
git clone https://github.com/adanwilliamdev/carranca-bank.git
cd carranca-bank
docker compose up -d --build
```

| Endereço | O que é |
|---|---|
| <http://localhost:8080> | Aplicação |
| <http://localhost:8080/swagger-ui.html> | Documentação da API (perfil `dev`) |
| <http://localhost:8080/actuator/health> | Saúde |

**Conta de demonstração** (perfil `dev`): `cliente@carrancabank.com` / `123456`

Para rodar pela IDE (Java 21 e Maven): `docker compose up -d db` e depois `SPRING_PROFILES_ACTIVE=dev mvn spring-boot:run`. Sem essa variável a aplicação sobe no perfil `prod`, que exige `DB_URL`, `DB_USERNAME` e `DB_PASSWORD`.

O depósito direto só existe no perfil `dev`.

### Configuração

Copie `.env.example` para `.env` e ajuste.

| Variável | Padrão | Descrição |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` (no Compose, `dev`) | `prod` desliga o Swagger e a conta de demonstração |
| `DB_URL` | `jdbc:postgresql://localhost:5432/carrancabank` | URL JDBC |
| `DB_USERNAME` / `DB_PASSWORD` | `carrancabank` | Obrigatórias em `prod` |
| `FORWARD_HEADERS_STRATEGY` | `none` | Use `framework` somente atrás de um proxy reverso |
| `SEGURANCA_MAX_TENTATIVAS` | `5` | Falhas até o bloqueio |
| `RATE_LIMIT_MAX_API` | `120` | Requisições por IP por minuto em `/api` |

## API

A API usa a sessão do login web e proteção CSRF.

| Método | Rota | Ação |
|---|---|---|
| `POST` | `/api/transferencia` | Transferir (aceita `Idempotency-Key`) |
| `POST` | `/api/deposito` | Depositar |
| `POST` | `/api/saque` | Sacar (`valor` e `senha`) |
| `GET` | `/api/comprovante/{codigo}` | Consultar comprovante |
| `GET` `POST` | `/api/pix/keys` | Listar e cadastrar chaves |
| `DELETE` | `/api/pix/keys/{id}` | Remover chave |
| `GET` | `/api/notificacoes` | Últimas movimentações |
| `GET` | `/api/auditoria` | Histórico paginado |
| `POST` | `/api/conta/encerrar` | Encerrar a conta |

## Arquitetura

```mermaid
flowchart LR
    B[Navegador] --> S[Spring Security<br/>+ rate limit]
    S --> W[Controllers web<br/>Thymeleaf]
    S --> A[API REST]
    W --> N[Serviços<br/>regras de negócio]
    A --> N
    N --> R[Repositórios JPA]
    R --> D[(PostgreSQL)]
    N -. aspecto @Auditado .-> D
```

## Decisões de engenharia

| Problema | Solução |
|---|---|
| Duas operações disputando o mesmo saldo | Lock pessimista, sempre em ordem de ID para evitar deadlock |
| Duplo clique ou reenvio de rede | `Idempotency-Key` com constraint única no banco |
| Sessão sequestrada movimentando dinheiro | Senha exigida em transferência, saque, troca de e-mail e encerramento |
| Adivinhação de senha | Bloqueio por conta (5 falhas em 15 min) e rate limit por IP |
| Chave PIX em nome de terceiro | CPF, e-mail e telefone precisam ser os do próprio cadastro |
| Sessão antiga após troca de e-mail ou encerramento | Todas as sessões do login são encerradas |
| Rastreabilidade | Auditoria *append-only*, protegida por trigger no PostgreSQL |
| Vazamento de detalhes internos | Erros inesperados retornam só um código de ocorrência |
| Servidor em UTC | Aplicação fixada em `America/Sao_Paulo` |

**Limite conhecido:** não há envio de código por e-mail ou SMS. A chave PIX confere o dado com o cadastro, mas não prova a posse do e-mail ou telefone.

## Tecnologias

| Camada | Ferramentas |
|---|---|
| Backend | Java 21, Spring Boot 4.2, Spring Security, Spring Data JPA, Spring Session |
| Banco | PostgreSQL 16, Flyway |
| Interface | Thymeleaf, Bootstrap 5.3, Chart.js, JavaScript |
| Testes | JUnit 5, Mockito, Testcontainers, JaCoCo |
| Infraestrutura | Docker, Docker Compose, GitHub Actions |

## Testes e CI

```bash
mvn verify   # testes e relatório de cobertura em target/site/jacoco
```

Os testes de integração com PostgreSQL usam Testcontainers e são pulados sem Docker. O GitHub Actions roda os testes, um smoke test com Docker Compose e publica a imagem no GitHub Container Registry.

## Próximos passos

- Limites diário e noturno de transferência.
- Descrição na transferência e nome do favorecido no extrato.
- Exportação do extrato em CSV e PDF.
- Verificação de e-mail e recuperação de senha.
- Ledger de partidas dobradas.

## Licença

Distribuído sob a [GNU Affero General Public License v3.0](LICENSE) (AGPL-3.0-only).

Você pode usar, estudar, modificar e redistribuir o código, desde que mantenha os avisos de autoria e licencie as versões derivadas sob a mesma licença. Quem oferecer uma versão modificada como serviço pela rede também precisa disponibilizar o código-fonte aos usuários. O software é fornecido sem garantias. Em caso de dúvida, vale o texto da licença.

Copyright © 2026 Adan William Oliveira Santos.

## Autor

**Adan William Oliveira Santos**, desenvolvedor backend (Java e Spring Boot).
[GitHub](https://github.com/adanwilliamdev) · [LinkedIn](https://www.linkedin.com/in/adan-william-9593163b7/)
