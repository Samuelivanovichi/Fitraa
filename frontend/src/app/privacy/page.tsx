"use client";

import React from "react";
import Link from "next/link";
import { ArrowLeft, Database, Lock, ShieldCheck, Trash2, UserCheck } from "lucide-react";
import { FitraaLogo } from "@/components/FitraaLogo";

export default function PrivacyLgpdPage() {
  return (
    <div className="min-h-dvh bg-canvas text-ink">
      <div className="mx-auto flex min-h-dvh w-full max-w-lg flex-col sm:border-x sm:border-hairline/60">
        <header className="sticky top-0 z-20 flex h-14 items-center justify-between border-b border-hairline bg-surface/95 px-4 backdrop-blur-xl">
          <FitraaLogo size="sm" showWordmark />
          <Link
            href="/settings"
            className="btn-secondary min-h-[36px] px-3 py-1.5 text-xs"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            <span>Voltar</span>
          </Link>
        </header>

        <main className="flex-1 space-y-5 px-4 py-6 pb-12">
          <div className="border-l-[3px] border-l-accent pl-3">
            <p className="lab-eyebrow text-accent">LGPD · Lei nº 13.709/2018</p>
            <h1 className="lab-heading mt-0.5 text-2xl">
              Privacidade e Proteção de Dados
            </h1>
            <p className="mt-1 text-xs text-ink-muted">
              Versão 2026-01 · Transparência no uso dos seus dados.
            </p>
          </div>

          <section className="editorial-card p-4 space-y-2.5 text-xs leading-relaxed text-ink-secondary">
            <div className="flex items-center gap-2 text-ink">
              <Database className="h-4 w-4 text-accent" />
              <h2 className="text-sm font-bold">1. Dados coletados e finalidade</h2>
            </div>
            <p>
              Coletamos apenas o necessário para operar sua conta e personalizar seus treinos:
            </p>
            <ul className="list-disc space-y-1 pl-4">
              <li>
                <strong className="text-ink">Cadastro:</strong> nome, e-mail e senha (armazenada exclusivamente em hash criptográfico Argon2id).
              </li>
              <li>
                <strong className="text-ink">Dados sensíveis de saúde (Art. 11º):</strong> peso, altura, idade, sexo biológico, lesões/limitações, sono e estresse — usados somente mediante consentimento específico para adaptar exercícios, cargas e recomendações.
              </li>
              <li>
                <strong className="text-ink">Histórico de treinos:</strong> rotinas, séries, cargas registradas e foto de perfil opcional (sem metadados EXIF/GPS).
              </li>
            </ul>
          </section>

          <section className="editorial-card p-4 space-y-2.5 text-xs leading-relaxed text-ink-secondary">
            <div className="flex items-center gap-2 text-ink">
              <Lock className="h-4 w-4 text-accent" />
              <h2 className="text-sm font-bold">2. Segurança técnica</h2>
            </div>
            <ul className="list-disc space-y-1 pl-4">
              <li>Senhas protegidas com <strong className="text-ink">Argon2id</strong> (nunca armazenadas em texto puro).</li>
              <li>Sessões com <strong className="text-ink">JWT de curta duração (15 min)</strong> + cookie <strong className="text-ink">HttpOnly / SameSite=Strict</strong> com rotação e revogação imediata no Redis.</li>
              <li>Proteção contra força bruta por IP e por conta, cabeçalhos CSP/HSTS e limpeza automática de metadados EXIF em fotos enviadas.</li>
              <li>Seus dados de treino e saúde não são vendidos nem compartilhados com terceiros ou APIs externas de IA — todo o processamento é local no servidor do FITRAA.</li>
            </ul>
          </section>

          <section className="editorial-card p-4 space-y-2.5 text-xs leading-relaxed text-ink-secondary">
            <div className="flex items-center gap-2 text-ink">
              <UserCheck className="h-4 w-4 text-accent" />
              <h2 className="text-sm font-bold">3. Seus direitos (Art. 18º da LGPD)</h2>
            </div>
            <p>Você pode exercer todos os seus direitos diretamente no app em <strong className="text-ink">Configurações → Privacidade &amp; LGPD</strong>:</p>
            <ul className="list-disc space-y-1 pl-4">
              <li><strong className="text-ink">Acesso e correção:</strong> editar ficha, lesões e preferências a qualquer momento.</li>
              <li><strong className="text-ink">Portabilidade:</strong> baixar uma cópia completa dos seus dados em JSON estruturado.</li>
              <li><strong className="text-ink">Revogação do consentimento:</strong> revisar ou revogar o consentimento de dados de saúde.</li>
              <li><strong className="text-ink">Eliminação definitiva:</strong> excluir sua conta e apagar imediatamente perfil, treinos, sessões e foto armazenada.</li>
            </ul>
          </section>

          <section className="editorial-card p-4 space-y-2 text-xs leading-relaxed text-ink-secondary">
            <div className="flex items-center gap-2 text-ink">
              <ShieldCheck className="h-4 w-4 text-accent" />
              <h2 className="text-sm font-bold">4. Retenção e Encarregado (DPO)</h2>
            </div>
            <p>
              Os dados permanecem ativos enquanto sua conta existir. Ao solicitar a exclusão da conta, todos os dados pessoais são removidos definitivamente, preservando apenas um registro técnico anonimizado de auditoria (sem nome, e-mail ou IP completo).
            </p>
            <p className="flex items-center gap-1.5 pt-1 text-ink">
              <Trash2 className="h-3.5 w-3.5 text-accent" />
              <span>Canal de privacidade / DPO: <strong>fitraa.app.oficial@gmail.com</strong></span>
            </p>
          </section>
        </main>
      </div>
    </div>
  );
}
