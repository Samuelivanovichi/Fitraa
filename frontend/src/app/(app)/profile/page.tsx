"use client";

import React from "react";
import { AvatarUploader } from "@/components/profile/AvatarUploader";
import { ProfileInfoSection } from "@/components/profile/ProfileInfoSection";
import { ProfileProgressSection } from "@/components/profile/ProfileProgressSection";
import { ProfileSettingsSection } from "@/components/profile/ProfileSettingsSection";
import { useAuth } from "@/contexts/AuthContext";
import { useLanguage } from "@/contexts/LanguageContext";

export default function ProfilePage() {
  const { user } = useAuth();
  const { t } = useLanguage();

  return (
    <div className="space-y-8">
      <header className="flex items-center gap-4 border-b border-hairline pb-4">
        <AvatarUploader size="lg" showControls={false} />
        <div className="min-w-0">
          <p className="lab-eyebrow text-accent">{t("profile.hubEyebrow")}</p>
          <h1 className="lab-heading mt-0.5 truncate text-3xl">
            {user?.fullName || t("profile.hubTitle")}
          </h1>
          {user?.email && (
            <p className="truncate font-mono text-xs text-ink-muted">
              {user.email}
            </p>
          )}
        </div>
      </header>

      {/* 1º — Evolução */}
      <ProfileProgressSection />

      {/* 2º — Configurações de Perfil e Ficha Técnica */}
      <ProfileSettingsSection />

      {/* 3º — Informações e Rotinas Compartilhadas */}
      <ProfileInfoSection />
    </div>
  );
}
