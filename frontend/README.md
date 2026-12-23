# FITRAA Frontend

Aplicação web em Next.js 15 (App Router), React 19, TypeScript e Tailwind CSS conectada à API REST do FITRAA.

## Desenvolvimento local

```bash
cp .env.example .env.local
npm install
npm run dev
```

A aplicação roda em `http://localhost:3000` e consome a API definida em `NEXT_PUBLIC_API_URL` (padrão `http://localhost:8080`).

## Scripts

- `npm run dev` — servidor de desenvolvimento
- `npm run typecheck` — verificação estrita de tipos (`tsc --noEmit`)
- `npm run lint` — verificação ESLint
- `npm run build` — build de produção (`output: "standalone"`)
