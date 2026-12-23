# FITRAA

Aplicativo de planejamento e acompanhamento de treinos de musculação e calistenia, feito em Java 21 com Spring Boot no backend e Next.js com TypeScript no frontend.

O sistema ajuda a montar fichas de treino adaptadas ao perfil de cada pessoa (objetivo, dias disponíveis, equipamentos e lesões), acompanhar a execução diária com cronômetro adaptado à cadência e visualizar a consistência ao longo do ano respeitando feriados.

## O que o sistema tem
- **Tela de Treino do Dia:** mostra o treino agendado para hoje com cronômetro adaptativo (séries tradicionais, cluster, rest-pause, myo-reps, dropset, emom, amrap e cadência `X-X-X-X`), registro de carga/repetições, troca para treino em casa (peso corporal), troca pelo treino de outro dia ou geração de treino sob medida, além do compartilhamento de resumo em imagem.
- **Calendário e Rotinas:** calendário anual integrado com feriados brasileiros e ajuste automático da semana, gerenciamento de múltiplas rotinas (criação manual, edição, duplicação, exportação/importação por código) e catálogo com exercícios ilustrados.
- **Montagem e Acompanhamento:** gerador local de fichas com 14 divisões de treino (Full Body, AB, Upper/Lower, PPL, ABC, ABCD, ABCDE, entre outras), filtros automáticos para lesões articulares e sugestões de progressão de carga ou troca pontual de exercícios estagnados.
- **Perfil e Evolução:** foto de perfil com recorte, ficha técnica do atleta, gráficos de consistência diária e mensal, sequência de dias treinados, histórico de cargas por exercício e rotinas compartilhadas.
- **Configurações e Privacidade:** temas claro/escuro, paletas de cores, idioma (pt-BR, en, es), sons do cronômetro, ferramentas de treino (calculadora de anilhas, 1RM e descanso livre), controle de sessões, auditoria de acessos, exportação e exclusão de dados conforme a LGPD.

## O que precisa para rodar
- Docker e Docker Compose
- Para rodar os testes localmente: Java 21, Maven e Node 22

## Como executar
Copie o arquivo de exemplo de variáveis de ambiente:
```bash
cp .env.example .env
```

Suba os contêineres (PostgreSQL, Redis, MinIO, Backend e Frontend):
```bash
docker-compose up -d --build
```

Depois é só abrir:
- App: `http://localhost:3000`
- Saúde da API: `http://localhost:8080/api/v1/health`

Para rodar os testes do backend:
```bash
cd backend
mvn test
```

Para rodar os testes e o build do frontend:
```bash
cd frontend
npx tsc --noEmit
npm test
npm run build
```

## Documentação e licenças
- Segurança: [SECURITY.md](SECURITY.md)
- Privacidade e LGPD: [PRIVACY_LGPD.md](PRIVACY_LGPD.md)
- Créditos e bibliotecas de terceiros: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)
- Licença: [LICENSE](LICENSE)
