# Conformidade LGPD — Lei nº 13.709/2018 (FITRAA)

Este documento mapeia o tratamento de dados pessoais e dados pessoais sensíveis realizados pelo **FITRAA** em conformidade com a **Lei Geral de Proteção de Dados Pessoais (Lei nº 13.709/2018)**.

## 1. Inventário de Dados e Bases Legais

| Categoria | Dados Tratados | Finalidade | Base Legal (LGPD) |
| --- | --- | --- | --- |
| **Identificação e Autenticação** | Nome completo, e-mail, hash de senha (Argon2id) | Criação de conta, autenticação segura e recuperação de acesso | Art. 7º, V (Execução de contrato) |
| **Dados Sensíveis de Saúde** | Peso, altura, idade, sexo biológico, % gordura, lesões/limitações articulares, média de sono, nível de estresse e recuperação | Adaptação biomecânica de exercícios, proteção articular, cálculo de cargas seguras e recomendações de treino/suplementação | Art. 11º, I (Consentimento específico e destacado do titular) |
| **Histórico de Treinos** | Rotinas, calendário anual, exercícios executados, séries, repetições, cargas e notas | Acompanhamento de evolução, sequência de dias e gráficos no perfil | Art. 7º, V (Execução de contrato) |
| **Mídia Opcional** | Foto de perfil (avatar re-codificado sem metadados EXIF/GPS) | Personalização do perfil e do resumo de treino | Art. 7º, I (Consentimento) |
| **Segurança e Auditoria** | Eventos de login/exportação/exclusão, IP mascarado (`/24`) e User-Agent resumido | Prevenção à fraude, defesa contra invasões e rastreabilidade (Art. 37 e 48) | Art. 7º, IX (Legítimo interesse) e Art. 46 (Segurança) |

## 2. Princípios Aplicados (Art. 6º)

- **Minimização e Necessidade**: nenhum dado de localização, contato telefônico, CPF ou dado bancário é coletado; IPs de auditoria são mascarados para sub-rede; metadados EXIF/GPS de imagens enviadas são removidos automaticamente.
- **Processamento 100% Local**: os motores de prescrição de treino, prevenção de lesões e recomendação de suplementos rodam integralmente no backend próprio do FITRAA — **nenhum dado pessoal ou de saúde é enviado para APIs externas de IA de terceiros**.
- **Transparência**: página pública dedicada em `/privacy` acessível antes do cadastro e a qualquer momento em `Configurações → Privacidade & LGPD`.

## 3. Direitos do Titular (Art. 18º) e Endpoints Implementados

| Direito do Titular | Implementação no FITRAA | Endpoint / Tela |
| --- | --- | --- |
| **Confirmação e Acesso (Art. 18, I e II)** | Visualização do perfil, ficha, histórico, consentimentos e últimos eventos de segurança | `GET /api/v1/me`, `GET /api/v1/me/security-events`, `/profile`, `/settings` |
| **Correção (Art. 18, III)** | Edição livre de nome, medidas, lesões, preferências e foto de perfil | `PUT /api/v1/me`, `POST/DELETE /api/v1/me/avatar` |
| **Portabilidade (Art. 18, V)** | Exportação integral em JSON estruturado com metadados LGPD, perfil, rotinas, evolução e auditoria | `GET /api/v1/me/export` (`Configurações → Exportar dados`) |
| **Eliminação (Art. 18, VI)** | Exclusão permanente mediante confirmação de senha, com revogação imediata de sessões no Redis, remoção do avatar no S3/MinIO e exclusão em cascata no PostgreSQL | `DELETE /api/v1/me` (`Configurações → Excluir minha conta`) |
| **Revogação / Gestão de Consentimento (Art. 8º, §5º e Art. 18, IX)** | Registro com timestamp e versão da política no cadastro e atualização de consentimento a qualquer momento | `POST /api/v1/auth/register`, `PUT /api/v1/me/privacy/consent` |

## 4. Retenção e Descarte

- Os dados são mantidos apenas enquanto a conta estiver ativa.
- Na exclusão da conta (`DELETE /api/v1/me`), todas as tabelas vinculadas (`workout_splits`, `split_days`, `workout_items`, `training_logs`, `workout_set_logs`, `refresh_tokens`, `password_reset_tokens`, `shared_workouts`) são eliminadas em cascata (`ON DELETE CASCADE`) e o avatar é apagado do armazenamento S3/MinIO.
- Apenas um registro técnico anonimizado de auditoria (`user_id = NULL`, hash SHA-256 irreversível, sem nome ou e-mail) é mantido para comprovação de conformidade (Art. 37).

## 5. Encarregado pelo Tratamento de Dados (DPO)

Solicitações relacionadas à privacidade ou à LGPD podem ser enviadas para: **fitraa.app.oficial@gmail.com**.
