"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import { Check, Crop, RotateCw, RotateCcw, X, ZoomIn, ZoomOut } from "lucide-react";
import { useLanguage } from "@/contexts/LanguageContext";
import { useBodyScrollLock } from "@/hooks/useBodyScrollLock";
import { ModalPortal } from "@/components/ModalPortal";

interface AvatarCropModalProps {
  open: boolean;
  file: File | null;
  onCancel: () => void;
  onConfirm: (croppedFile: File) => void;
}

const VIEWPORT_SIZE = 280;
const OUTPUT_SIZE = 512;

export function AvatarCropModal({
  open,
  file,
  onCancel,
  onConfirm,
}: AvatarCropModalProps) {
  const { language } = useLanguage();
  useBodyScrollLock(open);

  const [imageUrl, setImageUrl] = useState<string | null>(null);
  const [imgSize, setImgSize] = useState<{ w: number; h: number } | null>(null);
  const [zoom, setZoom] = useState(1);
  const [rotation, setRotation] = useState(0); // 0, 90, 180, 270
  const [offset, setOffset] = useState({ x: 0, y: 0 });
  const [processing, setProcessing] = useState(false);

  const imgRef = useRef<HTMLImageElement | null>(null);
  const dragRef = useRef<{
    active: boolean;
    startX: number;
    startY: number;
    origX: number;
    origY: number;
  }>({ active: false, startX: 0, startY: 0, origX: 0, origY: 0 });

  useEffect(() => {
    if (!open || !file) {
      setImageUrl(null);
      setImgSize(null);
      return;
    }
    const url = URL.createObjectURL(file);
    setImageUrl(url);
    setZoom(1);
    setRotation(0);
    setOffset({ x: 0, y: 0 });
    return () => {
      URL.revokeObjectURL(url);
    };
  }, [open, file]);

  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") onCancel();
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [open, onCancel]);

  const computeBaseScale = useCallback(
    (w: number, h: number, rot: number) => {
      const effectiveW = rot % 180 === 0 ? w : h;
      const effectiveH = rot % 180 === 0 ? h : w;
      return Math.max(VIEWPORT_SIZE / effectiveW, VIEWPORT_SIZE / effectiveH);
    },
    []
  );

  const clampOffset = useCallback(
    (nextX: number, nextY: number, currentZoom: number, currentRot: number) => {
      if (!imgSize) return { x: nextX, y: nextY };
      const baseScale = computeBaseScale(imgSize.w, imgSize.h, currentRot);
      const scale = baseScale * currentZoom;
      const effectiveW = (currentRot % 180 === 0 ? imgSize.w : imgSize.h) * scale;
      const effectiveH = (currentRot % 180 === 0 ? imgSize.h : imgSize.w) * scale;
      const maxX = Math.max(0, (effectiveW - VIEWPORT_SIZE) / 2);
      const maxY = Math.max(0, (effectiveH - VIEWPORT_SIZE) / 2);
      return {
        x: Math.max(-maxX, Math.min(maxX, nextX)),
        y: Math.max(-maxY, Math.min(maxY, nextY)),
      };
    },
    [imgSize, computeBaseScale]
  );

  const handleZoomChange = (nextZoom: number) => {
    const clamped = Math.max(1, Math.min(3, nextZoom));
    setZoom(clamped);
    setOffset((prev) => clampOffset(prev.x, prev.y, clamped, rotation));
  };

  const handleRotate = () => {
    const nextRot = (rotation + 90) % 360;
    setRotation(nextRot);
    setOffset((prev) => clampOffset(prev.x, prev.y, zoom, nextRot));
  };

  const handleReset = () => {
    setZoom(1);
    setRotation(0);
    setOffset({ x: 0, y: 0 });
  };

  const handlePointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    e.currentTarget.setPointerCapture(e.pointerId);
    dragRef.current = {
      active: true,
      startX: e.clientX,
      startY: e.clientY,
      origX: offset.x,
      origY: offset.y,
    };
  };

  const handlePointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    if (!dragRef.current.active) return;
    const dx = e.clientX - dragRef.current.startX;
    const dy = e.clientY - dragRef.current.startY;
    setOffset(
      clampOffset(dragRef.current.origX + dx, dragRef.current.origY + dy, zoom, rotation)
    );
  };

  const handlePointerUp = () => {
    dragRef.current.active = false;
  };

  const handleConfirmCrop = async () => {
    const img = imgRef.current;
    if (!img || !imgSize || !file) return;
    setProcessing(true);
    try {
      const canvas = document.createElement("canvas");
      canvas.width = OUTPUT_SIZE;
      canvas.height = OUTPUT_SIZE;
      const ctx = canvas.getContext("2d");
      if (!ctx) return;

      const baseScale = computeBaseScale(imgSize.w, imgSize.h, rotation);
      const scale = baseScale * zoom;
      const outputRatio = OUTPUT_SIZE / VIEWPORT_SIZE;

      ctx.clearRect(0, 0, OUTPUT_SIZE, OUTPUT_SIZE);
      ctx.save();
      ctx.translate(
        OUTPUT_SIZE / 2 + offset.x * outputRatio,
        OUTPUT_SIZE / 2 + offset.y * outputRatio
      );
      ctx.rotate((rotation * Math.PI) / 180);
      ctx.scale(scale * outputRatio, scale * outputRatio);
      ctx.drawImage(img, -imgSize.w / 2, -imgSize.h / 2, imgSize.w, imgSize.h);
      ctx.restore();

      const outType = file.type === "image/png" ? "image/png" : "image/jpeg";
      const outExt = outType === "image/png" ? "png" : "jpg";
      const blob = await new Promise<Blob | null>((resolve) =>
        canvas.toBlob(resolve, outType, 0.92)
      );
      if (!blob) return;
      const croppedFile = new File([blob], `avatar-cropped.${outExt}`, {
        type: outType,
      });
      onConfirm(croppedFile);
    } finally {
      setProcessing(false);
    }
  };

  if (!open || !file || !imageUrl) return null;

  const baseScale = imgSize ? computeBaseScale(imgSize.w, imgSize.h, rotation) : 1;
  const displayScale = baseScale * zoom;

  const title =
    language === "en"
      ? "Crop Profile Photo"
      : language === "es"
        ? "Recortar Foto de Perfil"
        : "Recortar Foto de Perfil";
  const hint =
    language === "en"
      ? "Drag to reposition and zoom to frame your photo"
      : language === "es"
        ? "Arrastra para mover y ajusta el zoom para encuadrar"
        : "Arraste para posicionar e ajuste o zoom para enquadrar";
  const saveLabel =
    language === "en"
      ? "Apply Crop"
      : language === "es"
        ? "Aplicar Recorte"
        : "Salvar Foto Cortada";
  const cancelLabel =
    language === "en" ? "Cancel" : language === "es" ? "Cancelar" : "Cancelar";

  return (
    <ModalPortal>
      <div
        className="fixed inset-0 z-[70] flex items-end justify-center bg-black/80 backdrop-blur-sm sm:items-center sm:p-4"
        role="dialog"
        aria-modal="true"
        aria-label={title}
        onClick={onCancel}
      >
        <div
          className="animate-sheet-up sm:animate-modal-in flex w-full max-w-sm flex-col overflow-hidden rounded-t-[28px] border border-hairline-strong bg-surface shadow-2xl sm:rounded-3xl"
          onClick={(e) => e.stopPropagation()}
        >
          <div className="flex justify-center pt-2.5 pb-1 sm:hidden">
            <div className="h-1 w-10 rounded-full bg-hairline-strong" />
          </div>
          <header className="flex items-center justify-between border-b border-hairline px-4 py-3.5">
            <div className="flex items-center gap-2">
              <Crop className="h-4 w-4 text-accent" />
              <h2 className="lab-heading text-base">{title}</h2>
            </div>
            <button
              type="button"
              onClick={onCancel}
              aria-label={cancelLabel}
              className="rounded-xl p-1.5 text-ink-muted hover:bg-elevated hover:text-ink"
            >
              <X className="h-4 w-4" />
            </button>
          </header>

          <div className="space-y-4 p-4">
            <p className="text-center text-xs text-ink-secondary">{hint}</p>

            {/* Interactive Circular Crop Viewport */}
            <div className="flex justify-center">
              <div
                onPointerDown={handlePointerDown}
                onPointerMove={handlePointerMove}
                onPointerUp={handlePointerUp}
                onPointerCancel={handlePointerUp}
                style={{ width: VIEWPORT_SIZE, height: VIEWPORT_SIZE }}
                className="relative cursor-grab select-none overflow-hidden rounded-2xl border border-hairline-strong bg-black active:cursor-grabbing touch-none"
              >
                <img
                  ref={imgRef}
                  src={imageUrl}
                  alt="Preview"
                  draggable={false}
                  onLoad={(e) => {
                    const el = e.currentTarget;
                    setImgSize({ w: el.naturalWidth, h: el.naturalHeight });
                  }}
                  style={{
                    position: "absolute",
                    left: "50%",
                    top: "50%",
                    maxWidth: "none",
                    transform: `translate(-50%, -50%) translate(${offset.x}px, ${offset.y}px) rotate(${rotation}deg) scale(${displayScale})`,
                    transformOrigin: "center center",
                  }}
                />

                {/* Circular Mask Overlay */}
                <div
                  className="pointer-events-none absolute inset-0 rounded-full border-2 border-white/90"
                  style={{
                    boxShadow: "0 0 0 9999px rgba(0, 0, 0, 0.58)",
                  }}
                />
              </div>
            </div>

            {/* Zoom & Rotate Controls */}
            <div className="space-y-2.5">
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => handleZoomChange(zoom - 0.15)}
                  className="btn-secondary h-8 w-8 p-0"
                  aria-label="Zoom out"
                >
                  <ZoomOut className="h-3.5 w-3.5" />
                </button>
                <input
                  type="range"
                  min={1}
                  max={3}
                  step={0.02}
                  value={zoom}
                  onChange={(e) => handleZoomChange(Number(e.target.value))}
                  aria-label="Zoom"
                  className="h-1.5 flex-1 cursor-pointer accent-[var(--accent)]"
                />
                <button
                  type="button"
                  onClick={() => handleZoomChange(zoom + 0.15)}
                  className="btn-secondary h-8 w-8 p-0"
                  aria-label="Zoom in"
                >
                  <ZoomIn className="h-3.5 w-3.5" />
                </button>
              </div>

              <div className="flex items-center justify-center gap-2">
                <button
                  type="button"
                  onClick={handleRotate}
                  className="btn-secondary min-h-[34px] px-3 py-1 text-[11px]"
                >
                  <RotateCw className="h-3.5 w-3.5 text-accent" />
                  <span>90°</span>
                </button>
                <button
                  type="button"
                  onClick={handleReset}
                  className="btn-secondary min-h-[34px] px-3 py-1 text-[11px]"
                >
                  <RotateCcw className="h-3.5 w-3.5" />
                  <span>
                    {language === "en" ? "Reset" : language === "es" ? "Reiniciar" : "Resetar"}
                  </span>
                </button>
              </div>
            </div>
          </div>

          <footer className="grid grid-cols-2 gap-2 border-t border-hairline bg-canvas p-3.5">
            <button
              type="button"
              onClick={onCancel}
              disabled={processing}
              className="btn-secondary min-h-[42px] text-xs"
            >
              {cancelLabel}
            </button>
            <button
              type="button"
              onClick={() => void handleConfirmCrop()}
              disabled={processing || !imgSize}
              className="btn-primary min-h-[42px] text-xs"
            >
              <Check className="h-4 w-4" />
              <span>{saveLabel}</span>
            </button>
          </footer>
        </div>
      </div>
    </ModalPortal>
  );
}
