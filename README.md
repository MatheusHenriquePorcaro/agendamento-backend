# Marcai — API de agendamento online

![CI](https://github.com/MatheusHenriquePorcaro/agendamento-backend/actions/workflows/ci.yml/badge.svg)

API para um sistema de agendamento online com **múltiplos estabelecimentos** (barbearias, salões, clínicas). Cada estabelecimento tem login, serviços, equipe, folgas e uma **página pública** onde o cliente final marca horário sem criar conta. A assinatura mensal é cobrada via **Stripe**.

Projeto de portfólio. O front-end está em [agendamento-web](https://github.com/MatheusHenriquePorcaro/agendamento-web).

## Funcionalidades

- Cadastro de estabelecimento, login e recuperação de senha por e-mail
- Serviços com duração e preço; vários profissionais, cada um com a própria agenda
- Horário de funcionamento, dias de atendimento, folgas e feriados (de todos ou de um profissional)
- Página pública: horários livres calculados no servidor e agendamento sem login
- E-mail de confirmação para o cliente, aviso ao dono e e-mail de cancelamento
- Teste grátis de 14 dias e cobrança da assinatura (Stripe Checkout + webhook)

## Stack

| Camada | Tecnologia |
|---|---|
| Linguagem e framework | Java 21, Spring Boot 4.1 |
| Dados | PostgreSQL 16, Spring Data JPA (Hibernate), Flyway |
| Segurança | Spring Security, JWT (HS256), BCrypt |
| Integrações | Stripe (assinaturas), Resend (e-mails) |
| Infra | Docker, Docker Compose, GitHub Actions, Dependabot |

## Decisões técnicas

- **Sem horário duplo, mesmo com cliques simultâneos.** Além de conferir no servidor, o banco tem uma `EXCLUDE CONSTRAINT` (`btree_gist`) que impede dois agendamentos ativos sobrepostos para o mesmo profissional.
- **Isolamento entre estabelecimentos (multi-tenant).** O `tenantId` vem sempre do token JWT, nunca do corpo da requisição, e toda consulta filtra por ele.
- **Horários livres calculados no servidor.** O cliente só consegue agendar dentro do expediente, fora de folgas e no futuro. A lógica fica em uma classe pura (`SlotCalculator`), fácil de testar.
- **Webhook do Stripe verificado.** Assinatura HMAC-SHA256 em tempo constante e janela de 5 minutos contra replay.
- **E-mails só depois do commit.** Eventos transacionais (`AFTER_COMMIT`) enviados em segundo plano: se o agendamento falhar, nenhum e-mail sai.
- **Recuperação de senha segura.** O token enviado por e-mail nunca é guardado, só o hash SHA-256; expira em 60 minutos e vale uma vez. A resposta é igual exista o e-mail ou não.
- **Rotas fechadas por padrão.** Qualquer rota não listada na configuração é negada.

## Arquitetura

```
Controller (HTTP, validação)  →  Service (regras de negócio)  →  Repository (banco)

src/main/java/br/com/marcai/marcai/
├── security/      JWT, filtro de limite de requisições, regras de acesso, CORS, headers
├── auth/          cadastro, login, recuperação de senha
├── tenant/        estabelecimento, expediente e plano
├── user/          usuários e papéis (OWNER, STAFF)
├── catalog/       serviços
├── professional/  profissionais
├── timeoff/       folgas e feriados
├── appointment/   agenda, horários livres e página pública
├── billing/       Stripe (checkout e webhook)
├── mail/          e-mails (Resend) e eventos
└── common/        erros padronizados em JSON
src/main/resources/db/migration/   schema versionado (Flyway)
```

## Como rodar

Requisitos: Java 21, Maven e Docker.

```bash
docker compose up -d db      # PostgreSQL na porta 5433
mvn spring-boot:run          # API em http://localhost:8080
```

Saúde: `GET /actuator/health`. As migrations rodam sozinhas na primeira execução.
Sem `RESEND_API_KEY`, os e-mails aparecem no log (inclusive o link de recuperação de senha). Isso permite testar tudo sem conta de e-mail.

Testes: `mvn verify`.

### Variáveis de ambiente

Copie `.env.example` para `.env` (nunca envie o `.env` para o Git). Em produção, use `SPRING_PROFILES_ACTIVE=prod`: nesse perfil não há valores padrão e a aplicação não sobe se faltar um segredo.

| Variável | Para que serve |
|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Conexão com o PostgreSQL |
| `JWT_SECRET` | Chave de assinatura dos tokens (mínimo 32 caracteres) |
| `CORS_ORIGINS` | Endereços do front-end autorizados |
| `APP_BASE_URL` | Endereço do front (links nos e-mails e retorno do Stripe) |
| `STRIPE_SECRET_KEY`, `STRIPE_PRICE_ID`, `STRIPE_WEBHOOK_SECRET` | Cobrança da assinatura |
| `RESEND_API_KEY`, `MAIL_FROM` | Envio de e-mails |

## Endpoints

| Método | Rota | Acesso |
|---|---|---|
| POST | `/api/auth/register`, `/login`, `/forgot-password`, `/reset-password` | público |
| GET | `/api/me` | logado |
| GET, POST, PUT, DELETE | `/api/services` | leitura: dono e equipe; escrita: dono |
| GET, POST, PUT | `/api/professionals` | leitura: dono e equipe; escrita: dono |
| GET, POST, DELETE | `/api/time-off` | dono |
| GET, PUT | `/api/settings` | dono |
| GET, PATCH | `/api/appointments`, `/{id}/cancel` | dono e equipe |
| GET | `/api/public/{slug}`, `/services`, `/professionals`, `/availability` | público |
| POST | `/api/public/{slug}/appointments` | público |
| POST | `/api/billing/checkout` | dono |
| POST | `/api/billing/webhook` | Stripe (assinatura verificada) |

## Segurança

Senhas com BCrypt (custo 12), tokens JWT com expiração e emissor validados, limite de requisições por IP em login e página pública, validação de entrada, erros sem detalhes internos, HSTS e CSP restritiva, SQL somente parametrizado via JPA e container sem permissões de administrador. Dependências monitoradas pelo Dependabot.

## Próximos passos

- Lembretes automáticos antes do horário e cancelamento pelo próprio cliente
- Verificação de e-mail e login em dois passos
- Refresh token
- Horário de trabalho individual por profissional
- Limite de requisições distribuído (Redis) para várias instâncias

## Autor

Matheus Henrique Porcaro
