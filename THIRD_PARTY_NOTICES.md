# Avisos de Terceiros, Direitos Autorais e Licenças (Third-Party Notices)

O **FITRAA** utiliza projetos de código aberto, fontes tipográficas, ícones e bases de dados de exercícios. Abaixo estão listados os respectivos direitos autorais e licenças.

---

## 1. Catálogo de Exercícios

- **ExerciseDB Open Dataset (`exercisedb-v1-catalog.json`)**: estrutura base de identificadores, grupos musculares e demonstrações de exercícios inspirada/derivada da base pública **ExerciseDB** (https://github.com/ExerciseDB / https://www.exercisedb.dev).
  - Enriquecimentos de nomes populares em português (pt-BR), espanhol (es), classificações biomecânicas, equivalências calistênicas e instruções passo a passo foram adaptados e curados especificamente para o FITRAA.
  - Caso publique o aplicativo comercialmente utilizando mídia externa, verifique os termos vigentes da fonte de mídia escolhida em `EXERCISE_INGESTION_SOURCE_FILE` / `EXERCISE_INGESTION_SOURCE_URL` ou substitua por ilustrações próprias.

## 2. Fontes Tipográficas e Ícones

- **Space Grotesk** — Copyright © Florian Karsten (via Google Fonts), licenciada sob **SIL Open Font License 1.1 (OFL-1.1)**.
- **Barlow Condensed** — Copyright © Jeremy Tribby (via Google Fonts), licenciada sob **SIL Open Font License 1.1 (OFL-1.1)**.
- **JetBrains Mono** — Copyright © JetBrains s.r.o. (via Google Fonts), licenciada sob **SIL Open Font License 1.1 (OFL-1.1)**.
- **Lucide Icons (`lucide-react`)** — Copyright © Lucide Contributors, licenciado sob **ISC License**.

## 3. Dependências Backend (Java / Spring Boot)

| Biblioteca | Licença | Detentor de Direitos |
| --- | --- | --- |
| Spring Boot 3.4 / Spring Framework / Spring Security / Spring Data | Apache License 2.0 | Broadcom Inc. / VMware / Pivotal |
| PostgreSQL JDBC Driver (`org.postgresql:postgresql`) | BSD-2-Clause | PostgreSQL Global Development Group |
| Flyway (`org.flywaydb`) | Apache License 2.0 | Redgate Software Ltd. |
| Bouncy Castle (`bcprov-jdk18on`) | MIT-style License | Legion of the Bouncy Castle Inc. |
| JJWT (`io.jsonwebtoken`) | Apache License 2.0 | Les Hazlewood / JJWT Contributors |
| AWS SDK for Java v2 (`software.amazon.awssdk:s3`) | Apache License 2.0 | Amazon Web Services, Inc. |
| Springdoc OpenAPI (`org.springdoc`) | Apache License 2.0 | Springdoc Contributors |
| Project Lombok (`org.projectlombok:lombok`) | MIT License | The Project Lombok Authors |
| JUnit 5 / Mockito / AssertJ (escopo de testes) | EPL-2.0 / MIT / Apache 2.0 | Respectivos autores |

## 4. Dependências Frontend (Next.js / React)

| Biblioteca | Licença | Detentor de Direitos |
| --- | --- | --- |
| Next.js 15 (`next`) | MIT License | Vercel, Inc. |
| React 19 / React DOM (`react`, `react-dom`) | MIT License | Meta Platforms, Inc. |
| Tailwind CSS 3 (`tailwindcss`) | MIT License | Tailwind Labs, Inc. |
| TypeScript (`typescript`) | Apache License 2.0 | Microsoft Corporation |
| ESLint (`eslint`) | MIT License | OpenJS Foundation |
| PostCSS / Autoprefixer | MIT License | Andrey Sitnik |

## 5. Serviços de Infraestrutura (Docker Compose)

- **PostgreSQL 16** — PostgreSQL License (PostgreSQL Global Development Group).
- **Redis 7** — RSALv2 / SSPLv1 (Redis Ltd.) — utilize imagem compatível com a licença desejada em produção (ex.: Redis ou Valkey BSD-3-Clause).
- **MinIO (`pgsty/minio`)** — GNU AGPL v3.0 (MinIO, Inc.).
- **Eclipse Temurin OpenJDK 21** — GPLv2 with Classpath Exception (Eclipse Foundation).
- **Node.js 22** — MIT License (OpenJS Foundation).

## 6. Referências Científicas Utilizadas nos Motores de Domínio

As faixas de volume, progressão, segurança de carga e suplementação foram modeladas com base em consensos públicos da literatura de Educação Física e Nutrição Esportiva:

- **ISSN (International Society of Sports Nutrition)** — Position Stands sobre Creatina (Kreider et al., 2017), Proteína e Exercício (Jäger et al., 2017), Cafeína (Guest et al., 2021) e Beta-Alanina (Trexler et al., 2015).
- **ACSM (American College of Sports Medicine)** — Diretrizes de prescrição de treinamento resistido e recuperação.
- **Schoenfeld, B. J. et al.** — Evidências de hipertrofia muscular, relação estímulo-fadiga (SFR) e volume semanal.
