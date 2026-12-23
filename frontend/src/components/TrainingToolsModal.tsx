"use client";

import React, { useEffect, useMemo, useRef, useState } from "react";
import { Calculator, Dumbbell, Pause, Play, RotateCcw, Timer, X } from "lucide-react";
import { triggerHaptic, useAppearance } from "@/contexts/AppearanceContext";
import { useLanguage } from "@/contexts/LanguageContext";
import { useBodyScrollLock } from "@/hooks/useBodyScrollLock";
import { timerSoundEngine } from "@/lib/timer/soundEngine";
import { ModalPortal } from "./ModalPortal";

type ToolTab = "PLATES" | "ONE_RM" | "REST";

interface TrainingToolsModalProps {
  open: boolean;
  initialTab?: ToolTab;
  onClose: () => void;
}

const STANDARD_PLATES_KG = [25, 20, 15, 10, 5, 2.5, 1.25];
// Just above the all-time free-barbell world record (659 kg equipped bench / 594.7 kg squat / 510 kg deadlift)
const MAX_BARBELL_LOAD_KG = 700;
const MAX_PLATES_PER_SIDE = 20;
const MAX_RM_REPS = 30;
const PLATE_COLORS: Record<number, { bg: string; height: number }> = {
  25: { bg: "#DC2626", height: 76 },
  20: { bg: "#2563EB", height: 72 },
  15: { bg: "#EAB308", height: 64 },
  10: { bg: "#16A34A", height: 56 },
  5: { bg: "#E4E4E7", height: 46 },
  2.5: { bg: "#52525B", height: 38 },
  1.25: { bg: "#A1A1AA", height: 32 },
};

function computePlatesPerSide(totalKg: number, barKg: number) {
  const safeTotal = Math.min(totalKg, MAX_BARBELL_LOAD_KG);
  if (!Number.isFinite(safeTotal) || safeTotal <= barKg) {
    return { plates: [] as number[], remainder: 0 };
  }
  let side = (safeTotal - barKg) / 2;
  const plates: number[] = [];
  for (const p of STANDARD_PLATES_KG) {
    while (side + 0.001 >= p && plates.length < MAX_PLATES_PER_SIDE) {
      plates.push(p);
      side -= p;
    }
  }
  return {
    plates,
    remainder: Math.round(side * 2 * 100) / 100,
  };
}

export function TrainingToolsModal({
  open,
  initialTab = "PLATES",
  onClose,
}: TrainingToolsModalProps) {
  const { t } = useLanguage();
  const { trainingPrefs, updateTrainingPrefs, soundEnabled } = useAppearance();

  const [tab, setTab] = useState<ToolTab>(initialTab);

  // Plate calculator state
  const [targetLoad, setTargetLoad] = useState("80");
  const [plateLimitHit, setPlateLimitHit] = useState(false);
  const barWeight = trainingPrefs.barbellWeightKg;

  // 1RM calculator state
  const [rmWeight, setRmWeight] = useState("60");
  const [rmReps, setRmReps] = useState("8");

  const handleTargetLoadChange = (raw: string) => {
    if (raw === "") {
      setTargetLoad("");
      setPlateLimitHit(false);
      return;
    }
    const parsed = Number.parseFloat(raw.replace(",", "."));
    if (!Number.isFinite(parsed)) {
      return;
    }
    if (parsed < 0) {
      setTargetLoad("0");
      setPlateLimitHit(false);
      return;
    }
    if (parsed > MAX_BARBELL_LOAD_KG) {
      setTargetLoad(String(MAX_BARBELL_LOAD_KG));
      setPlateLimitHit(true);
      return;
    }
    setTargetLoad(raw);
    setPlateLimitHit(false);
  };

  const handleRmWeightChange = (raw: string) => {
    if (raw === "") {
      setRmWeight("");
      return;
    }
    const parsed = Number.parseFloat(raw.replace(",", "."));
    if (!Number.isFinite(parsed)) return;
    if (parsed > MAX_BARBELL_LOAD_KG) {
      setRmWeight(String(MAX_BARBELL_LOAD_KG));
      return;
    }
    if (parsed < 0) {
      setRmWeight("0");
      return;
    }
    setRmWeight(raw);
  };

  const handleRmRepsChange = (raw: string) => {
    if (raw === "") {
      setRmReps("");
      return;
    }
    const parsed = Number.parseInt(raw, 10);
    if (!Number.isFinite(parsed)) return;
    if (parsed > MAX_RM_REPS) {
      setRmReps(String(MAX_RM_REPS));
      return;
    }
    if (parsed < 1) {
      setRmReps("1");
      return;
    }
    setRmReps(String(parsed));
  };

  // Quick Rest Timer state
  const [restPreset, setRestPreset] = useState<number>(
    trainingPrefs.defaultRestSeconds
  );
  const [remainingSec, setRemainingSec] = useState<number>(
    trainingPrefs.defaultRestSeconds
  );
  const [running, setRunning] = useState(false);
  const endTimeRef = useRef<number | null>(null);
  const lastCueSecRef = useRef<number | null>(null);

  useBodyScrollLock(open);

  useEffect(() => {
    if (open) {
      setTab(initialTab);
    }
  }, [open, initialTab]);

  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [open, onClose]);

  useEffect(() => {
    if (!running || endTimeRef.current == null) return;
    const id = window.setInterval(() => {
      const leftMs = (endTimeRef.current ?? Date.now()) - Date.now();
      const leftSec = Math.max(0, Math.ceil(leftMs / 1000));
      setRemainingSec(leftSec);

      if (leftSec <= 3 && leftSec >= 1 && lastCueSecRef.current !== leftSec) {
        lastCueSecRef.current = leftSec;
        if (soundEnabled) timerSoundEngine.playCountdown(leftSec as 3 | 2 | 1);
        if (trainingPrefs.hapticsEnabled) triggerHaptic(20);
      }

      if (leftSec <= 0) {
        setRunning(false);
        endTimeRef.current = null;
        lastCueSecRef.current = null;
        if (soundEnabled) timerSoundEngine.playRestEnd();
        if (trainingPrefs.hapticsEnabled) triggerHaptic([50, 40, 80]);
      }
    }, 150);
    return () => window.clearInterval(id);
  }, [running, soundEnabled, trainingPrefs.hapticsEnabled]);

  const plateResult = useMemo(() => {
    const num = Number.parseFloat(targetLoad.replace(",", "."));
    if (!Number.isFinite(num) || num <= 0) {
      return { plates: [] as number[], remainder: 0 };
    }
    return computePlatesPerSide(num, barWeight);
  }, [targetLoad, barWeight]);

  const oneRm = useMemo(() => {
    const w = Math.min(
      MAX_BARBELL_LOAD_KG,
      Number.parseFloat(rmWeight.replace(",", "."))
    );
    const r = Math.min(MAX_RM_REPS, Number.parseInt(rmReps, 10));
    if (!Number.isFinite(w) || w <= 0 || !Number.isFinite(r) || r < 1) {
      return 0;
    }
    if (r === 1) return w;
    return w * (1 + r / 30);
  }, [rmWeight, rmReps]);

  const zones = useMemo(() => {
    if (oneRm <= 0) return [];
    const specs = [
      { pct: 95, reps: "2" },
      { pct: 90, reps: "4" },
      { pct: 85, reps: "6" },
      { pct: 80, reps: "8" },
      { pct: 75, reps: "10" },
      { pct: 70, reps: "12" },
      { pct: 65, reps: "15" },
    ];
    return specs.map((s) => ({
      ...s,
      load: Math.round(((oneRm * s.pct) / 100) * 2) / 2,
    }));
  }, [oneRm]);

  if (!open) return null;

  const startQuickRest = (sec?: number) => {
    const target = sec ?? (remainingSec > 0 ? remainingSec : restPreset);
    timerSoundEngine.unlock();
    setRemainingSec(target);
    endTimeRef.current = Date.now() + target * 1000;
    lastCueSecRef.current = null;
    setRunning(true);
  };

  const pauseQuickRest = () => {
    setRunning(false);
    endTimeRef.current = null;
  };

  const resetQuickRest = (sec = restPreset) => {
    setRunning(false);
    endTimeRef.current = null;
    lastCueSecRef.current = null;
    setRestPreset(sec);
    setRemainingSec(sec);
  };

  const add15Seconds = () => {
    if (running && endTimeRef.current != null) {
      endTimeRef.current += 15000;
    }
    setRemainingSec((s) => s + 15);
  };

  const mm = String(Math.floor(remainingSec / 60)).padStart(2, "0");
  const ss = String(remainingSec % 60).padStart(2, "0");

  return (
    <ModalPortal>
      <div
        className="fixed inset-0 z-50 flex items-end justify-center bg-black/75 backdrop-blur-sm sm:items-center sm:p-4"
        role="dialog"
        aria-modal="true"
        aria-label={t("tools.title")}
        onClick={onClose}
      >
      <div
        className="animate-sheet-up sm:animate-modal-in flex max-h-[90dvh] w-full max-w-md flex-col overflow-hidden rounded-t-[28px] border border-hairline-strong bg-surface shadow-2xl sm:rounded-3xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex justify-center pt-2.5 pb-1 sm:hidden">
          <div className="h-1 w-10 rounded-full bg-hairline-strong" />
        </div>
        <header className="flex items-center justify-between border-b border-hairline px-4 py-3.5">
          <div>
            <p className="lab-eyebrow text-accent">Utilitários</p>
            <h2 className="lab-heading mt-0.5 text-lg">{t("tools.title")}</h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label={t("common.close")}
            className="flex h-9 w-9 items-center justify-center rounded-xl border border-hairline text-ink-muted hover:bg-elevated hover:text-ink"
          >
            <X className="h-4 w-4" />
          </button>
        </header>

        {/* Tabs */}
        <div className="grid grid-cols-3 border-b border-hairline bg-canvas p-1.5 gap-1">
          {(
            [
              { id: "PLATES" as ToolTab, label: t("tools.tabPlates"), icon: Dumbbell },
              { id: "ONE_RM" as ToolTab, label: t("tools.tab1rm"), icon: Calculator },
              { id: "REST" as ToolTab, label: t("tools.tabRest"), icon: Timer },
            ] as const
          ).map(({ id, label, icon: Icon }) => (
            <button
              key={id}
              type="button"
              onClick={() => setTab(id)}
              className={`flex min-h-[38px] items-center justify-center gap-1.5 rounded-xl text-xs font-bold transition-colors ${
                tab === id
                  ? "bg-accent text-accent-fg"
                  : "text-ink-secondary hover:bg-elevated hover:text-ink"
              }`}
            >
              <Icon className="h-3.5 w-3.5" />
              <span>{label}</span>
            </button>
          ))}
        </div>

        {/* Body */}
        <div className="flex-1 space-y-4 overflow-y-auto p-4">
          {tab === "PLATES" && (
            <div className="space-y-4">
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1 block lab-eyebrow text-ink-secondary">
                    {t("tools.targetWeight")} (kg)
                  </label>
                  <input
                    type="number"
                    min={0}
                    max={MAX_BARBELL_LOAD_KG}
                    step="2.5"
                    value={targetLoad}
                    onChange={(e) => handleTargetLoadChange(e.target.value)}
                    className="editorial-input font-mono text-base font-bold tabular-nums"
                  />
                  <p className="mt-1 text-[10px] text-ink-muted">
                    {plateLimitHit
                      ? `Máx. ${MAX_BARBELL_LOAD_KG} kg (acima do recorde mundial de 659 kg)`
                      : `Máx. ${MAX_BARBELL_LOAD_KG} kg`}
                  </p>
                </div>
                <div>
                  <span className="mb-1 block lab-eyebrow text-ink-secondary">
                    {t("tools.barWeight")}
                  </span>
                  <div className="grid grid-cols-3 gap-1">
                    {([10, 15, 20] as const).map((bw) => (
                      <button
                        key={bw}
                        type="button"
                        onClick={() =>
                          updateTrainingPrefs({ barbellWeightKg: bw })
                        }
                        className={`min-h-[40px] rounded-xl border font-mono text-xs font-bold ${
                          barWeight === bw
                            ? "border-accent bg-accent text-accent-fg"
                            : "border-hairline-strong bg-elevated text-ink-secondary"
                        }`}
                      >
                        {bw}
                      </button>
                    ))}
                  </div>
                </div>
              </div>

              {/* Visual Barbell Preview */}
              <div className="rounded-xl border border-hairline bg-canvas p-4">
                <p className="mb-3 lab-eyebrow text-center text-ink-muted">
                  {t("tools.perSide")}
                </p>

                {plateResult.plates.length === 0 ? (
                  <p className="py-6 text-center text-xs text-ink-muted">
                    {t("tools.barOnly")}
                  </p>
                ) : (
                  <div className="space-y-3">
                    <div className="no-scrollbar flex min-h-[84px] items-center justify-center overflow-x-auto py-1">
                      <div className="flex items-center gap-1 px-2">
                        <div className="h-3 w-10 shrink-0 rounded-l-[2px] bg-ink-muted/60" />
                        <div className="h-6 w-2 shrink-0 rounded-[1px] bg-ink-secondary" />
                        {plateResult.plates.map((p, idx) => {
                          const style = PLATE_COLORS[p] ?? {
                            bg: "#71717A",
                            height: 44,
                          };
                          return (
                            <div
                              key={`${p}-${idx}`}
                              title={`${p} kg`}
                              className={`flex shrink-0 items-center justify-center rounded-xl border border-black/30 font-mono text-[10px] font-extrabold shadow-sm ${
                                plateResult.plates.length > 8 ? "w-5" : "w-7"
                              }`}
                              style={{
                                backgroundColor: style.bg,
                                height: `${style.height}px`,
                                color: p === 5 || p === 15 ? "#09090B" : "#FFFFFF",
                              }}
                            >
                              {p}
                            </div>
                          );
                        })}
                        <div className="h-3 w-6 shrink-0 rounded-r-[2px] bg-ink-muted/60" />
                      </div>
                    </div>

                    <div className="flex flex-wrap justify-center gap-1.5 font-mono text-xs tabular-nums">
                      {Object.entries(
                        plateResult.plates.reduce<Record<string, number>>((acc, p) => {
                          const k = String(p);
                          acc[k] = (acc[k] ?? 0) + 1;
                          return acc;
                        }, {})
                      ).map(([plate, count]) => (
                        <span
                          key={plate}
                          className="rounded-xl border border-accent-border bg-accent-soft px-2.5 py-0.5 font-bold text-accent"
                        >
                          {count > 1 ? `${count}× ` : ""}
                          {plate} kg
                        </span>
                      ))}
                    </div>
                  </div>
                )}

                {plateResult.remainder > 0 && (
                  <p className="mt-2 text-center font-mono text-[11px] text-ink-muted">
                    {t("tools.remainder", { rem: plateResult.remainder })}
                  </p>
                )}
              </div>
            </div>
          )}

          {tab === "ONE_RM" && (
            <div className="space-y-4">
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1 block lab-eyebrow text-ink-secondary">
                    {t("tools.weightLifted")} (kg)
                  </label>
                  <input
                    type="number"
                    min={1}
                    max={MAX_BARBELL_LOAD_KG}
                    step="0.5"
                    value={rmWeight}
                    onChange={(e) => handleRmWeightChange(e.target.value)}
                    className="editorial-input font-mono text-base font-bold tabular-nums"
                  />
                </div>
                <div>
                  <label className="mb-1 block lab-eyebrow text-ink-secondary">
                    {t("tools.repsPerformed")}
                  </label>
                  <input
                    type="number"
                    min={1}
                    max={MAX_RM_REPS}
                    value={rmReps}
                    onChange={(e) => handleRmRepsChange(e.target.value)}
                    className="editorial-input font-mono text-base font-bold tabular-nums"
                  />
                </div>
              </div>

              <div className="lab-card-accent p-4 text-center">
                <p className="lab-eyebrow text-accent">
                  {t("tools.estimated1rm")}
                </p>
                <p className="mt-1 font-mono text-3xl font-extrabold text-ink tabular-nums">
                  {oneRm > 0 ? `${oneRm.toFixed(1)} kg` : "—"}
                </p>
              </div>

              {zones.length > 0 && (
                <div className="space-y-1.5">
                  <p className="lab-eyebrow text-ink-secondary">
                    {t("tools.zonesTitle")}
                  </p>
                  <div className="divide-y divide-hairline rounded-xl border border-hairline bg-canvas font-mono text-xs tabular-nums">
                    {zones.map((z) => (
                      <div
                        key={z.pct}
                        className="flex items-center justify-between px-3 py-2"
                      >
                        <span className="font-bold text-accent">{z.pct}%</span>
                        <span className="text-ink-muted">
                          ~{z.reps} {t("common.reps").toLowerCase()}
                        </span>
                        <span className="font-bold text-ink">
                          {z.load.toFixed(1)} kg
                        </span>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </div>
          )}

          {tab === "REST" && (
            <div className="space-y-4 text-center">
              <div className="rounded-xl border border-hairline bg-canvas py-6">
                <p className="font-mono text-5xl font-extrabold tracking-tight text-ink tabular-nums">
                  {mm}:{ss}
                </p>
              </div>

              <div className="grid grid-cols-5 gap-1.5">
                {[45, 60, 90, 120, 180].map((sec) => (
                  <button
                    key={sec}
                    type="button"
                    onClick={() => resetQuickRest(sec)}
                    className={`min-h-[38px] rounded-xl border font-mono text-xs font-bold tabular-nums ${
                      restPreset === sec
                        ? "border-accent bg-accent-soft text-accent"
                        : "border-hairline-strong bg-elevated text-ink-secondary"
                    }`}
                  >
                    {sec}s
                  </button>
                ))}
              </div>

              <div className="grid grid-cols-3 gap-2">
                {running ? (
                  <button
                    type="button"
                    onClick={pauseQuickRest}
                    className="btn-primary min-h-[44px] text-xs"
                  >
                    <Pause className="h-4 w-4" />
                    <span>{t("tools.pauseRest")}</span>
                  </button>
                ) : (
                  <button
                    type="button"
                    onClick={() => startQuickRest()}
                    className="btn-primary min-h-[44px] text-xs"
                  >
                    <Play className="h-4 w-4" />
                    <span>{t("tools.startRest")}</span>
                  </button>
                )}
                <button
                  type="button"
                  onClick={add15Seconds}
                  className="btn-secondary min-h-[44px] font-mono text-xs font-bold"
                >
                  +15s
                </button>
                <button
                  type="button"
                  onClick={() => resetQuickRest(restPreset)}
                  className="btn-secondary min-h-[44px] text-xs"
                >
                  <RotateCcw className="h-4 w-4" />
                  <span>{t("tools.resetRest")}</span>
                </button>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
    </ModalPortal>
  );
}
