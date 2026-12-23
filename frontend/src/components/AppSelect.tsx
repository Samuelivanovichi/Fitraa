"use client";

import React, { useEffect, useMemo, useRef, useState } from "react";
import { Check, ChevronDown, Search, X } from "lucide-react";
import { ModalPortal } from "@/components/ModalPortal";
import { useBodyScrollLock } from "@/hooks/useBodyScrollLock";

export interface AppSelectOption {
  value: string;
  label: string;
  description?: string;
  badge?: string;
  disabled?: boolean;
}

export interface AppSelectGroup {
  label: string;
  options: AppSelectOption[];
}

export interface AppSelectProps {
  id?: string;
  value: string;
  onChange: (value: string) => void;
  options?: AppSelectOption[];
  groups?: AppSelectGroup[];
  placeholder?: string;
  title?: string;
  subtitle?: string;
  searchable?: boolean;
  searchPlaceholder?: string;
  disabled?: boolean;
  className?: string;
  triggerSize?: "sm" | "md";
  ariaLabel?: string;
}

function normalizeSearch(text: string): string {
  return text
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase()
    .trim();
}

export function AppSelect({
  id,
  value,
  onChange,
  options,
  groups,
  placeholder = "Selecionar...",
  title,
  subtitle,
  searchable,
  searchPlaceholder = "Buscar opção...",
  disabled = false,
  className = "",
  triggerSize = "md",
  ariaLabel,
}: AppSelectProps) {
  const [open, setOpen] = useState(false);
  const [query, setQuery] = useState("");
  const searchInputRef = useRef<HTMLInputElement | null>(null);

  useBodyScrollLock(open);

  const normalizedGroups: AppSelectGroup[] = useMemo(() => {
    if (groups && groups.length > 0) {
      return groups;
    }
    return [{ label: "", options: options ?? [] }];
  }, [groups, options]);

  const flatOptions: AppSelectOption[] = useMemo(
    () => normalizedGroups.flatMap((g) => g.options),
    [normalizedGroups]
  );

  const selectedOption = useMemo(
    () => flatOptions.find((opt) => opt.value === value) ?? null,
    [flatOptions, value]
  );

  const shouldShowSearch = searchable ?? flatOptions.length > 8;

  const filteredGroups = useMemo(() => {
    const q = normalizeSearch(query);
    if (!q) return normalizedGroups;
    return normalizedGroups
      .map((group) => {
        const groupMatch = normalizeSearch(group.label).includes(q);
        const matchedOptions = groupMatch
          ? group.options
          : group.options.filter(
              (opt) =>
                normalizeSearch(opt.label).includes(q) ||
                (opt.description && normalizeSearch(opt.description).includes(q)) ||
                (opt.badge && normalizeSearch(opt.badge).includes(q))
            );
        return { ...group, options: matchedOptions };
      })
      .filter((group) => group.options.length > 0);
  }, [normalizedGroups, query]);

  useEffect(() => {
    if (!open) {
      setQuery("");
      return;
    }
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        event.stopPropagation();
        setOpen(false);
      }
    };
    window.addEventListener("keydown", onKeyDown, true);
    return () => window.removeEventListener("keydown", onKeyDown, true);
  }, [open]);

  const handleSelect = (opt: AppSelectOption) => {
    if (opt.disabled) return;
    onChange(opt.value);
    setOpen(false);
  };

  const sizeClass =
    triggerSize === "sm"
      ? "min-h-[38px] px-3 py-1.5 text-xs rounded-xl"
      : "min-h-[44px] px-3.5 py-2.5 text-sm rounded-[0.875rem]";

  return (
    <>
      <button
        id={id}
        type="button"
        disabled={disabled}
        aria-haspopup="listbox"
        aria-expanded={open}
        aria-label={ariaLabel ?? title ?? placeholder}
        onClick={() => !disabled && setOpen(true)}
        className={`group flex w-full items-center justify-between gap-2.5 border border-hairline-strong bg-elevated text-left font-medium text-ink transition-all hover:border-ink-muted focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/20 disabled:cursor-not-allowed disabled:opacity-50 ${sizeClass} ${className}`}
      >
        <span
          className={`min-w-0 flex-1 truncate ${
            selectedOption ? "text-ink" : "text-ink-muted"
          }`}
        >
          {selectedOption ? selectedOption.label : placeholder}
        </span>
        <ChevronDown
          size={triggerSize === "sm" ? 14 : 16}
          className={`shrink-0 text-ink-muted transition-transform duration-200 ${
            open ? "rotate-180 text-accent" : "group-hover:text-ink"
          }`}
        />
      </button>

      {open && (
        <ModalPortal>
          <div
            className="fixed inset-0 z-[90] flex items-end justify-center bg-black/70 backdrop-blur-sm sm:items-center sm:p-4"
            onClick={() => setOpen(false)}
            role="dialog"
            aria-modal="true"
            aria-label={title ?? ariaLabel ?? "Selecionar opção"}
          >
            <div
              className="animate-sheet-up sm:animate-modal-in flex max-h-[82dvh] w-full flex-col overflow-hidden rounded-t-[28px] border border-hairline-strong bg-surface shadow-2xl sm:max-w-md sm:rounded-3xl"
              onClick={(e) => e.stopPropagation()}
            >
              {/* Mobile drag indicator */}
              <div className="flex justify-center pt-2.5 pb-1 sm:hidden">
                <div className="h-1 w-10 rounded-full bg-hairline-strong" />
              </div>

              {/* Header */}
              <div className="flex items-center justify-between gap-3 border-b border-hairline px-5 py-3.5">
                <div className="min-w-0">
                  <h3 className="truncate text-base font-bold text-ink">
                    {title ?? ariaLabel ?? "Selecionar"}
                  </h3>
                  {subtitle && (
                    <p className="mt-0.5 truncate text-xs text-ink-muted">
                      {subtitle}
                    </p>
                  )}
                </div>
                <button
                  type="button"
                  onClick={() => setOpen(false)}
                  aria-label="Fechar"
                  className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full border border-hairline bg-elevated text-ink-muted transition-colors hover:text-ink"
                >
                  <X size={16} />
                </button>
              </div>

              {/* Optional search bar */}
              {shouldShowSearch && (
                <div className="border-b border-hairline px-4 py-2.5">
                  <div className="relative flex items-center">
                    <Search
                      size={15}
                      className="pointer-events-none absolute left-3 text-ink-muted"
                    />
                    <input
                      ref={searchInputRef}
                      type="text"
                      value={query}
                      onChange={(e) => setQuery(e.target.value)}
                      placeholder={searchPlaceholder}
                      className="w-full rounded-xl border border-hairline-strong bg-elevated py-2 pl-9 pr-8 text-sm text-ink placeholder:text-ink-muted focus:border-accent focus:outline-none"
                    />
                    {query && (
                      <button
                        type="button"
                        onClick={() => setQuery("")}
                        aria-label="Limpar busca"
                        className="absolute right-2.5 flex h-5 w-5 items-center justify-center rounded-full text-ink-muted hover:text-ink"
                      >
                        <X size={13} />
                      </button>
                    )}
                  </div>
                </div>
              )}

              {/* Option list */}
              <div
                role="listbox"
                className="flex-1 overflow-y-auto px-3 py-2.5 pb-[max(1rem,env(safe-area-inset-bottom))]"
              >
                {filteredGroups.length === 0 ? (
                  <div className="py-10 text-center text-sm text-ink-muted">
                    Nenhuma opção encontrada.
                  </div>
                ) : (
                  <div className="space-y-3">
                    {filteredGroups.map((group, groupIdx) => (
                      <div key={group.label || `group-${groupIdx}`}>
                        {group.label && (
                          <div className="px-2.5 pt-1 pb-1.5 text-[11px] font-bold uppercase tracking-wider text-ink-muted">
                            {group.label}
                          </div>
                        )}
                        <div className="space-y-1">
                          {group.options.map((opt) => {
                            const isSelected = opt.value === value;
                            return (
                              <button
                                key={`${groupIdx}-${opt.value}`}
                                type="button"
                                role="option"
                                aria-selected={isSelected}
                                disabled={opt.disabled}
                                onClick={() => handleSelect(opt)}
                                className={`flex w-full items-center justify-between gap-3 rounded-2xl border px-3.5 py-3 text-left transition-all ${
                                  isSelected
                                    ? "border-accent-border bg-accent-tint text-ink"
                                    : "border-transparent bg-transparent text-ink hover:bg-elevated"
                                } ${opt.disabled ? "cursor-not-allowed opacity-45" : "active:scale-[0.99]"}`}
                              >
                                <div className="min-w-0 flex-1">
                                  <div className="flex items-center gap-2">
                                    <span
                                      className={`truncate text-sm ${
                                        isSelected ? "font-bold text-ink" : "font-medium"
                                      }`}
                                    >
                                      {opt.label}
                                    </span>
                                    {opt.badge && (
                                      <span className="shrink-0 rounded-full border border-hairline bg-elevated px-2 py-0.5 text-[10px] font-semibold text-ink-muted">
                                        {opt.badge}
                                      </span>
                                    )}
                                  </div>
                                  {opt.description && (
                                    <p className="mt-0.5 text-xs leading-snug text-ink-muted">
                                      {opt.description}
                                    </p>
                                  )}
                                </div>
                                <div
                                  className={`flex h-5 w-5 shrink-0 items-center justify-center rounded-full border transition-all ${
                                    isSelected
                                      ? "border-accent bg-accent text-accent-fg"
                                      : "border-hairline-strong bg-transparent"
                                  }`}
                                >
                                  {isSelected && <Check size={12} strokeWidth={3} />}
                                </div>
                              </button>
                            );
                          })}
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            </div>
          </div>
        </ModalPortal>
      )}
    </>
  );
}
