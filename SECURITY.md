# Política e Arquitetura de Segurança — FITRAA

Este documento descreve os controles técnicos de segurança implementados no FITRAA e o procedimento para reporte responsável de vulnerabilidades.

## 1. Autenticação e Gestão de Sessão

- **Hash de Senha (Argon2id)**: implementado via Bouncy Castle (`Argon2PasswordHasherAdapter`) com parâmetros `memory=19456 KB`, `iterations=2`, `parallelism=1`, salt aleatório de 16 bytes e execução fora de transações de banco de dados (evitando exaustão de pool HikariCP). Inclui verificação *dummy* em e-mails inexistentes para mitigar ataques de enumeração por tempo de resposta (*timing side-channel*).
- **Access Token JWT (15 minutos)**: assinado com HMAC-SHA256 (chave mínima de 256 bits) contendo `jti`, `iat`, `exp`, `sub` e `iss`. Validado com verificação *fail-closed* contra blacklist e marca d'água de revogação global por usuário no Redis (`JwtAuthenticationFilter`).
- **Refresh Token Opaco Rotativo**: 256 bits de entropia criptográfica (`SecureRandom`), armazenado no PostgreSQL apenas em hash SHA-256, entregue exclusivamente em cookie `HttpOnly`, `SameSite=Strict`, `Path=/api/v1/auth` e `Secure=true` (em produção HTTPS). Reutilização de token já rotacionado revoga toda a família de sessões.
- **Encerramento Global**: `POST /api/v1/auth/logout-all`, redefinição/troca de senha e exclusão de conta revogam imediatamente todos os refresh tokens e invalidam JWTs emitidos anteriormente.

## 2. Proteção contra Abuso e Força Bruta

- **Rate Limiting Distribuído (Redis)** (`AuthRateLimitFilter`): limites dedicados por IP em login, cadastro, refresh, recuperação/troca de senha, upload de avatar, exportação LGPD, exclusão de conta, compartilhamento público e geração de treinos.
- **Bloqueio por Conta (*Account Lockout*)**: em `LoginUserUseCase`, após 10 tentativas falhas em 15 minutos para o mesmo e-mail (chaveado via SHA-256 no Redis), a conta sofre bloqueio temporário independente de rotação de IP.
- **Anti-Enumeração**: `POST /api/v1/auth/forgot-password` retorna resposta genérica idêntica para e-mails cadastrados ou inexistentes.

## 3. Segurança de API, Entrada e Arquivos

- **Isolamento de Propriedade (Anti-IDOR)**: todos os recursos (rotinas, dias, exercícios da rotina, registros de treino, séries, avatares e exclusão de conta) validam propriedade estrita via `OwnershipGuard.assertOwnedBy(...)`.
- **Validação Estrita de Entrada**: Jakarta Bean Validation (`@Valid`) em todos os DTOs + `spring.jackson.deserialization.fail-on-unknown-properties=true`.
- **Upload Seguro de Avatares (`UserAvatarService`)**:
  - Limite máximo de 5 MB e dimensões máximas de 4096×4096 px.
  - Validação por assinatura binária (*magic bytes*) para JPEG, PNG e WebP.
  - Re-codificação completa de JPEG/PNG via `ImageIO` (eliminando payloads ocultos e removendo metadados EXIF/GPS).
  - Bloqueio de arquivos WebP `VP8X` contendo chunks `EXIF`/`XMP`.
  - Avatares servidos com `Cache-Control: private, no-transform` e `X-Robots-Tag: noindex, nofollow`.
- **Erros Seguros (RFC 7807)**: `GlobalExceptionHandler` retorna `application/problem+json` sem jamais expor stack traces, SQL ou detalhes internos (`server.error.include-stacktrace=never`).

## 4. Cabeçalhos HTTP e Frontend

- **Backend (`SecurityConfig`)**: `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: strict-origin-when-cross-origin`, `Content-Security-Policy: default-src 'none'; frame-ancestors 'none'`, `Permissions-Policy`, `X-Permitted-Cross-Domain-Policies: none` e `Strict-Transport-Security` (HSTS 1 ano com `includeSubDomains` quando `COOKIE_SECURE=true`).
- **Frontend (`next.config.ts`)**: `Content-Security-Policy`, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy`, `Permissions-Policy`, `Cross-Origin-Opener-Policy: same-origin` e `X-DNS-Prefetch-Control: off`.
- **Swagger / Actuator**: desabilitados por padrão em produção (`FITRAA_SWAGGER_ENABLED=false`, apenas `/actuator/health` sem detalhes internos).

## 5. Auditoria de Segurança

- Eventos sensíveis (`REGISTER`, `LOGIN_SUCCESS`, `LOGIN_FAILED`, `LOGIN_LOCKED`, `DATA_EXPORTED`, `CONSENT_UPDATED`, `ACCOUNT_DELETION_DENIED`, `ACCOUNT_DELETED`) são registrados na tabela `security_audit_logs` com IP mascarado (`/24` em IPv4 ou prefixo em IPv6) e identificador de sujeito em SHA-256.

## 6. Checklist Antes de Publicar em Produção

- [ ] Substituir todas as credenciais padrão do `.env` (`JWT_SECRET`, `POSTGRES_PASSWORD`, `REDIS_PASSWORD`, `MINIO_ROOT_PASSWORD`).
- [ ] Configurar HTTPS/TLS no proxy reverso (Nginx/Caddy/Cloudflare) com `COOKIE_SECURE=true` e `TRUST_PROXY_HEADERS=true`.
- [ ] Restringir `CORS_ALLOWED_ORIGINS` exclusivamente ao domínio oficial do app.
- [ ] Manter `FITRAA_SWAGGER_ENABLED=false` e `FITRAA_MAIL_DEV_LOG_RESET_LINK=false`.
- [ ] Nunca versionar `.env`, chaves `.keystore`/`.jks`/`.p12` ou arquivos de credenciais (protegidos em `.gitignore`).

## 7. Reporte Responsável de Vulnerabilidades

Se você encontrar uma falha de segurança, **não abra uma issue pública**. Envie os detalhes reproduzíveis para **fitraa.app.oficial@gmail.com** com o assunto `[SECURITY] FITRAA`.
