"use client";

import React, { useCallback, useEffect, useMemo, useRef, useState } from "react";
import dynamic from "next/dynamic";
import {
  ArrowDown,
  ArrowUp,
  CalendarDays,
  Check,
  Copy,
  Download,
  Edit3,
  Plus,
  Save,
  Share2,
  Trash2,
  X,
} from "lucide-react";
import { AppSelect } from "@/components/AppSelect";
import { ConfirmModal } from "@/components/ConfirmModal";
import { ErrorBanner } from "@/components/ErrorBanner";
import { ExerciseMedia } from "@/components/ExerciseMedia";
import { ModalPortal } from "@/components/ModalPortal";
import { TechniqueBadge } from "@/components/StatusBadge";

const ExercisePickerModal = dynamic(
  () =>
    import("@/components/ExercisePickerModal").then(
      (m) => m.ExercisePickerModal
    ),
  { ssr: false }
);
const ImportRoutineModal = dynamic(
  () =>
    import("@/components/ImportRoutineModal").then((m) => m.ImportRoutineModal),
  { ssr: false }
);
const ShareRoutineModal = dynamic(
  () =>
    import("@/components/ShareRoutineModal").then((m) => m.ShareRoutineModal),
  { ssr: false }
);
const WorkoutItemFormModal = dynamic(
  () =>
    import("@/components/WorkoutItemFormModal").then(
      (m) => m.WorkoutItemFormModal
    ),
  { ssr: false }
);
import { useAuth } from "@/contexts/AuthContext";
import { useLanguage } from "@/contexts/LanguageContext";
import { useBodyScrollLock } from "@/hooks/useBodyScrollLock";
import { catalogApi, splitsApi } from "@/lib/api/endpoints";
import type {
  ExerciseSummary,
  SplitDayView,
  SplitProfile,
  SplitType,
  WorkoutItemRequest,
  WorkoutItemView,
  WorkoutSplitDetailView,
  WorkoutSplitSummaryView,
} from "@/lib/api/types";
import {
  formatSeconds,
  formatSplitType,
  formatWeekdayLong,
  formatWeekdayShort,
  pickExerciseName,
  PRIMARY_SPLIT_TYPES,
  WEIGHT_UNIT_LABELS,
} from "@/lib/format";

const DAYS_OF_WEEK = [1, 2, 3, 4, 5, 6, 7];

interface RoutinesSectionProps {
  onSwitchToAgenda: () => void;
}

export function RoutinesSection({ onSwitchToAgenda }: RoutinesSectionProps) {
  const { user } = useAuth();
  const { language, t } = useLanguage();
  const weightUnit = user?.weightUnit ?? "KG";
  const unitLabel = WEIGHT_UNIT_LABELS[weightUnit];

  const [splitCatalog, setSplitCatalog] = useState<SplitProfile[]>([]);
  const [splits, setSplits] = useState<WorkoutSplitSummaryView[]>([]);
  const [selectedSplitId, setSelectedSplitId] = useState<string | null>(null);
  const [splitDetail, setSplitDetail] = useState<WorkoutSplitDetailView | null>(
    null
  );
  const [selectedDayOfWeek, setSelectedDayOfWeek] = useState<number>(1);

  const [loadingList, setLoadingList] = useState(true);
  const [loadingDetail, setLoadingDetail] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [notice, setNotice] = useState<{
    message: string;
    showAgendaCta?: boolean;
  } | null>(null);
  const noticeTimeoutRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const skipNextDetailFetchIdRef = useRef<string | null>(null);

  // Split metadata form
  const [editName, setEditName] = useState("");
  const [editDescription, setEditDescription] = useState("");
  const [editType, setEditType] = useState<SplitType>("CUSTOM");
  const [editDaysPerWeek, setEditDaysPerWeek] = useState("4");
  const [savingMeta, setSavingMeta] = useState(false);

  // Day form
  const [dayName, setDayName] = useState("");
  const [dayRest, setDayRest] = useState(false);
  const [dayNotes, setDayNotes] = useState("");
  const [savingDay, setSavingDay] = useState(false);

  // Create Split Modal
  const [createModalOpen, setCreateModalOpen] = useState(false);
  const [newName, setNewName] = useState("");
  const [newDescription, setNewDescription] = useState("");
  const [newType, setNewType] = useState<SplitType>("UPPER_LOWER");
  const [newDaysPerWeek, setNewDaysPerWeek] = useState("4");
  const [newActivate, setNewActivate] = useState(true);
  const [creatingSplit, setCreatingSplit] = useState(false);
  const [createError, setCreateError] = useState<unknown>(null);

  // Share & Import Modals
  const [shareSplit, setShareSplit] = useState<{
    id: string;
    name: string;
  } | null>(null);
  const [importOpen, setImportOpen] = useState(false);

  // Exercise Picker & Item Form Modal
  const [pickerOpen, setPickerOpen] = useState(false);
  const [itemModalOpen, setItemModalOpen] = useState(false);
  const [itemModalMode, setItemModalMode] = useState<"create" | "edit">(
    "create"
  );
  const [pickedExercise, setPickedExercise] = useState<
    ExerciseSummary | WorkoutItemView["exercise"] | null
  >(null);
  const [editingItem, setEditingItem] = useState<WorkoutItemView | null>(null);
  const [itemSubmitting, setItemSubmitting] = useState(false);
  const [itemError, setItemError] = useState<unknown>(null);

  // Busy actions
  const [busyAction, setBusyAction] = useState<string | null>(null);

  // In-app confirmation modal state
  const [confirmState, setConfirmState] = useState<{
    title: string;
    message: string;
    confirmLabel: string;
    variant: "danger" | "primary";
    onConfirm: () => Promise<void> | void;
  } | null>(null);
  const [confirmLoading, setConfirmLoading] = useState(false);

  useBodyScrollLock(createModalOpen);

  useEffect(() => {
    let active = true;
    catalogApi
      .getSplits(language)
      .then((list) => {
        if (active) setSplitCatalog(list);
      })
      .catch(() => {
        // Fallback to static split enum labels
      });
    return () => {
      active = false;
    };
  }, [language]);

  useEffect(() => {
    return () => {
      if (noticeTimeoutRef.current) {
        clearTimeout(noticeTimeoutRef.current);
      }
    };
  }, []);

  useEffect(() => {
    if (!createModalOpen) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") setCreateModalOpen(false);
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [createModalOpen]);

  const showNotice = useCallback(
    (message: string, showAgendaCta = false, durationMs = 4000) => {
      if (noticeTimeoutRef.current) {
        clearTimeout(noticeTimeoutRef.current);
      }
      setNotice({ message, showAgendaCta });
      noticeTimeoutRef.current = setTimeout(() => {
        setNotice(null);
        noticeTimeoutRef.current = null;
      }, durationMs);
    },
    []
  );

  const applySplitDetail = useCallback((detail: WorkoutSplitDetailView) => {
    setSplitDetail(detail);
    setEditName(detail.name);
    setEditDescription(detail.description ?? "");
    setEditType(detail.splitType);
    setEditDaysPerWeek(String(detail.daysPerWeek));
  }, []);

  const loadSplitsList = useCallback(async (preferredId?: string | null) => {
    setLoadingList(true);
    setError(null);
    try {
      const list = await splitsApi.list();
      setSplits(list);
      setSelectedSplitId((current) => {
        if (preferredId && list.some((s) => s.id === preferredId)) {
          return preferredId;
        }
        if (current && list.some((s) => s.id === current)) {
          return current;
        }
        const activeSplit = list.find((s) => s.active);
        return activeSplit?.id ?? list[0]?.id ?? null;
      });
    } catch (err) {
      setError(err);
    } finally {
      setLoadingList(false);
    }
  }, []);

  const loadSplitDetail = useCallback(
    async (splitId: string) => {
      setLoadingDetail(true);
      setError(null);
      try {
        const detail = await splitsApi.getById(splitId);
        applySplitDetail(detail);
      } catch (err) {
        setError(err);
      } finally {
        setLoadingDetail(false);
      }
    },
    [applySplitDetail]
  );

  useEffect(() => {
    void loadSplitsList();
  }, [loadSplitsList]);

  useEffect(() => {
    if (selectedSplitId) {
      if (skipNextDetailFetchIdRef.current === selectedSplitId) {
        skipNextDetailFetchIdRef.current = null;
        return;
      }
      void loadSplitDetail(selectedSplitId);
    } else {
      setSplitDetail(null);
    }
  }, [selectedSplitId, loadSplitDetail]);

  const currentDay: SplitDayView | null = useMemo(() => {
    if (!splitDetail) return null;
    return (
      splitDetail.days.find((d) => d.dayOfWeek === selectedDayOfWeek) ?? null
    );
  }, [splitDetail, selectedDayOfWeek]);

  useEffect(() => {
    if (currentDay) {
      setDayName(currentDay.name);
      setDayRest(currentDay.restDay);
      setDayNotes(currentDay.notes ?? "");
    } else {
      setDayName(formatWeekdayLong(selectedDayOfWeek, language));
      setDayRest(true);
      setDayNotes("");
    }
  }, [currentDay, selectedDayOfWeek, language]);

  const selectedCatalogProfile = useMemo(
    () => splitCatalog.find((s) => s.code === newType) ?? null,
    [splitCatalog, newType]
  );

  const handleSelectNewSplitType = (code: SplitType) => {
    setNewType(code);
    const prof = splitCatalog.find((s) => s.code === code);
    if (prof) {
      setNewDaysPerWeek(String(prof.maxDays));
      if (!newName.trim()) {
        setNewName(prof.namePt);
      }
    }
  };

  const handleCreateSplit = async (e: React.FormEvent) => {
    e.preventDefault();
    setCreateError(null);
    setCreatingSplit(true);
    try {
      const daysCount = Math.min(
        7,
        Math.max(1, Number.parseInt(newDaysPerWeek, 10) || 4)
      );
      const created = await splitsApi.create({
        name: newName.trim(),
        description: newDescription.trim() || null,
        splitType: newType,
        daysPerWeek: daysCount,
        activate: newActivate,
      });
      setCreateModalOpen(false);
      setNewName("");
      setNewDescription("");
      setNewType("UPPER_LOWER");
      setNewDaysPerWeek("4");
      setNewActivate(true);
      skipNextDetailFetchIdRef.current = created.id;
      applySplitDetail(created);
      await loadSplitsList(created.id);
      showNotice(
        created.active
          ? t("routines.noticeCreatedActive")
          : t("routines.noticeCreated"),
        created.active,
        created.active ? 6000 : 3500
      );
    } catch (err) {
      setCreateError(err);
    } finally {
      setCreatingSplit(false);
    }
  };

  const handleSaveSplitMeta = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!splitDetail) return;
    setSavingMeta(true);
    setError(null);
    try {
      const updated = await splitsApi.update(splitDetail.id, {
        name: editName.trim(),
        description: editDescription.trim() || null,
        splitType: editType,
        daysPerWeek: Math.min(
          7,
          Math.max(1, Number.parseInt(editDaysPerWeek, 10) || 1)
        ),
      });
      applySplitDetail(updated);
      await loadSplitsList(updated.id);
      showNotice(t("routines.noticeUpdated"));
    } catch (err) {
      setError(err);
    } finally {
      setSavingMeta(false);
    }
  };

  const handleActivateSplit = async (splitId: string) => {
    setBusyAction(`activate-${splitId}`);
    setError(null);
    try {
      const updated = await splitsApi.activate(splitId);
      if (selectedSplitId !== updated.id) {
        skipNextDetailFetchIdRef.current = updated.id;
      }
      applySplitDetail(updated);
      await loadSplitsList(updated.id);
      showNotice(t("routines.noticeActivated"), true, 6000);
    } catch (err) {
      setError(err);
    } finally {
      setBusyAction(null);
    }
  };

  const handleDuplicateSplit = async (split: WorkoutSplitSummaryView) => {
    setBusyAction(`duplicate-${split.id}`);
    setError(null);
    try {
      const copy = await splitsApi.duplicate(split.id, {});
      skipNextDetailFetchIdRef.current = copy.id;
      applySplitDetail(copy);
      await loadSplitsList(copy.id);
      showNotice(t("routines.noticeDuplicated"));
    } catch (err) {
      setError(err);
    } finally {
      setBusyAction(null);
    }
  };

  const executeDeleteSplit = async (split: WorkoutSplitSummaryView) => {
    setBusyAction(`delete-${split.id}`);
    setError(null);
    try {
      await splitsApi.delete(split.id);
      if (selectedSplitId === split.id) {
        setSelectedSplitId(null);
        setSplitDetail(null);
      }
      await loadSplitsList();
      showNotice(t("routines.noticeDeleted"));
    } catch (err) {
      setError(err);
    } finally {
      setBusyAction(null);
    }
  };

  const handleDeleteSplit = (split: WorkoutSplitSummaryView) => {
    setConfirmState({
      title: language === "en" ? "Delete routine" : "Excluir rotina",
      message: t("routines.confirmDelete", { name: split.name }),
      confirmLabel: t("common.delete"),
      variant: "danger",
      onConfirm: () => executeDeleteSplit(split),
    });
  };

  const handleSaveDay = async (
    e?: React.FormEvent,
    overrideRest?: boolean,
    previousRest?: boolean
  ) => {
    if (e) e.preventDefault();
    if (!splitDetail) return;

    const restValue = overrideRest !== undefined ? overrideRest : dayRest;
    const resolvedName =
      dayName.trim() ||
      (restValue
        ? t("common.rest")
        : formatWeekdayLong(selectedDayOfWeek, language));

    setSavingDay(true);
    setError(null);
    try {
      await splitsApi.upsertDay(splitDetail.id, selectedDayOfWeek, {
        name: resolvedName,
        restDay: restValue,
        notes: dayNotes.trim() || null,
      });
      await loadSplitDetail(splitDetail.id);
      await loadSplitsList(splitDetail.id);
      showNotice(t("routines.noticeDayUpdated"));
    } catch (err) {
      if (previousRest !== undefined) {
        setDayRest(previousRest);
      }
      setError(err);
    } finally {
      setSavingDay(false);
    }
  };

  const handleToggleRestDay = async () => {
    const nextRest = !dayRest;
    const prevRest = dayRest;
    if (nextRest && currentDay && currentDay.items.length > 0) {
      setConfirmState({
        title: language === "en" ? "Mark as rest day" : "Marcar como descanso",
        message: t("routines.restDayConfirm", { count: currentDay.items.length }),
        confirmLabel: language === "en" ? "Confirm" : "Confirmar",
        variant: "danger",
        onConfirm: async () => {
          setDayRest(true);
          await handleSaveDay(undefined, true, prevRest);
        },
      });
      return;
    }
    setDayRest(nextRest);
    await handleSaveDay(undefined, nextRest, prevRest);
  };

  const handleOpenAddExercise = () => {
    setItemModalMode("create");
    setEditingItem(null);
    setPickedExercise(null);
    setItemError(null);
    setPickerOpen(true);
  };

  const handleExercisePicked = (exercise: ExerciseSummary) => {
    setPickedExercise(exercise);
    setPickerOpen(false);
    setItemModalOpen(true);
  };

  const handleOpenEditItem = (item: WorkoutItemView) => {
    setItemModalMode("edit");
    setEditingItem(item);
    setPickedExercise(item.exercise);
    setItemError(null);
    setItemModalOpen(true);
  };

  const handleSubmitItem = async (payload: WorkoutItemRequest) => {
    if (!splitDetail) return;
    setItemSubmitting(true);
    setItemError(null);
    try {
      let targetDayId = currentDay?.id;
      if (!targetDayId) {
        const createdDay = await splitsApi.upsertDay(
          splitDetail.id,
          selectedDayOfWeek,
          {
            name: dayName.trim() || formatWeekdayLong(selectedDayOfWeek, language),
            restDay: false,
            notes: dayNotes.trim() || null,
          }
        );
        targetDayId = createdDay.id;
      }

      if (itemModalMode === "edit" && editingItem) {
        await splitsApi.updateItem(
          splitDetail.id,
          targetDayId,
          editingItem.id,
          payload
        );
        showNotice(t("routines.noticeItemUpdated"));
      } else {
        await splitsApi.addItem(splitDetail.id, targetDayId, payload);
        showNotice(t("routines.noticeItemAdded"));
      }

      setItemModalOpen(false);
      await loadSplitDetail(splitDetail.id);
    } catch (err) {
      setItemError(err);
    } finally {
      setItemSubmitting(false);
    }
  };

  const executeDeleteItem = async (item: WorkoutItemView) => {
    if (!splitDetail || !currentDay) return;
    setBusyAction(`del-item-${item.id}`);
    setError(null);
    try {
      await splitsApi.deleteItem(splitDetail.id, currentDay.id, item.id);
      await loadSplitDetail(splitDetail.id);
      showNotice(t("routines.noticeItemRemoved"));
    } catch (err) {
      setError(err);
    } finally {
      setBusyAction(null);
    }
  };

  const handleDeleteItem = (item: WorkoutItemView) => {
    const exName = pickExerciseName(item.exercise, language);
    setConfirmState({
      title: language === "en" ? "Remove exercise" : "Remover exercício",
      message:
        language === "en"
          ? `Remove "${exName}" from this training day?`
          : `Remover "${exName}" deste dia de treino?`,
      confirmLabel: t("common.delete"),
      variant: "danger",
      onConfirm: () => executeDeleteItem(item),
    });
  };

  const handleMoveItem = async (index: number, direction: -1 | 1) => {
    if (!splitDetail || !currentDay) return;
    const sorted = [...currentDay.items].sort(
      (a, b) => a.orderIndex - b.orderIndex
    );
    const targetIndex = index + direction;
    if (targetIndex < 0 || targetIndex >= sorted.length) return;

    const reordered = [...sorted];
    const [moved] = reordered.splice(index, 1);
    reordered.splice(targetIndex, 0, moved);

    setBusyAction(`reorder-${moved.id}`);
    setError(null);
    try {
      await splitsApi.reorderItems(splitDetail.id, currentDay.id, {
        itemIds: reordered.map((i) => i.id),
      });
      await loadSplitDetail(splitDetail.id);
    } catch (err) {
      setError(err);
    } finally {
      setBusyAction(null);
    }
  };

  const sortedItems = useMemo(() => {
    if (!currentDay) return [];
    return [...currentDay.items].sort((a, b) => a.orderIndex - b.orderIndex);
  }, [currentDay]);

  const splitSelectTypes = useMemo(() => {
    const base = new Set<SplitType>(PRIMARY_SPLIT_TYPES);
    if (editType) base.add(editType);
    return Array.from(base);
  }, [editType]);

  return (
    <div className="space-y-4">
      {/* Top Action Strip */}
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <p className="text-xs text-ink-muted">{t("routines.subtitle")}</p>
        </div>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => setImportOpen(true)}
            className="btn-secondary min-h-[40px] px-3 text-xs"
          >
            <Download className="h-3.5 w-3.5 text-accent" strokeWidth={2} />
            <span>{t("routines.importBtn")}</span>
          </button>
          <button
            type="button"
            onClick={() => {
              setCreateError(null);
              setCreateModalOpen(true);
            }}
            className="btn-primary min-h-[40px] px-3 text-xs"
          >
            <Plus className="h-3.5 w-3.5" strokeWidth={2.25} />
            <span>{t("routines.newBtn")}</span>
          </button>
        </div>
      </div>

      <ErrorBanner error={error} />

      {notice && (
        <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-[#1B432C] border-l-[3px] border-l-[#22C55E] bg-[#0E2417] px-3.5 py-2.5 text-xs font-bold uppercase tracking-wider text-[#22C55E]">
          <span className="inline-flex items-center gap-2">
            <Check className="h-4 w-4 shrink-0" strokeWidth={2.5} />
            <span>{notice.message}</span>
          </span>
          {notice.showAgendaCta && (
            <button
              type="button"
              onClick={onSwitchToAgenda}
              className="inline-flex items-center gap-1 rounded-xl border border-[#22C55E]/40 bg-surface/80 px-2.5 py-1 text-[11px] font-bold text-[#22C55E]"
            >
              <CalendarDays className="h-3.5 w-3.5" strokeWidth={2} />
              <span>{t("routines.noticeProjectAction")}</span>
            </button>
          )}
        </div>
      )}

      {/* Splits List (Mobile-First Cards) */}
      <section className="space-y-2.5">
        <div className="flex items-center justify-between">
          <h2 className="lab-eyebrow">{t("routines.title")}</h2>
          <span className="font-mono text-xs text-ink-muted tabular-nums">
            {splits.length} {t("common.total")}
          </span>
        </div>

        {loadingList ? (
          <div className="space-y-2">
            <div className="h-20 animate-pulse rounded-xl border border-hairline bg-surface" />
            <div className="h-20 animate-pulse rounded-xl border border-hairline bg-surface" />
          </div>
        ) : splits.length === 0 ? (
          <div className="editorial-card p-6 text-center">
            <p className="text-sm font-bold text-ink">
              {t("routines.emptyTitle")}
            </p>
            <p className="mt-1 text-xs text-ink-muted">
              {t("routines.emptyBody")}
            </p>
          </div>
        ) : (
          <ul className="space-y-2">
            {splits.map((split) => {
              const selected = split.id === selectedSplitId;
              return (
                <li
                  key={split.id}
                  className={`editorial-card p-3.5 transition-colors ${
                    selected
                      ? "border-accent border-l-[3px] border-l-accent"
                      : ""
                  }`}
                >
                  <button
                    type="button"
                    onClick={() => setSelectedSplitId(split.id)}
                    className="w-full text-left"
                  >
                    <div className="flex items-start justify-between gap-2">
                      <p className="font-bold text-ink">{split.name}</p>
                      {split.active && (
                        <span className="shrink-0 rounded-xl border border-[#1B432C] bg-[#0E2417] px-2 py-0.5 text-[10px] font-bold uppercase tracking-wider text-[#22C55E]">
                          {t("common.active")}
                        </span>
                      )}
                    </div>
                    <p className="mt-0.5 font-mono text-[11px] text-ink-muted tabular-nums">
                      {formatSplitType(split.splitType, language)} ·{" "}
                      {split.daysPerWeek}
                      {t("common.perWeek")}
                      {split.generatedByLocalAi
                        ? ` · ${t("routines.localAiTag")}`
                        : ""}
                    </p>
                  </button>

                  <div className="mt-2.5 flex flex-wrap items-center gap-1.5 border-t border-hairline pt-2.5">
                    {!split.active && (
                      <button
                        type="button"
                        onClick={() => handleActivateSplit(split.id)}
                        disabled={busyAction !== null}
                        className="btn-secondary px-2.5 py-1 text-xs"
                      >
                        <Check className="h-3.5 w-3.5" strokeWidth={2} />
                        <span>{t("routines.activate")}</span>
                      </button>
                    )}
                    <button
                      type="button"
                      onClick={() =>
                        setShareSplit({ id: split.id, name: split.name })
                      }
                      className="btn-secondary px-2.5 py-1 text-xs"
                    >
                      <Share2
                        className="h-3.5 w-3.5 text-accent"
                        strokeWidth={2}
                      />
                      <span>{t("routines.shareBtn")}</span>
                    </button>
                    <button
                      type="button"
                      onClick={() => handleDuplicateSplit(split)}
                      disabled={busyAction !== null}
                      className="btn-ghost px-2 py-1 text-xs"
                    >
                      <Copy className="h-3.5 w-3.5" strokeWidth={1.75} />
                      <span>{t("routines.duplicate")}</span>
                    </button>
                    <button
                      type="button"
                      onClick={() => handleDeleteSplit(split)}
                      disabled={busyAction !== null}
                      className="btn-ghost ml-auto px-2 py-1 text-xs text-accent hover:bg-[#2A1215]"
                    >
                      <Trash2 className="h-3.5 w-3.5" strokeWidth={1.75} />
                      <span>{t("common.delete")}</span>
                    </button>
                  </div>
                </li>
              );
            })}
          </ul>
        )}
      </section>

      {/* Selected Split Editor */}
      {loadingDetail ? (
        <div className="h-64 animate-pulse rounded-xl border border-hairline bg-surface" />
      ) : !splitDetail ? (
        splits.length > 0 && (
          <div className="editorial-card p-6 text-center text-xs text-ink-muted">
            {t("routines.selectHint")}
          </div>
        )
      ) : (
        <div className="space-y-4">
          {/* Split Metadata Form */}
          <form
            onSubmit={handleSaveSplitMeta}
            className="editorial-card space-y-3.5 p-4"
          >
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h3 className="lab-eyebrow text-accent">
                {t("routines.settingsTitle")}
              </h3>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() =>
                    setShareSplit({ id: splitDetail.id, name: splitDetail.name })
                  }
                  className="btn-ghost px-2 py-1 text-xs text-accent"
                >
                  <Share2 className="h-3.5 w-3.5" />
                  <span>{t("routines.shareBtn")}</span>
                </button>
                {splitDetail.active ? (
                  <span className="font-mono text-[10px] font-bold uppercase tracking-wider text-[#22C55E]">
                    {t("routines.activeInCalendar")}
                  </span>
                ) : (
                  <button
                    type="button"
                    onClick={() => handleActivateSplit(splitDetail.id)}
                    disabled={busyAction !== null}
                    className="btn-secondary px-2.5 py-1 text-xs"
                  >
                    {t("routines.setAsActive")}
                  </button>
                )}
              </div>
            </div>

            <div className="grid gap-3 sm:grid-cols-2">
              <div className="sm:col-span-2">
                <label
                  htmlFor="split-edit-name"
                  className="mb-1 block lab-eyebrow text-ink-secondary"
                >
                  {t("routines.nameLabel")}
                </label>
                <input
                  id="split-edit-name"
                  type="text"
                  required
                  maxLength={120}
                  value={editName}
                  onChange={(e) => setEditName(e.target.value)}
                  className="editorial-input"
                />
              </div>

              <div>
                <label
                  htmlFor="split-edit-type"
                  className="mb-1 block lab-eyebrow text-ink-secondary"
                >
                  {t("routines.splitTypeLabel")}
                </label>
                <AppSelect
                  id="split-edit-type"
                  title={t("routines.splitTypeLabel")}
                  value={editType}
                  onChange={(val) => setEditType(val as SplitType)}
                  triggerSize="sm"
                  options={splitSelectTypes.map((type) => ({
                    value: type,
                    label: formatSplitType(type, language),
                  }))}
                />
              </div>

              <div>
                <label
                  htmlFor="split-edit-days"
                  className="mb-1 block lab-eyebrow text-ink-secondary"
                >
                  {t("routines.daysPerWeekLabel")}
                </label>
                <input
                  id="split-edit-days"
                  type="number"
                  required
                  min={1}
                  max={7}
                  value={editDaysPerWeek}
                  onChange={(e) => setEditDaysPerWeek(e.target.value)}
                  className="editorial-input font-mono tabular-nums"
                />
              </div>

              <div className="sm:col-span-2">
                <label
                  htmlFor="split-edit-description"
                  className="mb-1 block lab-eyebrow text-ink-secondary"
                >
                  {t("routines.descriptionLabel")}
                </label>
                <input
                  id="split-edit-description"
                  type="text"
                  maxLength={1000}
                  value={editDescription}
                  onChange={(e) => setEditDescription(e.target.value)}
                  placeholder={t("routines.descriptionPlaceholder")}
                  className="editorial-input"
                />
              </div>
            </div>

            {splitDetail.aiRationale && (
              <p className="rounded-xl border border-hairline border-l-2 border-l-accent bg-canvas px-3 py-2 text-xs leading-relaxed text-ink-secondary">
                <span className="font-bold text-ink">
                  {t("routines.aiRationale")}
                </span>{" "}
                {splitDetail.aiRationale}
              </p>
            )}

            <div className="flex justify-end">
              <button
                type="submit"
                disabled={savingMeta}
                className="btn-secondary text-xs"
              >
                <Save className="h-3.5 w-3.5" strokeWidth={2} />
                <span>
                  {savingMeta ? t("common.saving") : t("routines.saveMeta")}
                </span>
              </button>
            </div>
          </form>

          {/* 7-Day Weekly Editor */}
          <section className="editorial-card space-y-4 p-4">
            <h3 className="lab-eyebrow text-accent">
              {t("routines.weekEditorTitle")}
            </h3>

            {/* Day-of-week Tabs */}
            <div className="grid grid-cols-7 gap-1">
              {DAYS_OF_WEEK.map((dow) => {
                const dayObj = splitDetail.days.find((d) => d.dayOfWeek === dow);
                const selected = selectedDayOfWeek === dow;
                const isRest = !dayObj || dayObj.restDay;
                return (
                  <button
                    key={dow}
                    type="button"
                    onClick={() => setSelectedDayOfWeek(dow)}
                    className={`flex min-h-[46px] flex-col items-center justify-center rounded-xl border py-1.5 text-center transition-colors ${
                      selected
                        ? "border-accent bg-accent-tint text-accent"
                        : "border-hairline bg-canvas text-ink-secondary hover:border-hairline-strong"
                    }`}
                  >
                    <span className="font-mono text-[11px] font-bold uppercase">
                      {formatWeekdayShort(dow, language)}
                    </span>
                    <span className="mt-0.5 font-mono text-[9px] text-ink-muted">
                      {isRest ? "—" : dayObj.items.length}
                    </span>
                  </button>
                );
              })}
            </div>

            {/* Day Metadata Form */}
            <form onSubmit={handleSaveDay} className="space-y-3">
              <div className="grid gap-3 sm:grid-cols-2">
                <div>
                  <label
                    htmlFor="day-edit-name"
                    className="mb-1 block lab-eyebrow text-ink-secondary"
                  >
                    {t("routines.dayNameLabel")}
                  </label>
                  <input
                    id="day-edit-name"
                    type="text"
                    maxLength={80}
                    value={dayName}
                    onChange={(e) => setDayName(e.target.value)}
                    className="editorial-input"
                  />
                </div>
                <div>
                  <label
                    htmlFor="day-edit-notes"
                    className="mb-1 block lab-eyebrow text-ink-secondary"
                  >
                    {t("routines.dayNotesLabel")}
                  </label>
                  <input
                    id="day-edit-notes"
                    type="text"
                    maxLength={500}
                    value={dayNotes}
                    onChange={(e) => setDayNotes(e.target.value)}
                    placeholder={t("routines.dayNotesPlaceholder")}
                    className="editorial-input"
                  />
                </div>
              </div>

              <div className="flex flex-wrap items-center justify-between gap-2">
                <label className="flex cursor-pointer items-center gap-2 text-xs font-semibold text-ink">
                  <input
                    type="checkbox"
                    checked={dayRest}
                    disabled={savingDay}
                    onChange={() => void handleToggleRestDay()}
                    className="h-4 w-4 accent-accent"
                  />
                  <span>{t("routines.restDayToggle")}</span>
                </label>

                <button
                  type="submit"
                  disabled={savingDay}
                  className="btn-secondary px-3 py-1.5 text-xs"
                >
                  <Save className="h-3.5 w-3.5" strokeWidth={2} />
                  <span>
                    {savingDay ? t("common.saving") : t("routines.saveDay")}
                  </span>
                </button>
              </div>
            </form>

            {/* Day Exercises List */}
            {dayRest ? (
              <p className="rounded-xl border border-dashed border-hairline p-5 text-center text-xs text-ink-muted">
                {t("routines.restDayNotice")}
              </p>
            ) : (
              <div className="space-y-2.5 border-t border-hairline pt-3">
                <div className="flex items-center justify-between gap-2">
                  <span className="lab-eyebrow">
                    {t("common.exercises")} ({sortedItems.length})
                  </span>
                  <button
                    type="button"
                    onClick={handleOpenAddExercise}
                    className="btn-primary px-3 py-1.5 text-xs"
                  >
                    <Plus className="h-3.5 w-3.5" strokeWidth={2.25} />
                    <span>{t("routines.addExercise")}</span>
                  </button>
                </div>

                {sortedItems.length === 0 ? (
                  <p className="rounded-xl border border-dashed border-hairline p-5 text-center text-xs text-ink-muted">
                    {t("routines.noExercisesDay")}
                  </p>
                ) : (
                  <ul className="space-y-2">
                    {sortedItems.map((item, idx) => {
                      const exName = pickExerciseName(item.exercise, language);
                      return (
                        <li
                          key={item.id}
                          className="flex items-center gap-2.5 rounded-xl border border-hairline bg-canvas p-2.5"
                        >
                          <ExerciseMedia
                            src={item.exercise?.mediaUrl}
                            alt={exName}
                            size="sm"
                          />
                          <div className="min-w-0 flex-1">
                            <p className="truncate text-xs font-bold text-ink">
                              {exName}
                            </p>
                            <div className="mt-0.5 flex flex-wrap items-center gap-1.5 font-mono text-[10px] text-ink-muted tabular-nums">
                              <span className="font-semibold text-ink">
                                {item.setsCount} × {item.repsTarget}
                              </span>
                              <span>{formatSeconds(item.restSeconds)}</span>
                              {item.targetWeight != null && (
                                <span>
                                  {item.targetWeight}
                                  {unitLabel}
                                </span>
                              )}
                              <TechniqueBadge
                                technique={item.trainingTechnique}
                                fallbackMode={item.setMode}
                              />
                            </div>
                          </div>

                          <div className="flex shrink-0 items-center gap-0.5">
                            <button
                              type="button"
                              disabled={idx === 0 || busyAction !== null}
                              onClick={() => handleMoveItem(idx, -1)}
                              aria-label={t("routines.moveUp")}
                              className="rounded-xl p-1.5 text-ink-muted hover:bg-elevated hover:text-ink disabled:opacity-30"
                            >
                              <ArrowUp className="h-3.5 w-3.5" />
                            </button>
                            <button
                              type="button"
                              disabled={
                                idx === sortedItems.length - 1 ||
                                busyAction !== null
                              }
                              onClick={() => handleMoveItem(idx, 1)}
                              aria-label={t("routines.moveDown")}
                              className="rounded-xl p-1.5 text-ink-muted hover:bg-elevated hover:text-ink disabled:opacity-30"
                            >
                              <ArrowDown className="h-3.5 w-3.5" />
                            </button>
                            <button
                              type="button"
                              onClick={() => handleOpenEditItem(item)}
                              aria-label={t("common.edit")}
                              className="rounded-xl p-1.5 text-ink-muted hover:bg-elevated hover:text-ink"
                            >
                              <Edit3 className="h-3.5 w-3.5" />
                            </button>
                            <button
                              type="button"
                              disabled={busyAction !== null}
                              onClick={() => handleDeleteItem(item)}
                              aria-label={t("common.delete")}
                              className="rounded-xl p-1.5 text-ink-muted hover:bg-[#2A1215] hover:text-accent"
                            >
                              <Trash2 className="h-3.5 w-3.5" />
                            </button>
                          </div>
                        </li>
                      );
                    })}
                  </ul>
                )}
              </div>
            )}
          </section>
        </div>
      )}

      {/* Create Split Modal */}
      {createModalOpen && (
        <ModalPortal>
          <div
            className="fixed inset-0 z-50 flex items-end justify-center bg-black/75 backdrop-blur-sm sm:items-center sm:p-4"
            role="dialog"
            aria-modal="true"
            aria-label={t("routines.createModalTitle")}
            onClick={() => setCreateModalOpen(false)}
          >
            <div
              className="animate-sheet-up sm:animate-modal-in flex max-h-[90dvh] w-full max-w-md flex-col overflow-hidden rounded-t-[28px] border border-hairline-strong bg-surface shadow-2xl sm:rounded-3xl"
              onClick={(e) => e.stopPropagation()}
            >
              <div className="flex justify-center pt-2.5 pb-1 sm:hidden">
                <div className="h-1 w-10 rounded-full bg-hairline-strong" />
              </div>
            <div className="flex items-center justify-between border-b border-hairline px-5 py-4">
              <div>
                <p className="lab-eyebrow text-accent">
                  {t("routines.createModalEyebrow")}
                </p>
                <h2 className="lab-heading mt-0.5 text-xl">
                  {t("routines.createModalTitle")}
                </h2>
              </div>
              <button
                type="button"
                onClick={() => setCreateModalOpen(false)}
                aria-label={t("common.close")}
                className="rounded-xl p-1.5 text-ink-muted hover:bg-elevated hover:text-ink"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <form
              onSubmit={handleCreateSplit}
              className="flex-1 space-y-4 overflow-y-auto px-5 py-4"
            >
              <ErrorBanner error={createError} />

              <div>
                <label
                  htmlFor="new-split-type"
                  className="mb-1 block lab-eyebrow text-ink-secondary"
                >
                  {t("routines.splitTypeLabel")}
                </label>
                <AppSelect
                  id="new-split-type"
                  title={t("routines.splitTypeLabel")}
                  value={newType}
                  onChange={(val) => handleSelectNewSplitType(val as SplitType)}
                  searchable
                  options={
                    splitCatalog.length > 0
                      ? splitCatalog.map((sp) => ({
                          value: sp.code,
                          label: sp.namePt,
                          badge: sp.frequencyLabel,
                          description: sp.typicalDistribution,
                        }))
                      : PRIMARY_SPLIT_TYPES.map((st) => ({
                          value: st,
                          label: formatSplitType(st, language),
                        }))
                  }
                />

                {selectedCatalogProfile && (
                  <div className="mt-2 space-y-1 rounded-xl border border-hairline bg-canvas p-3 text-xs text-ink-secondary">
                    <p>
                      <strong className="text-ink">
                        {t("routines.frequencyLabel")}
                      </strong>{" "}
                      {selectedCatalogProfile.frequencyLabel}
                    </p>
                    <p>
                      <strong className="text-ink">
                        {t("routines.distributionLabel")}
                      </strong>{" "}
                      {selectedCatalogProfile.typicalDistribution}
                    </p>
                    <p>
                      <strong className="text-ink">
                        {t("routines.recommendedLabel")}
                      </strong>{" "}
                      {selectedCatalogProfile.recommendedFor}
                    </p>
                  </div>
                )}
              </div>

              <div>
                <label
                  htmlFor="new-split-name"
                  className="mb-1 block lab-eyebrow text-ink-secondary"
                >
                  {t("routines.nameLabel")}
                </label>
                <input
                  id="new-split-name"
                  type="text"
                  required
                  maxLength={120}
                  value={newName}
                  onChange={(e) => setNewName(e.target.value)}
                  className="editorial-input"
                />
              </div>

              <div>
                <label
                  htmlFor="new-split-days"
                  className="mb-1 block lab-eyebrow text-ink-secondary"
                >
                  {t("routines.daysPerWeekLabel")}
                </label>
                <input
                  id="new-split-days"
                  type="number"
                  required
                  min={1}
                  max={7}
                  value={newDaysPerWeek}
                  onChange={(e) => setNewDaysPerWeek(e.target.value)}
                  className="editorial-input font-mono tabular-nums"
                />
              </div>

              <div>
                <label
                  htmlFor="new-split-desc"
                  className="mb-1 block lab-eyebrow text-ink-secondary"
                >
                  {t("routines.descriptionLabel")}
                </label>
                <input
                  id="new-split-desc"
                  type="text"
                  maxLength={1000}
                  value={newDescription}
                  onChange={(e) => setNewDescription(e.target.value)}
                  placeholder={t("routines.descriptionPlaceholder")}
                  className="editorial-input"
                />
              </div>

              <label className="flex cursor-pointer items-center gap-2 text-xs font-semibold text-ink">
                <input
                  type="checkbox"
                  checked={newActivate}
                  onChange={(e) => setNewActivate(e.target.checked)}
                  className="h-4 w-4 accent-accent"
                />
                <span>{t("routines.activateOnCreate")}</span>
              </label>

              <div className="flex items-center justify-end gap-2 border-t border-hairline pt-4">
                <button
                  type="button"
                  onClick={() => setCreateModalOpen(false)}
                  className="btn-secondary"
                >
                  {t("common.cancel")}
                </button>
                <button
                  type="submit"
                  disabled={creatingSplit}
                  className="btn-primary"
                >
                  {creatingSplit
                    ? t("routines.creating")
                    : t("routines.createSubmit")}
                </button>
              </div>
            </form>
          </div>
        </div>
        </ModalPortal>
      )}

      {/* Exercise Picker Modal */}
      <ExercisePickerModal
        open={pickerOpen}
        onClose={() => setPickerOpen(false)}
        onSelect={handleExercisePicked}
      />

      {/* Workout Item Form Modal */}
      <WorkoutItemFormModal
        open={itemModalOpen}
        mode={itemModalMode}
        exercise={pickedExercise}
        initialItem={editingItem}
        weightUnit={weightUnit}
        submitting={itemSubmitting}
        error={itemError}
        onClose={() => setItemModalOpen(false)}
        onChangeExercise={
          itemModalMode === "create"
            ? () => {
                setItemModalOpen(false);
                setPickerOpen(true);
              }
            : undefined
        }
        onSubmit={handleSubmitItem}
      />

      {/* Share Routine Modal */}
      <ShareRoutineModal
        open={Boolean(shareSplit)}
        splitId={shareSplit?.id ?? null}
        splitName={shareSplit?.name ?? null}
        onClose={() => setShareSplit(null)}
      />

      {/* Import Routine Modal */}
      <ImportRoutineModal
        open={importOpen}
        onClose={() => setImportOpen(false)}
        onImported={(imported) => {
          skipNextDetailFetchIdRef.current = imported.id;
          applySplitDetail(imported);
          void loadSplitsList(imported.id);
          showNotice(t("import.successMsg"), imported.active, 5000);
        }}
      />

      {/* In-app Styled Confirmation Modal */}
      <ConfirmModal
        open={Boolean(confirmState)}
        title={confirmState?.title ?? ""}
        message={confirmState?.message ?? ""}
        confirmLabel={confirmState?.confirmLabel ?? t("common.delete")}
        cancelLabel={t("common.cancel")}
        variant={confirmState?.variant ?? "danger"}
        loading={confirmLoading}
        onCancel={() => {
          if (!confirmLoading) setConfirmState(null);
        }}
        onConfirm={async () => {
          if (!confirmState) return;
          setConfirmLoading(true);
          try {
            await confirmState.onConfirm();
          } finally {
            setConfirmLoading(false);
            setConfirmState(null);
          }
        }}
      />
    </div>
  );
}
