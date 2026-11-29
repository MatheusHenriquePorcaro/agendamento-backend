# Marcai — API de agendamento online (SaaS multi-tenant)

Backend em **Java 21 + Spring Boot 4.1 + PostgreSQL 16**. Cada estabelecimento (barbearia, clínica, salão…) é um *tenant*:
tem seu login, seus serviços, sua agenda e uma **página pública** onde o cliente final marca horário sem criar conta.
A assinatura mensal do Marcai é cobrada via **Stripe Checkout**.

> Versão 2: inclui e-mails (Resend), recuperação de senha, vários profissionais e folgas/feriados.
> A versão 1 já foi executada sem erros; as novidades da v2 ainda precisam ser testadas — rode `mvn verify`.

## Estrutura

```
src/main/java/br/com/marcai/marcai/
├── MarcaiApplication.java      ponto de entrada
├── config/    AppProperties    lê o bloco "app:" do application.yml
├── security/  SecurityConfig   regras de acesso, CORS, headers, BCrypt
│              JwtConfig/JwtService   emite e valida tokens (HS256)
│              RateLimitFilter  limite de requisições por IP
├── common/    ApiException(+Handler)   erros em JSON padronizado
├── tenant/    Tenant, TenantService, MeController
├── user/      AppUser, Role (OWNER, STAFF)
├── auth/      cadastro e login
├── catalog/   serviços oferecidos (nome, duração, preço)
├── appointment/  agenda: horários livres, agendar, cancelar, página pública
└── billing/   Stripe: checkout + webhook com assinatura verificada
src/main/resources/db/migration/V1__init.sql   schema (Flyway)
```

Fluxo em camadas: **Controller** (HTTP) → **Service** (regras) → **Repository** (banco).

## Rodar localmente

```bash
docker compose up -d db          # Postgres na porta 5433 (não mexe no seu banco antigo)
mvn spring-boot:run              # ou ▶ no IntelliJ (classe MarcaiApplication)
```

Teste pelo arquivo `http/marcai.http` (IntelliJ HTTP Client). A API sobe em http://localhost:8080.
Saúde: `GET /actuator/health`.

## Endpoints

| Método | Rota | Quem | O que faz |
|---|---|---|---|
| POST | `/api/auth/register` | público | cria estabelecimento + dono, 14 dias grátis |
| POST | `/api/auth/login` | público | devolve token JWT |
| GET | `/api/me` | logado | dados do usuário e da assinatura |
| GET/POST/PUT/DELETE | `/api/services` | GET: dono/equipe · resto: dono | cadastro de serviços |
| GET | `/api/appointments?from&to` | dono/equipe | agenda do período |
| PATCH | `/api/appointments/{id}/cancel` | dono/equipe | cancela |
| GET | `/api/public/{slug}` · `/services` · `/availability` | público | vitrine e horários livres |
| POST | `/api/public/{slug}/appointments` | público | cliente agenda |
| POST | `/api/auth/forgot-password` · `/reset-password` | público | recuperação de senha por e-mail |
| GET/POST/PUT | `/api/professionals` | GET: dono/equipe · resto: dono | profissionais |
| GET/POST/DELETE | `/api/time-off` | dono | folgas e feriados (todos ou 1 profissional) |
| GET/PUT | `/api/settings` | dono | expediente e dias de funcionamento |
| GET | `/api/public/{slug}/professionals` | público | profissionais ativos |
| POST | `/api/billing/checkout` | dono | link de pagamento Stripe |
| POST | `/api/billing/webhook` | Stripe | atualiza status da assinatura |

## Segurança implementada

- Senhas com **BCrypt (custo 12)**; login com resposta genérica e tempo igual para e-mail inexistente.
- **JWT** com expiração (60 min) e emissor validado; segredo ≥ 32 caracteres obrigatório; no perfil `prod` não há valor padrão.
- **Isolamento entre clientes (tenants):** o `tenantId` vem sempre do token, nunca do corpo da requisição; toda consulta filtra por ele.
- Papéis OWNER/STAFF; qualquer rota não listada é **bloqueada** (`denyAll`).
- **Rate limit** por IP em login/cadastro (10/min) e página pública (60/min).
- Validação de entrada (Bean Validation), respostas de erro sem stack trace, actuator só com `health`.
- Headers: HSTS, CSP restritiva, sem sessão/cookie (API stateless → sem CSRF).
- SQL só via JPA parametrizado (sem concatenação).
- **Sem horário duplo:** conferência no servidor + `EXCLUDE` constraint no PostgreSQL (vale mesmo com 2 cliques simultâneos).
- Stripe: cartão digitado no Stripe (nunca no seu servidor); webhook com **assinatura HMAC + janela de 5 min**.
- Container roda como usuário não-root; imagem sem ferramentas de build.

## Pagamentos (Stripe)

1. Crie conta em stripe.com, ative o **modo teste**.
2. Crie um Produto com preço recorrente mensal → copie o `price_...` para `STRIPE_PRICE_ID`.
3. Copie a chave secreta de teste para `STRIPE_SECRET_KEY`.
4. Local: instale a Stripe CLI e rode `stripe listen --forward-to localhost:8080/api/billing/webhook`; copie o `whsec_...` para `STRIPE_WEBHOOK_SECRET`.
5. Produção: cadastre `https://SEU-DOMINIO/api/billing/webhook` em Developers → Webhooks, eventos:
   `checkout.session.completed`, `customer.subscription.updated`, `customer.subscription.deleted`, `invoice.payment_failed`.

Para vender no Brasil com Pix/boleto, avalie também Mercado Pago ou Asaas (o desenho em `billing/` permite trocar).

## Deploy (caminho recomendado para começar)

1. **Código no GitHub** (o `.env` nunca vai; já está no `.gitignore`).
2. **Banco gerenciado:** Neon, Supabase, Railway ou AWS RDS (PostgreSQL 16, backup automático ligado, SSL).
3. **API em container:** Render, Railway, Fly.io ou AWS (App Runner/ECS) usando o `Dockerfile`.
   Variáveis: `SPRING_PROFILES_ACTIVE=prod`, `DB_URL` (`jdbc:postgresql://host:5432/db?sslmode=require`), `DB_USER`, `DB_PASSWORD`,
   `JWT_SECRET`, `CORS_ORIGINS`, `APP_BASE_URL`, `STRIPE_*`.
4. **Domínio + HTTPS** (a maioria das plataformas emite o certificado) e, se possível, **Cloudflare** na frente (WAF, DDoS, rate limit global).
5. Front-end (próxima etapa) em Vercel/Netlify/Cloudflare Pages, com o domínio em `CORS_ORIGINS`.

### Checklist antes de lançar

- [ ] `JWT_SECRET` e senha do banco gerados aleatoriamente, guardados no cofre da plataforma
- [ ] Banco **não** exposto à internet pública (só a API acessa)
- [ ] Backup automático do banco **e um teste de restauração**
- [ ] HTTPS obrigatório; teste em securityheaders.com e ssllabs.com
- [ ] Chaves Stripe de produção só depois de testar tudo com chaves de teste
- [ ] Monitoramento (UptimeRobot) e logs; alerta de erro (Sentry)
- [ ] Termos de uso e **Política de Privacidade (LGPD)**: você guarda nome, e-mail e telefone de terceiros
- [ ] Rodar o teste de invasão básico (OWASP ZAP) contra o ambiente de teste

## E-mails

Usa o [Resend](https://resend.com). Sem `RESEND_API_KEY` os e-mails **aparecem no log** do IntelliJ (inclusive o link de recuperação de senha),
então dá para testar tudo sem criar conta. Para enviar de verdade: crie a conta, gere a chave e, para escrever de um endereço seu
(ex.: `agendamento@seudominio.com.br`), verifique o domínio no painel. Antes disso o Resend só permite enviar para o seu próprio e-mail.
Os e-mails saem **depois** do registro no banco (se o agendamento falhar, nenhum e-mail sai) e são enviados em segundo plano.

## Limitações conhecidas (próximos passos)

- Sem lembretes automáticos antes do horário (precisa de tarefa agendada) nem cancelamento pelo próprio cliente.
- Sem verificação de e-mail e 2FA. Após redefinir a senha, tokens de login já emitidos continuam valendo até expirar (60 min).
- Sem refresh token (login expira em 60 min).
- Expediente único para todos os profissionais (a folga individual existe, o horário individual não).
- Rate limit em memória (com várias instâncias, adicionar limite no Cloudflare/Redis).

## Se algo não compilar

Este código usa Spring Boot 4 / Spring Security 7 / Jackson 3 (pacote `tools.jackson`). Se o IntelliJ ou o Maven reclamar, copie a mensagem exata de erro e envie no chat: os pontos mais sensíveis são
`security/SecurityConfig.java` (DSL de headers), `security/JwtConfig.java` e `billing/BillingService.java` (JsonMapper).

## GitHub

1. Crie um repositório **privado e vazio** no GitHub (sem README/.gitignore/licença).
2. Na pasta do projeto: `git init -b main`, `git add .`, confira com `git status` que **não** aparecem `.env` nem `target/`, depois `git commit -m "Versão inicial"`, `git remote add origin <URL>` e `git push -u origin main`.
3. Aba **Actions**: o CI compila e roda os testes a cada push. O Dependabot abre pull requests quando uma dependência tiver atualização/vulnerabilidade.
4. **Nunca** envie `.env`, chaves do Stripe/Resend ou senhas. Em produção, use as variáveis de ambiente da hospedagem.
