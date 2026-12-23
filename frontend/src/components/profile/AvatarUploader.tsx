"use client";

import React, { useRef, useState } from "react";
import dynamic from "next/dynamic";
import { Camera, Loader2, Trash2 } from "lucide-react";
import { normalizeMediaUrl } from "@/components/ExerciseMedia";
import { useAuth } from "@/contexts/AuthContext";
import { useLanguage } from "@/contexts/LanguageContext";
import { profileApi } from "@/lib/api/endpoints";

const AvatarCropModal = dynamic(
  () =>
    import("@/components/profile/AvatarCropModal").then(
      (m) => m.AvatarCropModal
    ),
  { ssr: false }
);

interface AvatarUploaderProps {
  size?: "sm" | "md" | "lg";
  showControls?: boolean;
}

const ALLOWED_TYPES = new Set(["image/jpeg", "image/png", "image/webp"]);
const MAX_BYTES = 5 * 1024 * 1024;

function getInitials(name: string | null | undefined): string {
  if (!name) return "FT";
  const parts = name.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return "FT";
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return `${parts[0][0]}${parts[parts.length - 1][0]}`.toUpperCase();
}

export function AvatarUploader({
  size = "md",
  showControls = true,
}: AvatarUploaderProps) {
  const { user, setUser } = useAuth();
  const { t } = useLanguage();
  const inputRef = useRef<HTMLInputElement | null>(null);

  const [uploading, setUploading] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [imgFailed, setImgFailed] = useState(false);
  const [pendingCropFile, setPendingCropFile] = useState<File | null>(null);

  const avatarSrc = normalizeMediaUrl(user?.avatarUrl);

  const dimClass =
    size === "lg"
      ? "h-20 w-20 text-xl"
      : size === "sm"
        ? "h-11 w-11 text-xs"
        : "h-14 w-14 text-base";

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (!file) return;

    setErrorMsg(null);
    if (!ALLOWED_TYPES.has(file.type)) {
      setErrorMsg(t("sys.avatarHint"));
      return;
    }
    if (file.size > MAX_BYTES) {
      setErrorMsg(t("sys.avatarHint"));
      return;
    }

    setPendingCropFile(file);
  };

  const handleConfirmCroppedFile = async (croppedFile: File) => {
    setPendingCropFile(null);
    setUploading(true);
    setErrorMsg(null);
    try {
      const updated = await profileApi.uploadAvatar(croppedFile);
      setImgFailed(false);
      setUser(updated);
    } catch (err) {
      setErrorMsg(
        err instanceof Error ? err.message : t("common.errorUnexpected")
      );
    } finally {
      setUploading(false);
    }
  };

  const handleRemove = async () => {
    setErrorMsg(null);
    setUploading(true);
    try {
      const updated = await profileApi.deleteAvatar();
      setUser(updated);
    } catch (err) {
      setErrorMsg(
        err instanceof Error ? err.message : t("common.errorUnexpected")
      );
    } finally {
      setUploading(false);
    }
  };

  return (
    <div className="space-y-1.5">
      <div className="flex items-center gap-3">
        <div className="relative shrink-0">
          <button
            type="button"
            disabled={uploading}
            onClick={() => inputRef.current?.click()}
            aria-label={t("sys.avatarChange")}
            className={`group relative flex items-center justify-center overflow-hidden rounded-full border-2 border-accent-border bg-accent-soft font-mono font-extrabold text-accent transition-opacity ${dimClass}`}
          >
            {avatarSrc && !imgFailed ? (
              <img
                src={avatarSrc}
                alt={user?.fullName ?? "Avatar"}
                onError={() => setImgFailed(true)}
                className="h-full w-full object-cover"
              />
            ) : (
              <span>{getInitials(user?.fullName)}</span>
            )}
            <span className="absolute inset-0 flex items-center justify-center bg-black/50 opacity-0 transition-opacity group-hover:opacity-100">
              {uploading ? (
                <Loader2 className="h-4 w-4 animate-spin text-white" />
              ) : (
                <Camera className="h-4 w-4 text-white" strokeWidth={2} />
              )}
            </span>
          </button>

          <input
            ref={inputRef}
            type="file"
            accept="image/jpeg,image/png,image/webp"
            onChange={handleFileChange}
            className="hidden"
          />
        </div>

        {showControls && (
          <div className="min-w-0 flex-1 space-y-1">
            <div className="flex flex-wrap items-center gap-1.5">
              <button
                type="button"
                disabled={uploading}
                onClick={() => inputRef.current?.click()}
                className="btn-secondary min-h-[34px] px-2.5 py-1 text-[11px]"
              >
                <Camera className="h-3.5 w-3.5 text-accent" strokeWidth={2} />
                <span>
                  {uploading ? t("sys.avatarUploading") : t("sys.avatarChange")}
                </span>
              </button>
              {avatarSrc && (
                <button
                  type="button"
                  disabled={uploading}
                  onClick={() => void handleRemove()}
                  className="btn-ghost min-h-[34px] px-2 py-1 text-[11px] text-ink-muted hover:text-accent"
                  aria-label={t("sys.avatarRemove")}
                >
                  <Trash2 className="h-3.5 w-3.5" strokeWidth={2} />
                  <span>{t("sys.avatarRemove")}</span>
                </button>
              )}
            </div>
            <p className="text-[11px] text-ink-muted">{t("sys.avatarHint")}</p>
          </div>
        )}
      </div>

      {errorMsg && (
        <p className="text-xs font-semibold text-accent" role="alert">
          {errorMsg}
        </p>
      )}

      <AvatarCropModal
        open={Boolean(pendingCropFile)}
        file={pendingCropFile}
        onCancel={() => setPendingCropFile(null)}
        onConfirm={(cropped) => void handleConfirmCroppedFile(cropped)}
      />
    </div>
  );
}
