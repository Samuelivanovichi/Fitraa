# Conformidade LGPD — Lei nº 13.709/2018 (FITRAA)

Este documento descreve de forma transparente e completa o tratamento de dados pessoais e dados pessoais sensíveis realizado pelo **FITRAA**, em conformidade com a **Lei Geral de Proteção de Dados Pessoais (Lei nº 13.709/2018 — LGPD)** e as diretrizes da **ANPD**.

## 1. Inventário de Dados e Bases Legais

| Categoria | Dados Tratados | Finalidade | Base Legal (LGPD) |
| --- | --- | --- | --- |
| **Identificação e Autenticação** | Nome completo, e-mail, código de amizade, hash Argon2id da senha | Criação de conta, autenticação segura, recuperação de acesso e login Google | Art. 7º, V (Execução de contrato) |
| **Dados Sensíveis de Saúde (Art. 5º, II)** | Peso, altura, sexo biológico, % de gordura, lesões/limitações articulares, horas de sono, nível de estresse e recuperação | Adaptação biomecânica de exercícios, proteção articular e acompanhamento de cargas | Art. 11º, I (**Consentimento específico e destacado**, opcional e revogável a qualquer momento) |
| **Rotinas, Equipamentos e Esportes** | Aparelhos de academia/casa, esportes praticados, rotinas, calendário anual, séries, repetições, cargas e evolução | Organização dos treinos e cálculo automático de progressão individual | Art. 7º, V (Execução de contrato) |
| **Recursos Sociais Opcionais** | Foto de perfil, stories (24h), fotos no feed (7 dias), reações, comentários, lista de amigos, convites de treino em dupla e tickets de denúncia | Interação voluntária entre amigos aceitos e segurança da comunidade | Art. 7º, I (Consentimento) e Art. 7º, IX (Segurança e prevenção a abusos) |
| **Segurança e Auditoria** | Eventos de login, alteração de senha, consentimentos, exportação e exclusão, IP mascarado (`/24`) e User-Agent resumido | Proteção contra ataques, prevenção à fraude e rastreabilidade (Art. 37 e 48) | Art. 7º, IX (Legítimo interesse) e Art. 46 (Segurança da informação) |

## 2. Consentimento Específico, Destacado e Revogável (Art. 8º e Art. 11º)

- O aceite da Política de Privacidade e o consentimento para tratamento de **dados sensíveis de saúde** são coletados de forma **separada, clara e jamais pré-marcada** (opt-in explícito), tanto no cadastro com e-mail quanto no login com Google.
- O usuário pode consultar ou **revogar o consentimento de dados sensíveis a qualquer momento** em `Configurações → Privacidade e LGPD` (`PUT /api/v1/me/privacy/consent`). Ao revogar, o servidor bloqueia imediatamente a gravação de novos dados sensíveis de saúde.

## 3. Proteção a Crianças e Adolescentes (Art. 14º)

- O FITRAA é destinado a maiores de **18 anos** (ou adolescentes de 14 a 17 anos exclusivamente com ciência e autorização expressa dos pais ou responsáveis legais).

## 4. Operadores e Transferência Internacional de Dados (Art. 33º e Res. CD/ANPD nº 19/2024)

Para operar o aplicativo com rapidez e segurança, o FITRAA utiliza operadores de nuvem com criptografia em trânsito (TLS 1.3) e controle de acesso restrito:

| Operador | Finalidade | Localização |
| --- | --- | --- |
| **Render** | Hospedagem do servidor da API | Estados Unidos (Virginia) |
| **Supabase (PostgreSQL + Storage)** | Banco de dados criptografado com RLS e armazenamento de mídias | Brasil (São Paulo — `sa-east-1`) / nuvem gerenciada |
| **Upstash Redis** | Controle temporário de sessões revogadas e limites anti-ataque | Nuvem gerenciada com TLS |
| **Google (OAuth / SMTP)** | Login opcional com Google e envio de e-mails de senha/suporte | Estados Unidos / Global |
| **ExerciseDB CDN (Cloudflare)** | Entrega somente de GIFs públicos de demonstração de exercícios (nenhum dado pessoal enviado) | Global CDN |

**Os dados pessoais e de saúde do usuário nunca são vendidos, alugados ou enviados para APIs externas de anúncios ou IA de terceiros.** Todos os motores de recomendação de treinos e cargas rodam integralmente no servidor próprio do FITRAA.

## 5. Decisões Automatizadas (Art. 20º)

- O FITRAA sugere rotinas, ajustes de carga e cuidados articulares de forma automatizada com base na ficha técnica informada. O titular tem total autonomia para editar manualmente qualquer treino, exercício ou carga a qualquer momento e pode solicitar esclarecimentos pelo canal de suporte.

## 6. Direitos do Titular (Art. 18º)

| Direito do Titular | Como exercer no FITRAA | Endpoint / Tela |
| --- | --- | --- |
| **Confirmação e Acesso (Art. 18, I e II)** | Perfil, ficha técnica, status de consentimentos e registro dos últimos eventos de segurança | `GET /api/v1/me`, `GET /api/v1/me/security-events` |
| **Correção (Art. 18, III)** | Edição livre de nome, medidas, equipamentos, lesões e avatar | `PUT /api/v1/me` |
| **Portabilidade (Art. 18, V)** | Exportação completa em arquivo `.json` estruturado | `GET /api/v1/me/export` (`Configurações → Exportar dados`) |
| **Eliminação (Art. 18, VI)** | Exclusão permanente imediata (com suporte tanto para contas com senha quanto contas Google) | `DELETE /api/v1/me` (`Configurações → Excluir minha conta`) |
| **Revogação do Consentimento (Art. 18, IX)** | Controle granular de consentimento de dados de saúde com 1 toque | `PUT /api/v1/me/privacy/consent` (`Configurações → Privacidade e LGPD`) |

## 7. Retenção e Descarte Automático (Art. 15º e Art. 16º)

- **Stories:** expiram em **24 horas** e são eliminados automaticamente do banco e do armazenamento de mídia.
- **Posts do Feed:** expiram em **7 dias** e são eliminados automaticamente do banco e do armazenamento de mídia.
- **Tokens expirados/revogados:** purgados automaticamente após **7 dias** (tokens de redefinição após **24 horas**).
- **Exclusão de conta:** apaga em cascata todos os dados pessoais, treinos, mídias sociais, avatar e evidências no armazenamento, revoga todas as sessões ativas e limpa o cache local do dispositivo; apenas um evento técnico anonimizado (`user_id = NULL`, HMAC-SHA256 irreversível sem PII) é retido por até 365 dias para cumprimento do Art. 37.

## 8. Medidas Técnicas de Segurança (Art. 46º)

- Senhas protegidas com **Argon2id** (19 MiB, padrão OWASP) + bloqueio contra senhas vazadas/comuns.
- Tokens JWT assinados com HS256, rotação de refresh tokens com detecção de reuso, vinculação por tipo de cliente (`WEB`/`MOBILE`) e bloqueio anti-força-bruta por conta e por IP.
- Links de mídia social assinados temporariamente com **HMAC-SHA256**, re-codificação obrigatória de imagens (remoção completa de EXIF/GPS, bloqueio de decompression bombs e polyglots) e Row-Level Security (RLS) ativo em todas as tabelas PostgreSQL.
- No Android: `allowBackup="false"`, tráfego exclusivamente HTTPS (`usesCleartextTraffic="false"`), armazenamento de tokens no Android Keystore (`SecureStore`), proteção anti-tapjacking e guarda global de autenticação contra deep links.

## 9. Controlador e Encarregado de Dados (DPO — Art. 41º)

- **Controlador:** Equipe FITRAA (Aplicativo de Treinamento e Evolução Física)
- **Canal oficial do Encarregado (DPO) e Suporte LGPD:** **fitraa.suporte.oficial@gmail.com**
