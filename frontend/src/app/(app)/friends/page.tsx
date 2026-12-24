"use client";

import React, {
  Suspense,
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
} from "react";
import { useRouter, useSearchParams } from "next/navigation";
import {
  Camera,
  Check,
  ChevronLeft,
  ChevronRight,
  Copy,
  Crown,
  Dumbbell,
  Flame,
  Handshake,
  ImagePlus,
  Plus,
  RefreshCw,
  Search,
  Sparkles,
  Trash2,
  Trophy,
  UserCheck,
  UserMinus,
  UserPlus,
  Users,
  X,
} from "lucide-react";
import { ErrorBanner } from "@/components/ErrorBanner";
import { ModalPortal } from "@/components/ModalPortal";
import { normalizeMediaUrl } from "@/components/ExerciseMedia";
import { socialApi } from "@/lib/api/endpoints";
import { getCached, setCached } from "@/lib/api/swrCache";
import type {
  FriendProfileView,
  FriendSummaryView,
  JointInviteView,
  JointWorkoutMode,
  ReactionEmoji,
  SocialOverviewView,
  UserSearchResultView,
  WorkoutPostType,
  WorkoutPostView,
} from "@/lib/api/types";
import { triggerHaptic } from "@/contexts/AppearanceContext";

type SocialTab = "FEED" | "FRIENDS" | "JOINT" | "DUELS";

function AvatarCircle({
  name,
  avatarUrl,
  size = "md",
  ring = false,
}: {
  name: string;
  avatarUrl: string | null;
  size?: "sm" | "md" | "lg";
  ring?: boolean;
}) {
  const src = normalizeMediaUrl(avatarUrl);
  const initials = (name || "A")
    .trim()
    .split(/\s+/)
    .slice(0, 2)
    .map((p) => p[0]?.toUpperCase() ?? "")
    .join("");
  const sizeClass =
    size === "sm"
      ? "h-9 w-9 text-xs"
      : size === "lg"
        ? "h-14 w-14 text-base"
        : "h-11 w-11 text-xs";

  return (
    <div
      className={`relative shrink-0 overflow-hidden rounded-full ${sizeClass} ${
        ring ? "ring-2 ring-accent ring-offset-2 ring-offset-canvas" : "border border-hairline-strong"
      }`}
    >
      {src ? (
        <img src={src} alt={name} className="h-full w-full object-cover" />
      ) : (
        <div className="flex h-full w-full items-center justify-center bg-accent-soft font-bold text-accent">
          {initials || "A"}
        </div>
      )}
    </div>
  );
}

function formatRelativeTime(iso: string): string {
  const diffMs = Date.now() - new Date(iso).getTime();
  const mins = Math.max(1, Math.floor(diffMs / 60000));
  if (mins < 60) return `${mins} min`;
  const hrs = Math.floor(mins / 60);
  if (hrs < 24) return `${hrs}h`;
  return `${Math.floor(hrs / 24)}d`;
}

const MODE_LABELS: Record<JointWorkoutMode, { title: string; desc: string }> = {
  SENDER_WORKOUT: {
    title: "Meu treino",
    desc: "Vocês dois fazem o seu treino de hoje",
  },
  RECEIVER_WORKOUT: {
    title: "Treino do amigo",
    desc: "Vocês dois fazem o treino do seu amigo hoje",
  },
  HYBRID: {
    title: "Misto (50/50)",
    desc: "Combina os exercícios dos dois em uma sessão única",
  },
};

const EMOJI_UI: { key: ReactionEmoji; icon: string; label: string }[] = [
  { key: "FIRE", icon: "🔥", label: "Fogo" },
  { key: "MUSCLE", icon: "💪", label: "Força" },
  { key: "CLAP", icon: "👏", label: "Mandou bem" },
];

/**
 * Compresses large smartphone photos (e.g. 12–50MP camera captures) to a crisp
 * max-1280px JPEG (~200–350 KB) before upload so posts succeed reliably & fast on mobile!
 */
async function compressImageForUpload(file: File): Promise<File> {
  if (typeof window === "undefined" || file.size <= 450 * 1024) {
    return file;
  }
  return new Promise<File>((resolve) => {
    const objectUrl = URL.createObjectURL(file);
    const img = new Image();
    img.onload = () => {
      try {
        const maxSide = 1280;
        let { naturalWidth: w, naturalHeight: h } = img;
        if (w > maxSide || h > maxSide) {
          const ratio = Math.min(maxSide / w, maxSide / h);
          w = Math.max(1, Math.round(w * ratio));
          h = Math.max(1, Math.round(h * ratio));
        }
        const canvas = document.createElement("canvas");
        canvas.width = w;
        canvas.height = h;
        const ctx = canvas.getContext("2d");
        if (!ctx) {
          URL.revokeObjectURL(objectUrl);
          resolve(file);
          return;
        }
        ctx.fillStyle = "#000000";
        ctx.fillRect(0, 0, w, h);
        ctx.drawImage(img, 0, 0, w, h);
        canvas.toBlob(
          (blob) => {
            URL.revokeObjectURL(objectUrl);
            if (!blob || blob.size >= file.size) {
              resolve(file);
              return;
            }
            const baseName = file.name.replace(/\.[^.]+$/, "") || "treino";
            resolve(new File([blob], `${baseName}.jpg`, { type: "image/jpeg" }));
          },
          "image/jpeg",
          0.84
        );
      } catch {
        URL.revokeObjectURL(objectUrl);
        resolve(file);
      }
    };
    img.onerror = () => {
      URL.revokeObjectURL(objectUrl);
      resolve(file);
    };
    img.src = objectUrl;
  });
}

function FriendsContent() {
  const router = useRouter();
  const searchParams = useSearchParams();

  const [tab, setTab] = useState<SocialTab>("FEED");
  const [overview, setOverview] = useState<SocialOverviewView | null>(() =>
    getCached<SocialOverviewView>("social:overview")
  );
  const [loading, setLoading] = useState(
    () => !getCached<SocialOverviewView>("social:overview")
  );
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [banner, setBanner] = useState<string | null>(null);

  // Search & Add friend
  const [searchQuery, setSearchQuery] = useState("");
  const [searchResults, setSearchResults] = useState<UserSearchResultView[]>([]);
  const [searching, setSearching] = useState(false);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [copiedCode, setCopiedCode] = useState(false);

  // Friend profile modal
  const [friendProfile, setFriendProfile] = useState<FriendProfileView | null>(null);
  const [loadingProfile, setLoadingProfile] = useState(false);
  const [profileModalOpen, setProfileModalOpen] = useState(false);

  // Confirm remove friend modal (zero native window.confirm!)
  const [confirmRemove, setConfirmRemove] = useState<FriendSummaryView | null>(null);

  // Joint workout invite modal
  const [inviteTarget, setInviteTarget] = useState<FriendSummaryView | null>(null);
  const [inviteMode, setInviteMode] = useState<JointWorkoutMode>("SENDER_WORKOUT");
  const [inviteNote, setInviteNote] = useState("");
  const [sendingInvite, setSendingInvite] = useState(false);

  // Story viewer modal
  const [activeStory, setActiveStory] = useState<WorkoutPostView | null>(null);

  // Post photo modal
  const [postModalOpen, setPostModalOpen] = useState(false);
  const [postType, setPostType] = useState<WorkoutPostType>("STORY");
  const [postCaption, setPostCaption] = useState("");
  const [postFile, setPostFile] = useState<File | null>(null);
  const [postPreviewUrl, setPostPreviewUrl] = useState<string | null>(null);
  const [uploadingPost, setUploadingPost] = useState(false);
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const cameraInputRef = useRef<HTMLInputElement | null>(null);

  const loadOverview = useCallback(async (manual = false) => {
    if (manual) setRefreshing(true);
    try {
      const data = await socialApi.getOverview();
      setCached("social:overview", data);
      setOverview(data);
      setError(null);
    } catch (err) {
      setError(err);
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, []);

  useEffect(() => {
    void loadOverview();
  }, [loadOverview]);

  useEffect(() => {
    if (searchParams.get("post") === "1") {
      setPostType("FEED");
      setPostModalOpen(true);
    }
  }, [searchParams]);

  useEffect(() => {
    if (!postFile) {
      setPostPreviewUrl(null);
      return;
    }
    const url = URL.createObjectURL(postFile);
    setPostPreviewUrl(url);
    return () => URL.revokeObjectURL(url);
  }, [postFile]);

  const showToast = (msg: string) => {
    setBanner(msg);
    setTimeout(() => setBanner((cur) => (cur === msg ? null : cur)), 4000);
  };

  const copyMyFriendCode = async () => {
    const code = overview?.myFriendCode;
    if (!code) return;
    let ok = false;
    try {
      if (navigator.clipboard && typeof navigator.clipboard.writeText === "function") {
        await navigator.clipboard.writeText(code);
        ok = true;
      }
    } catch {
      ok = false;
    }
    if (!ok && typeof document !== "undefined") {
      try {
        const ta = document.createElement("textarea");
        ta.value = code;
        ta.setAttribute("readonly", "");
        ta.style.position = "fixed";
        ta.style.opacity = "0";
        document.body.appendChild(ta);
        ta.select();
        ok = document.execCommand("copy");
        ta.remove();
      } catch {
        ok = false;
      }
    }
    if (ok) {
      triggerHaptic(12);
      setCopiedCode(true);
      setTimeout(() => setCopiedCode(false), 2000);
    }
  };

  const openFriendProfile = async (friendUserId: string) => {
    setProfileModalOpen(true);
    setLoadingProfile(true);
    setFriendProfile(null);
    setError(null);
    try {
      const data = await socialApi.getFriendProfile(friendUserId);
      setFriendProfile(data);
    } catch (err) {
      setProfileModalOpen(false);
      setError(err);
    } finally {
      setLoadingProfile(false);
    }
  };

  const handleSearch = async (e: React.FormEvent) => {
    e.preventDefault();
    const q = searchQuery.trim();
    if (q.length < 2) return;
    setSearching(true);
    setError(null);
    try {
      const res = await socialApi.searchUsers(q);
      setSearchResults(res);
      if (res.length === 0) {
        showToast("Nenhum atleta encontrado com esse nome ou código.");
      }
    } catch (err) {
      setError(err);
    } finally {
      setSearching(false);
    }
  };

  const handleAddByCodeDirectly = async () => {
    const code = searchQuery.trim();
    if (code.length < 4) return;
    setBusyId("by-code");
    setError(null);
    try {
      await socialApi.sendFriendRequest({ friendCode: code });
      triggerHaptic(15);
      showToast("Convite enviado pelo código de amizade!");
      setSearchQuery("");
      setSearchResults([]);
      await loadOverview();
    } catch (err) {
      setError(err);
    } finally {
      setBusyId(null);
    }
  };

  const handleSendFriendRequest = async (targetUserId: string) => {
    setBusyId(targetUserId);
    setError(null);
    try {
      await socialApi.sendFriendRequest({ targetUserId });
      triggerHaptic(15);
      showToast("Convite de amizade enviado!");
      setSearchResults((prev) =>
        prev.map((u) =>
          u.userId === targetUserId ? { ...u, relationshipStatus: "PENDING_SENT" } : u
        )
      );
      await loadOverview();
    } catch (err) {
      setError(err);
    } finally {
      setBusyId(null);
    }
  };

  const handleRespondFriend = async (friendshipId: string, accept: boolean) => {
    setBusyId(friendshipId);
    setError(null);
    try {
      await socialApi.respondFriendRequest(friendshipId, accept);
      triggerHaptic(15);
      showToast(accept ? "Amizade confirmada!" : "Convite recusado.");
      await loadOverview();
    } catch (err) {
      setError(err);
    } finally {
      setBusyId(null);
    }
  };

  const handleConfirmRemoveFriend = async () => {
    if (!confirmRemove) return;
    setBusyId(confirmRemove.friendshipId);
    setError(null);
    try {
      await socialApi.removeFriendship(confirmRemove.friendshipId);
      setConfirmRemove(null);
      showToast("Amizade removida.");
      await loadOverview();
    } catch (err) {
      setError(err);
    } finally {
      setBusyId(null);
    }
  };

  const handleSendJointInvite = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!inviteTarget) return;
    setSendingInvite(true);
    setError(null);
    try {
      await socialApi.inviteJointWorkout({
        friendUserId: inviteTarget.userId,
        mode: inviteMode,
        note: inviteNote.trim() || undefined,
      });
      triggerHaptic([15, 25, 15]);
      showToast(`Convite enviado para ${inviteTarget.fullName}! Aguardando confirmação.`);
      setInviteTarget(null);
      setInviteNote("");
      setTab("JOINT");
      await loadOverview();
    } catch (err) {
      setError(err);
    } finally {
      setSendingInvite(false);
    }
  };

  const handleRespondJointInvite = async (invite: JointInviteView, accept: boolean) => {
    setBusyId(invite.id);
    setError(null);
    try {
      await socialApi.respondJointWorkout(invite.id, accept);
      triggerHaptic([20, 30, 20]);
      if (accept) {
        showToast("Treino em dupla confirmado e aplicado em Hoje!");
      } else {
        showToast("Convite recusado.");
      }
      await loadOverview();
    } catch (err) {
      setError(err);
    } finally {
      setBusyId(null);
    }
  };

  const handleCreatePost = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!postFile) return;
    setUploadingPost(true);
    setError(null);
    try {
      const optimized = await compressImageForUpload(postFile);
      await socialApi.createPost(optimized, postType, postCaption);
      triggerHaptic([20, 30, 20]);
      setPostModalOpen(false);
      setPostFile(null);
      setPostCaption("");
      showToast(postType === "STORY" ? "Storie publicado por 24h!" : "Foto publicada no feed dos amigos!");
      await loadOverview();
    } catch (err) {
      setError(err);
    } finally {
      setUploadingPost(false);
    }
  };

  const handleCancelOutgoing = async (friendshipId: string) => {
    setBusyId(friendshipId);
    setError(null);
    try {
      await socialApi.removeFriendship(friendshipId);
      showToast("Convite cancelado.");
      await loadOverview();
    } catch (err) {
      setError(err);
    } finally {
      setBusyId(null);
    }
  };

  const handleReact = async (postId: string, emoji: ReactionEmoji) => {
    triggerHaptic(10);
    // Instant optimistic UI update
    const applyOptimistic = (p: WorkoutPostView): WorkoutPostView => {
      if (p.id !== postId) return p;
      const counts = { ...(p.reactionCounts ?? { FIRE: 0, MUSCLE: 0, CLAP: 0 }) };
      if (p.myReaction === emoji) {
        counts[emoji] = Math.max(0, (counts[emoji] ?? 1) - 1);
        return { ...p, myReaction: null, reactionCounts: counts };
      }
      if (p.myReaction) {
        counts[p.myReaction] = Math.max(0, (counts[p.myReaction] ?? 1) - 1);
      }
      counts[emoji] = (counts[emoji] ?? 0) + 1;
      return { ...p, myReaction: emoji, reactionCounts: counts };
    };
    setOverview((prev) =>
      prev
        ? {
            ...prev,
            stories: prev.stories.map(applyOptimistic),
            feedPosts: prev.feedPosts.map(applyOptimistic),
          }
        : prev
    );
    setActiveStory((cur) => (cur ? applyOptimistic(cur) : cur));

    try {
      const updated = await socialApi.reactToPost(postId, emoji);
      setOverview((prev) => {
        if (!prev) return prev;
        const next = {
          ...prev,
          stories: prev.stories.map((p) => (p.id === postId ? updated : p)),
          feedPosts: prev.feedPosts.map((p) => (p.id === postId ? updated : p)),
        };
        setCached("social:overview", next);
        return next;
      });
      setActiveStory((cur) => (cur && cur.id === postId ? updated : cur));
    } catch (err) {
      setError(err);
      void loadOverview();
    }
  };

  const handleDeletePost = async (postId: string) => {
    setBusyId(postId);
    try {
      await socialApi.deletePost(postId);
      setActiveStory((cur) => (cur && cur.id === postId ? null : cur));
      showToast("Publicação removida.");
      await loadOverview();
    } catch (err) {
      setError(err);
    } finally {
      setBusyId(null);
    }
  };

  const pendingJointCount = useMemo(
    () =>
      overview?.jointInvites.filter((i) => i.incoming && i.status === "PENDING")
        .length ?? 0,
    [overview]
  );

  const pendingFriendCount = overview?.incomingRequests.length ?? 0;

  if (loading) {
    return (
      <div className="flex flex-col items-center gap-3 py-16 text-center">
        <div className="h-6 w-6 animate-spin rounded-full border-2 border-hairline border-t-accent" />
        <p className="text-xs text-ink-muted">Carregando comunidade...</p>
      </div>
    );
  }

  return (
    <div className="space-y-4 pb-6">
      {/* Header + Quick Post Button */}
      <div className="flex items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold tracking-tight text-ink">Amigos</h1>
          <p className="text-xs text-ink-muted">
            Sequência: <strong className="text-ink">{overview?.myStreakDays ?? 0}d</strong> ·{" "}
            {overview?.friends.length ?? 0}{" "}
            {(overview?.friends.length ?? 0) === 1 ? "amigo" : "amigos"}
          </p>
        </div>
        <div className="flex items-center gap-2">
          <button
            type="button"
            disabled={refreshing}
            onClick={() => void loadOverview(true)}
            aria-label="Atualizar"
            className="flex h-9 w-9 items-center justify-center rounded-full border border-hairline bg-surface text-ink-secondary active:scale-95"
          >
            <RefreshCw className={`h-4 w-4 ${refreshing ? "animate-spin text-accent" : ""}`} />
          </button>
          <button
            type="button"
            onClick={() => {
              setPostType("STORY");
              setPostModalOpen(true);
            }}
            className="btn-primary min-h-[38px] rounded-full px-3.5 text-xs"
          >
            <Camera className="h-3.5 w-3.5" />
            <span>Postar treino</span>
          </button>
        </div>
      </div>

      {banner && (
        <div className="rounded-2xl border border-[#22C55E]/35 bg-[#22C55E]/10 px-3.5 py-2.5 text-xs font-semibold text-[#22C55E]">
          {banner}
        </div>
      )}
      <ErrorBanner error={error} />

      {/* 24h Stories Strip */}
      <section className="no-scrollbar flex items-center gap-3 overflow-x-auto pb-1">
        <button
          type="button"
          onClick={() => {
            setPostType("STORY");
            setPostModalOpen(true);
          }}
          className="flex shrink-0 flex-col items-center gap-1.5"
        >
          <div className="relative flex h-16 w-16 items-center justify-center rounded-full border-2 border-dashed border-accent/60 bg-accent-soft text-accent transition-transform active:scale-95">
            <Plus className="h-6 w-6" strokeWidth={2.2} />
          </div>
          <span className="max-w-[68px] truncate text-[11px] font-semibold text-ink-secondary">
            Seu storie
          </span>
        </button>

        {overview?.stories.map((story) => (
          <button
            key={story.id}
            type="button"
            onClick={() => setActiveStory(story)}
            className="flex shrink-0 flex-col items-center gap-1.5 transition-transform active:scale-95"
          >
            <div className="rounded-full bg-gradient-to-tr from-[#F97316] via-accent to-[#EC4899] p-[2.5px]">
              <div className="rounded-full bg-canvas p-[2px]">
                <AvatarCircle
                  name={story.authorName}
                  avatarUrl={story.authorAvatarUrl}
                  size="lg"
                />
              </div>
            </div>
            <span className="max-w-[68px] truncate text-[11px] font-semibold text-ink">
              {story.isMine ? "Você" : story.authorName.split(" ")[0]}
            </span>
          </button>
        ))}

        {(!overview?.stories || overview.stories.length === 0) && (
          <div className="rounded-2xl border border-hairline bg-surface/70 px-3.5 py-3 text-xs text-ink-muted">
            Nenhum storie nas últimas 24h. Poste uma foto do treino para provar que foi hoje!
          </div>
        )}
      </section>

      {/* Clean Native Segmented Tabs */}
      <div className="grid grid-cols-4 gap-1 rounded-2xl border border-hairline bg-surface p-1">
        {(
          [
            { id: "FEED" as SocialTab, label: "Feed", badge: 0 },
            { id: "FRIENDS" as SocialTab, label: "Amigos", badge: pendingFriendCount },
            { id: "JOINT" as SocialTab, label: "Juntos", badge: pendingJointCount },
            { id: "DUELS" as SocialTab, label: "Disputa", badge: 0 },
          ] as const
        ).map((item) => (
          <button
            key={item.id}
            type="button"
            onClick={() => setTab(item.id)}
            className={`relative flex min-h-[36px] items-center justify-center gap-1 rounded-xl text-xs font-bold transition-all ${
              tab === item.id
                ? "bg-accent text-accent-fg shadow-sm"
                : "text-ink-secondary hover:text-ink"
            }`}
          >
            <span>{item.label}</span>
            {item.badge > 0 && (
              <span
                className={`flex h-4 min-w-[16px] items-center justify-center rounded-full px-1 text-[10px] font-extrabold ${
                  tab === item.id
                    ? "bg-white text-accent"
                    : "bg-accent text-accent-fg"
                }`}
              >
                {item.badge}
              </span>
            )}
          </button>
        ))}
      </div>

      {/* TAB 1: FEED */}
      {tab === "FEED" && (
        <section className="space-y-3">
          {overview?.feedPosts && overview.feedPosts.length > 0 ? (
            overview.feedPosts.map((post) => (
              <article
                key={post.id}
                className="overflow-hidden rounded-3xl border border-hairline bg-surface shadow-sm"
              >
                <div className="flex items-center justify-between gap-2 px-4 py-3">
                  <button
                    type="button"
                    onClick={() => void openFriendProfile(post.userId)}
                    className="flex min-w-0 items-center gap-2.5 text-left"
                  >
                    <AvatarCircle
                      name={post.authorName}
                      avatarUrl={post.authorAvatarUrl}
                      size="sm"
                    />
                    <div className="min-w-0">
                      <p className="truncate text-sm font-bold text-ink">
                        {post.authorName}
                      </p>
                      <p className="truncate text-[11px] text-ink-muted">
                        {post.workoutTitle || "Treino do Dia"} · {formatRelativeTime(post.createdAt)}
                      </p>
                    </div>
                  </button>
                  <div className="flex items-center gap-2">
                    <span className="inline-flex items-center gap-1 rounded-full bg-[#F97316]/15 px-2.5 py-1 text-[11px] font-bold text-[#F97316]">
                      <Flame className="h-3 w-3 fill-current" />
                      {post.streakDays}d
                    </span>
                    {post.isMine && (
                      <button
                        type="button"
                        disabled={busyId === post.id}
                        onClick={() => void handleDeletePost(post.id)}
                        aria-label="Excluir foto"
                        className="rounded-full p-1.5 text-ink-muted hover:bg-elevated hover:text-[#EF4444]"
                      >
                        <Trash2 className="h-4 w-4" />
                      </button>
                    )}
                  </div>
                </div>

                <div className="relative aspect-[4/5] w-full bg-black">
                  <img
                    src={normalizeMediaUrl(post.mediaUrl) ?? post.mediaUrl}
                    alt={post.caption || post.workoutTitle || "Foto do treino"}
                    className="h-full w-full object-cover"
                    loading="lazy"
                  />
                </div>

                <div className="space-y-2.5 px-4 py-3">
                  {post.caption && (
                    <p className="text-sm leading-relaxed text-ink">
                      <strong className="mr-1.5">{post.authorName.split(" ")[0]}</strong>
                      {post.caption}
                    </p>
                  )}
                  <div className="flex items-center gap-2">
                    {EMOJI_UI.map((em) => {
                      const count = post.reactionCounts?.[em.key] ?? 0;
                      const active = post.myReaction === em.key;
                      return (
                        <button
                          key={em.key}
                          type="button"
                          onClick={() => void handleReact(post.id, em.key)}
                          className={`inline-flex items-center gap-1.5 rounded-full border px-3 py-1.5 text-xs font-bold transition-all active:scale-95 ${
                            active
                              ? "border-accent bg-accent-soft text-accent"
                              : "border-hairline bg-canvas text-ink-secondary hover:border-hairline-strong"
                          }`}
                        >
                          <span>{em.icon}</span>
                          {count > 0 && <span>{count}</span>}
                        </button>
                      );
                    })}
                  </div>
                </div>
              </article>
            ))
          ) : (
            <div className="rounded-3xl border border-hairline bg-surface px-5 py-10 text-center space-y-3">
              <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl bg-accent-soft text-accent">
                <ImagePlus className="h-6 w-6" />
              </div>
              <div className="space-y-1">
                <h2 className="text-base font-bold text-ink">
                  Feed exclusivo dos seus amigos
                </h2>
                <p className="text-xs leading-relaxed text-ink-muted">
                  Poste uma foto pós-treino para registrar presença no FITRAA e incentivar quem treina com você.
                </p>
              </div>
              <button
                type="button"
                onClick={() => {
                  setPostType("FEED");
                  setPostModalOpen(true);
                }}
                className="btn-primary min-h-[42px] rounded-2xl px-5 text-xs"
              >
                <Camera className="h-4 w-4" />
                <span>Publicar primeira foto</span>
              </button>
            </div>
          )}
        </section>
      )}

      {/* TAB 2: AMIGOS */}
      {tab === "FRIENDS" && (
        <section className="space-y-4">
          {/* My Friend Code Card */}
          {overview?.myFriendCode && (
            <div className="flex items-center justify-between gap-3 rounded-3xl border border-accent-border bg-accent-soft/40 px-4 py-3">
              <div className="min-w-0">
                <p className="text-[11px] font-semibold text-ink-secondary">
                  Seu código de amizade
                </p>
                <p className="mt-0.5 select-all font-mono text-base font-extrabold tracking-wider text-accent">
                  {overview.myFriendCode}
                </p>
              </div>
              <button
                type="button"
                onClick={() => void copyMyFriendCode()}
                className="btn-secondary min-h-[38px] shrink-0 rounded-2xl px-3.5 text-xs"
              >
                {copiedCode ? (
                  <>
                    <Check className="h-3.5 w-3.5 text-[#22C55E]" />
                    <span>Copiado</span>
                  </>
                ) : (
                  <>
                    <Copy className="h-3.5 w-3.5 text-accent" />
                    <span>Copiar</span>
                  </>
                )}
              </button>
            </div>
          )}

          {/* Search box (Name or Friend Code ONLY) */}
          <form onSubmit={handleSearch} className="space-y-2">
            <div className="flex gap-2">
              <div className="relative flex-1">
                <Search className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-ink-muted" />
                <input
                  type="text"
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  placeholder="Nome ou código (ex: FIT-A7K9M2)..."
                  className="editorial-input min-h-[44px] pl-10 text-xs"
                />
              </div>
              <button
                type="submit"
                disabled={searching || searchQuery.trim().length < 2}
                className="btn-primary min-h-[44px] rounded-2xl px-4 text-xs"
              >
                {searching ? "..." : "Buscar"}
              </button>
            </div>
            {/^(fit-?)?[a-z0-9]{6}$/i.test(searchQuery.trim()) && (
              <button
                type="button"
                disabled={busyId === "by-code"}
                onClick={() => void handleAddByCodeDirectly()}
                className="btn-secondary min-h-[38px] w-full rounded-2xl text-xs"
              >
                <UserPlus className="h-3.5 w-3.5 text-accent" />
                <span>
                  Adicionar direto pelo código {searchQuery.trim().toUpperCase()}
                </span>
              </button>
            )}
          </form>

          {/* Search results */}
          {searchResults.length > 0 && (
            <div className="rounded-3xl border border-hairline bg-surface p-3.5 space-y-2.5">
              <div className="flex items-center justify-between">
                <p className="text-xs font-bold text-ink-secondary">
                  Resultados da busca
                </p>
                <button
                  type="button"
                  onClick={() => setSearchResults([])}
                  className="text-xs font-semibold text-ink-muted hover:text-ink"
                >
                  Limpar
                </button>
              </div>
              {searchResults.map((u) => (
                <div
                  key={u.userId}
                  className="flex items-center justify-between gap-2.5 rounded-2xl border border-hairline bg-canvas px-3 py-2.5"
                >
                  <div className="flex min-w-0 items-center gap-2.5">
                    <AvatarCircle name={u.fullName} avatarUrl={u.avatarUrl} size="sm" />
                    <div className="min-w-0">
                      <p className="truncate text-sm font-bold text-ink">{u.fullName}</p>
                      <p className="truncate font-mono text-[11px] text-ink-muted">{u.friendCode}</p>
                    </div>
                  </div>
                  {u.relationshipStatus === "FRIENDS" ? (
                    <button
                      type="button"
                      onClick={() => void openFriendProfile(u.userId)}
                      className="inline-flex items-center gap-1 rounded-full bg-[#22C55E]/15 px-2.5 py-1 text-[11px] font-bold text-[#22C55E]"
                    >
                      <UserCheck className="h-3.5 w-3.5" />
                      Ver perfil
                    </button>
                  ) : u.relationshipStatus === "PENDING_SENT" ? (
                    <span className="rounded-full border border-hairline bg-elevated px-2.5 py-1 text-[11px] font-semibold text-ink-muted">
                      Enviado
                    </span>
                  ) : u.relationshipStatus === "PENDING_RECEIVED" && u.friendshipId ? (
                    <button
                      type="button"
                      disabled={busyId === u.friendshipId}
                      onClick={() => void handleRespondFriend(u.friendshipId!, true)}
                      className="btn-primary min-h-[34px] rounded-xl px-3 text-xs"
                    >
                      Aceitar
                    </button>
                  ) : (
                    <button
                      type="button"
                      disabled={busyId === u.userId}
                      onClick={() => void handleSendFriendRequest(u.userId)}
                      className="btn-primary min-h-[34px] rounded-xl px-3 text-xs"
                    >
                      <UserPlus className="h-3.5 w-3.5" />
                      <span>Adicionar</span>
                    </button>
                  )}
                </div>
              ))}
            </div>
          )}

          {/* Incoming requests */}
          {overview && overview.incomingRequests.length > 0 && (
            <div className="rounded-3xl border border-accent-border bg-accent-soft/40 p-3.5 space-y-2.5">
              <p className="text-xs font-bold text-accent">
                Convites recebidos ({overview.incomingRequests.length})
              </p>
              {overview.incomingRequests.map((req) => (
                <div
                  key={req.friendshipId}
                  className="flex items-center justify-between gap-2 rounded-2xl border border-hairline bg-surface px-3 py-2.5"
                >
                  <div className="flex min-w-0 items-center gap-2.5">
                    <AvatarCircle name={req.fullName} avatarUrl={req.avatarUrl} size="sm" />
                    <p className="truncate text-sm font-bold text-ink">{req.fullName}</p>
                  </div>
                  <div className="flex items-center gap-1.5">
                    <button
                      type="button"
                      disabled={busyId === req.friendshipId}
                      onClick={() => void handleRespondFriend(req.friendshipId, false)}
                      className="btn-secondary min-h-[34px] rounded-xl px-2.5 text-xs"
                    >
                      Recusar
                    </button>
                    <button
                      type="button"
                      disabled={busyId === req.friendshipId}
                      onClick={() => void handleRespondFriend(req.friendshipId, true)}
                      className="btn-primary min-h-[34px] rounded-xl px-3 text-xs"
                    >
                      Aceitar
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}

          {/* Outgoing sent requests */}
          {overview && overview.outgoingRequests.length > 0 && (
            <div className="rounded-3xl border border-hairline bg-surface p-3.5 space-y-2">
              <p className="text-xs font-bold text-ink-secondary">
                Convites enviados ({overview.outgoingRequests.length})
              </p>
              {overview.outgoingRequests.map((req) => (
                <div
                  key={req.friendshipId}
                  className="flex items-center justify-between gap-2 rounded-2xl border border-hairline bg-canvas px-3 py-2"
                >
                  <div className="flex min-w-0 items-center gap-2.5">
                    <AvatarCircle name={req.fullName} avatarUrl={req.avatarUrl} size="sm" />
                    <div className="min-w-0">
                      <p className="truncate text-xs font-bold text-ink">{req.fullName}</p>
                      <p className="text-[10px] text-ink-muted">Aguardando resposta</p>
                    </div>
                  </div>
                  <button
                    type="button"
                    disabled={busyId === req.friendshipId}
                    onClick={() => void handleCancelOutgoing(req.friendshipId)}
                    className="btn-secondary min-h-[32px] rounded-xl px-2.5 text-[11px]"
                  >
                    Cancelar
                  </button>
                </div>
              ))}
            </div>
          )}

          {/* Friends list */}
          <div className="space-y-2.5">
            {overview && overview.friends.length > 0 ? (
              overview.friends.map((friend) => (
                <div
                  key={friend.friendshipId}
                  className="rounded-3xl border border-hairline bg-surface p-3.5 space-y-3"
                >
                  <div className="flex items-center justify-between gap-2.5">
                    <button
                      type="button"
                      onClick={() => void openFriendProfile(friend.userId)}
                      className="flex min-w-0 flex-1 items-center gap-3 text-left"
                    >
                      <AvatarCircle
                        name={friend.fullName}
                        avatarUrl={friend.avatarUrl}
                        size="md"
                        ring={friend.trainedToday}
                      />
                      <div className="min-w-0">
                        <div className="flex items-center gap-1.5">
                          <p className="truncate text-sm font-bold text-ink">
                            {friend.fullName}
                          </p>
                          {friend.trainedToday && (
                            <span className="inline-flex items-center gap-0.5 rounded-full bg-[#22C55E]/15 px-2 py-0.5 text-[10px] font-bold text-[#22C55E]">
                              <Check className="h-3 w-3" />
                              Hoje
                            </span>
                          )}
                        </div>
                        <div className="mt-1 flex flex-wrap items-center gap-2 text-[11px] text-ink-muted">
                          <span className="inline-flex items-center gap-1 font-semibold text-ink-secondary">
                            <Flame className="h-3 w-3 text-[#F97316]" />
                            {friend.streakDays}d sequência
                          </span>
                          <span className="inline-flex items-center gap-1 rounded-full bg-accent-soft px-2 py-0.5 font-bold text-accent">
                            <Handshake className="h-3 w-3" />
                            {friend.sharedStreakDays}d juntos
                          </span>
                        </div>
                      </div>
                    </button>

                    <button
                      type="button"
                      onClick={() => setConfirmRemove(friend)}
                      aria-label="Remover amigo"
                      className="rounded-full p-2 text-ink-muted hover:bg-elevated hover:text-[#EF4444]"
                    >
                      <UserMinus className="h-4 w-4" />
                    </button>
                  </div>

                  <div className="grid grid-cols-2 gap-2">
                    <button
                      type="button"
                      onClick={() => void openFriendProfile(friend.userId)}
                      className="btn-secondary min-h-[38px] rounded-2xl text-xs"
                    >
                      <span>Ver perfil</span>
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        setInviteTarget(friend);
                        setInviteMode("SENDER_WORKOUT");
                        setInviteNote("");
                      }}
                      className="btn-secondary min-h-[38px] rounded-2xl text-xs"
                    >
                      <Dumbbell className="h-3.5 w-3.5 text-accent" />
                      <span>Treinar junto</span>
                    </button>
                  </div>
                </div>
              ))
            ) : (
              <div className="rounded-3xl border border-hairline bg-surface px-5 py-10 text-center space-y-2">
                <Users className="mx-auto h-9 w-9 text-ink-muted" />
                <p className="text-sm font-bold text-ink">Nenhum amigo adicionado ainda</p>
                <p className="text-xs text-ink-muted">
                  Busque seus amigos pelo nome ou código de amizade acima para ver o perfil deles, comparar sequências, treinar juntos e disputar evolução!
                </p>
              </div>
            )}
          </div>
        </section>
      )}

      {/* TAB 3: TREINAR JUNTOS */}
      {tab === "JOINT" && (
        <section className="space-y-3">
          {overview && overview.friends.length > 0 && (
            <div className="rounded-3xl border border-hairline bg-surface p-4 space-y-2.5">
              <p className="text-xs font-bold text-ink">Chamar amigo para treinar hoje</p>
              <div className="no-scrollbar flex gap-2 overflow-x-auto pb-1">
                {overview.friends.map((f) => (
                  <button
                    key={f.userId}
                    type="button"
                    onClick={() => {
                      setInviteTarget(f);
                      setInviteMode("SENDER_WORKOUT");
                      setInviteNote("");
                    }}
                    className="flex shrink-0 items-center gap-2 rounded-2xl border border-hairline bg-canvas px-3 py-2 text-xs font-bold text-ink hover:border-accent"
                  >
                    <AvatarCircle name={f.fullName} avatarUrl={f.avatarUrl} size="sm" />
                    <span>{f.fullName.split(" ")[0]}</span>
                  </button>
                ))}
              </div>
            </div>
          )}

          {overview && overview.jointInvites.length > 0 ? (
            overview.jointInvites.map((inv) => {
              const partnerName = inv.incoming ? inv.senderName : inv.receiverName;
              const partnerAvatar = inv.incoming ? inv.senderAvatarUrl : inv.receiverAvatarUrl;
              const modeMeta = MODE_LABELS[inv.mode] ?? MODE_LABELS.SENDER_WORKOUT;

              return (
                <div
                  key={inv.id}
                  className="rounded-3xl border border-hairline bg-surface p-4 space-y-3"
                >
                  <div className="flex items-start justify-between gap-2">
                    <div className="flex min-w-0 items-center gap-2.5">
                      <AvatarCircle name={partnerName} avatarUrl={partnerAvatar} size="md" />
                      <div className="min-w-0">
                        <p className="truncate text-sm font-bold text-ink">
                          {inv.incoming
                            ? `${partnerName} te chamou`
                            : `Convite para ${partnerName}`}
                        </p>
                        <p className="truncate text-xs text-ink-secondary">
                          {inv.workoutTitle || "Treino em Dupla"}
                        </p>
                      </div>
                    </div>

                    <span
                      className={`shrink-0 rounded-full px-2.5 py-1 text-[10px] font-bold ${
                        inv.status === "ACCEPTED" || inv.status === "COMPLETED"
                          ? "bg-[#22C55E]/15 text-[#22C55E]"
                          : inv.status === "DECLINED"
                            ? "bg-elevated text-ink-muted"
                            : "bg-accent-soft text-accent"
                      }`}
                    >
                      {inv.status === "PENDING"
                        ? "Aguardando"
                        : inv.status === "ACCEPTED"
                          ? "Confirmado"
                          : inv.status === "COMPLETED"
                            ? "Concluído ✓"
                            : "Recusado"}
                    </span>
                  </div>

                  <div className="rounded-2xl bg-canvas px-3 py-2 text-xs text-ink-secondary">
                    <span className="font-bold text-ink">Modo:</span> {modeMeta.title}
                    {inv.note && <p className="mt-1 text-ink-muted">&ldquo;{inv.note}&rdquo;</p>}
                  </div>

                  {inv.incoming && inv.status === "PENDING" && (
                    <div className="grid grid-cols-2 gap-2">
                      <button
                        type="button"
                        disabled={busyId === inv.id}
                        onClick={() => void handleRespondJointInvite(inv, false)}
                        className="btn-secondary min-h-[40px] rounded-2xl text-xs"
                      >
                        Recusar
                      </button>
                      <button
                        type="button"
                        disabled={busyId === inv.id}
                        onClick={() => void handleRespondJointInvite(inv, true)}
                        className="btn-primary min-h-[40px] rounded-2xl text-xs"
                      >
                        <Check className="h-4 w-4" />
                        <span>Confirmar treino</span>
                      </button>
                    </div>
                  )}

                  {inv.status === "ACCEPTED" && (
                    <button
                      type="button"
                      onClick={() => router.push("/today")}
                      className="btn-primary min-h-[40px] w-full rounded-2xl text-xs"
                    >
                      <Dumbbell className="h-4 w-4" />
                      <span>Ir para o treino de hoje</span>
                    </button>
                  )}
                </div>
              );
            })
          ) : (
            <div className="rounded-3xl border border-hairline bg-surface px-5 py-10 text-center space-y-2">
              <Handshake className="mx-auto h-9 w-9 text-ink-muted" />
              <p className="text-sm font-bold text-ink">Treine junto com seus amigos</p>
              <p className="text-xs text-ink-muted">
                Convide um amigo escolhendo seu treino, o treino dele ou um treino misto. Assim que ele confirmar, o treino já fica sincronizado na aba Hoje!
              </p>
            </div>
          )}
        </section>
      )}

      {/* TAB 4: DISPUTA DE EVOLUÇÃO */}
      {tab === "DUELS" && (
        <section className="space-y-4">
          {/* 28-day Leaderboard */}
          <div className="rounded-3xl border border-hairline bg-surface p-4 space-y-3">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2">
                <Trophy className="h-4 w-4 text-[#F59E0B]" />
                <h2 className="text-sm font-bold text-ink">
                  Ranking de Evolução (28 dias)
                </h2>
              </div>
              <span className="text-[11px] font-semibold text-ink-muted">
                Peso × Reps
              </span>
            </div>

            <div className="space-y-2">
              {overview?.leaderboard.map((entry) => (
                <button
                  key={entry.userId}
                  type="button"
                  onClick={() => void openFriendProfile(entry.userId)}
                  className={`flex w-full items-center justify-between gap-2.5 rounded-2xl border px-3 py-2.5 text-left transition-colors ${
                    entry.isMe
                      ? "border-accent/50 bg-accent-soft/40"
                      : "border-hairline bg-canvas hover:border-hairline-strong"
                  }`}
                >
                  <div className="flex min-w-0 items-center gap-2.5">
                    <span className="w-6 text-center text-sm font-extrabold">
                      {entry.rank === 1
                        ? "🥇"
                        : entry.rank === 2
                          ? "🥈"
                          : entry.rank === 3
                            ? "🥉"
                            : `#${entry.rank}`}
                    </span>
                    <AvatarCircle
                      name={entry.fullName}
                      avatarUrl={entry.avatarUrl}
                      size="sm"
                    />
                    <div className="min-w-0">
                      <p className="truncate text-xs font-bold text-ink">
                        {entry.fullName} {entry.isMe ? "(Você)" : ""}
                      </p>
                      <p className="text-[11px] text-ink-muted">
                        {entry.completedWorkouts28d} treinos · {entry.completedSets28d} séries · 🔥 {entry.streakDays}d
                      </p>
                    </div>
                  </div>
                  <div className="shrink-0 text-right">
                    <p className="font-mono text-xs font-extrabold text-ink">
                      {Math.round(entry.totalVolumeKg).toLocaleString("pt-BR")} kg
                    </p>
                    {entry.bestLoadKg > 0 && (
                      <p className="font-mono text-[10px] text-ink-muted">
                        pico {entry.bestLoadKg} kg
                      </p>
                    )}
                  </div>
                </button>
              ))}
            </div>
          </div>

          {/* Exercise-by-Exercise Duels */}
          <div className="space-y-2.5">
            <div className="flex items-center gap-2 px-1">
              <Sparkles className="h-4 w-4 text-accent" />
              <h2 className="text-sm font-bold text-ink">
                Duelo por Exercício (Carga + Reps)
              </h2>
            </div>

            {overview && overview.exerciseDuels.length > 0 ? (
              overview.exerciseDuels.map((duel) => (
                <div
                  key={duel.exerciseId}
                  className="rounded-3xl border border-hairline bg-surface p-4 space-y-2.5"
                >
                  <div className="flex items-center justify-between gap-2">
                    <h3 className="truncate text-sm font-bold text-ink">
                      {duel.exerciseName}
                    </h3>
                    <span className="shrink-0 rounded-full bg-canvas px-2 py-0.5 text-[10px] font-semibold uppercase text-ink-muted">
                      1RM estimado
                    </span>
                  </div>

                  <div className="space-y-1.5">
                    {duel.participants.map((p, idx) => (
                      <div
                        key={p.userId}
                        className="flex items-center justify-between gap-2 rounded-2xl bg-canvas px-3 py-2"
                      >
                        <div className="flex min-w-0 items-center gap-2">
                          {idx === 0 ? (
                            <Crown className="h-4 w-4 shrink-0 text-[#F59E0B]" />
                          ) : (
                            <span className="w-4 text-center font-mono text-[11px] font-bold text-ink-muted">
                              {idx + 1}
                            </span>
                          )}
                          <AvatarCircle name={p.fullName} avatarUrl={p.avatarUrl} size="sm" />
                          <span className="truncate text-xs font-bold text-ink">
                            {p.fullName.split(" ")[0]} {p.isMe ? "(Você)" : ""}
                          </span>
                        </div>
                        <div className="shrink-0 text-right font-mono">
                          <span className="text-xs font-extrabold text-ink">
                            {p.bestWeightKg} kg × {p.repsAtBest}
                          </span>
                          <span className="ml-2 rounded-md bg-accent-soft px-1.5 py-0.5 text-[10px] font-bold text-accent">
                            {p.estimated1RmKg} kg
                          </span>
                        </div>
                      </div>
                    ))}
                  </div>
                </div>
              ))
            ) : (
              <div className="rounded-3xl border border-hairline bg-surface px-5 py-8 text-center text-xs text-ink-muted">
                Registre suas séries com carga nos treinos — assim que você e seus amigos treinarem os mesmos exercícios, os duelos aparecem aqui!
              </div>
            )}
          </div>
        </section>
      )}

      {/* MODAL: Postar Foto / Storie */}
      {postModalOpen && (
        <ModalPortal>
          <div
            className="fixed inset-0 z-50 flex items-end justify-center bg-black/75 backdrop-blur-sm sm:items-center sm:p-4"
            onClick={() => !uploadingPost && setPostModalOpen(false)}
          >
            <form
              onSubmit={handleCreatePost}
              onClick={(e) => e.stopPropagation()}
              className="animate-sheet-up sm:animate-modal-in w-full max-w-md overflow-hidden rounded-t-[28px] border border-hairline-strong bg-surface shadow-2xl sm:rounded-3xl"
            >
              <div className="flex justify-center pt-2.5 pb-1 sm:hidden">
                <div className="h-1 w-10 rounded-full bg-hairline-strong" />
              </div>
              <div className="flex items-center justify-between border-b border-hairline px-5 py-3.5">
                <h3 className="text-base font-bold text-ink">Postar foto do treino</h3>
                <button
                  type="button"
                  disabled={uploadingPost}
                  onClick={() => setPostModalOpen(false)}
                  className="rounded-full p-1 text-ink-muted hover:bg-elevated hover:text-ink"
                >
                  <X className="h-4 w-4" />
                </button>
              </div>

              <div className="space-y-3.5 p-5">
                <div className="grid grid-cols-2 gap-2 rounded-2xl bg-canvas p-1">
                  {(
                    [
                      { id: "STORY" as WorkoutPostType, label: "Storie (24h)" },
                      { id: "FEED" as WorkoutPostType, label: "Feed dos amigos" },
                    ] as const
                  ).map((opt) => (
                    <button
                      key={opt.id}
                      type="button"
                      onClick={() => setPostType(opt.id)}
                      className={`min-h-[36px] rounded-xl text-xs font-bold ${
                        postType === opt.id
                          ? "bg-accent text-accent-fg"
                          : "text-ink-secondary"
                      }`}
                    >
                      {opt.label}
                    </button>
                  ))}
                </div>

                <input
                  ref={fileInputRef}
                  type="file"
                  accept="image/*"
                  className="hidden"
                  onChange={(e) => setPostFile(e.target.files?.[0] ?? null)}
                />
                <input
                  ref={cameraInputRef}
                  type="file"
                  accept="image/*"
                  capture="environment"
                  className="hidden"
                  onChange={(e) => setPostFile(e.target.files?.[0] ?? null)}
                />

                {postPreviewUrl ? (
                  <div className="relative overflow-hidden rounded-2xl border border-hairline bg-black">
                    <img
                      src={postPreviewUrl}
                      alt="Prévia da foto"
                      className="max-h-64 w-full object-cover"
                    />
                    <button
                      type="button"
                      onClick={() => fileInputRef.current?.click()}
                      className="absolute bottom-2.5 right-2.5 rounded-full bg-black/75 px-3 py-1.5 text-xs font-bold text-white backdrop-blur"
                    >
                      Trocar foto
                    </button>
                  </div>
                ) : (
                  <div className="grid grid-cols-2 gap-2.5">
                    <button
                      type="button"
                      onClick={() => cameraInputRef.current?.click()}
                      className="flex h-36 flex-col items-center justify-center gap-2 rounded-2xl border-2 border-dashed border-accent/50 bg-accent-soft/30 text-accent hover:border-accent"
                    >
                      <Camera className="h-7 w-7" />
                      <span className="text-xs font-bold">Tirar foto</span>
                    </button>
                    <button
                      type="button"
                      onClick={() => fileInputRef.current?.click()}
                      className="flex h-36 flex-col items-center justify-center gap-2 rounded-2xl border-2 border-dashed border-hairline-strong bg-canvas text-ink-secondary hover:border-accent hover:text-accent"
                    >
                      <ImagePlus className="h-7 w-7" />
                      <span className="text-xs font-bold">Da galeria</span>
                    </button>
                  </div>
                )}

                <input
                  type="text"
                  maxLength={280}
                  value={postCaption}
                  onChange={(e) => setPostCaption(e.target.value)}
                  placeholder="Legenda opcional (ex: Treino pago hoje! 💪)"
                  className="editorial-input text-xs"
                />

                <p className="text-[11px] text-ink-muted">
                  Visível somente no FITRAA para você e seus amigos confirmados. Metadados GPS/EXIF são removidos automaticamente.
                </p>

                <button
                  type="submit"
                  disabled={!postFile || uploadingPost}
                  className="btn-primary min-h-[46px] w-full rounded-2xl text-xs"
                >
                  {uploadingPost ? "Publicando..." : "Publicar agora"}
                </button>
              </div>
            </form>
          </div>
        </ModalPortal>
      )}

      {/* MODAL: Convidar para Treinar Juntos */}
      {inviteTarget && (
        <ModalPortal>
          <div
            className="fixed inset-0 z-50 flex items-end justify-center bg-black/75 backdrop-blur-sm sm:items-center sm:p-4"
            onClick={() => !sendingInvite && setInviteTarget(null)}
          >
            <form
              onSubmit={handleSendJointInvite}
              onClick={(e) => e.stopPropagation()}
              className="animate-sheet-up sm:animate-modal-in w-full max-w-md overflow-hidden rounded-t-[28px] border border-hairline-strong bg-surface shadow-2xl sm:rounded-3xl"
            >
              <div className="flex justify-center pt-2.5 pb-1 sm:hidden">
                <div className="h-1 w-10 rounded-full bg-hairline-strong" />
              </div>
              <div className="flex items-center justify-between border-b border-hairline px-5 py-3.5">
                <h3 className="text-base font-bold text-ink">
                  Treinar com {inviteTarget.fullName.split(" ")[0]}
                </h3>
                <button
                  type="button"
                  onClick={() => setInviteTarget(null)}
                  className="rounded-full p-1 text-ink-muted hover:bg-elevated hover:text-ink"
                >
                  <X className="h-4 w-4" />
                </button>
              </div>

              <div className="space-y-3 p-5">
                <p className="text-xs text-ink-secondary">
                  Escolha qual treino vocês farão juntos hoje. Seu amigo precisará confirmar no app:
                </p>

                <div className="space-y-2">
                  {(["SENDER_WORKOUT", "RECEIVER_WORKOUT", "HYBRID"] as JointWorkoutMode[]).map(
                    (mode) => (
                      <button
                        key={mode}
                        type="button"
                        onClick={() => setInviteMode(mode)}
                        className={`flex w-full items-start justify-between gap-3 rounded-2xl border p-3.5 text-left transition-colors ${
                          inviteMode === mode
                            ? "border-accent bg-accent-soft"
                            : "border-hairline bg-canvas hover:border-hairline-strong"
                        }`}
                      >
                        <div>
                          <p className="text-xs font-bold text-ink">
                            {MODE_LABELS[mode].title}
                          </p>
                          <p className="mt-0.5 text-[11px] text-ink-muted">
                            {MODE_LABELS[mode].desc}
                          </p>
                        </div>
                        {inviteMode === mode && (
                          <Check className="h-4 w-4 shrink-0 text-accent" />
                        )}
                      </button>
                    )
                  )}
                </div>

                <input
                  type="text"
                  maxLength={240}
                  value={inviteNote}
                  onChange={(e) => setInviteNote(e.target.value)}
                  placeholder="Recado opcional (ex: Bora às 19h na academia?)"
                  className="editorial-input text-xs"
                />

                <button
                  type="submit"
                  disabled={sendingInvite}
                  className="btn-primary min-h-[46px] w-full rounded-2xl text-xs"
                >
                  {sendingInvite ? "Enviando..." : "Enviar convite de treino"}
                </button>
              </div>
            </form>
          </div>
        </ModalPortal>
      )}

      {/* MODAL: Story Viewer */}
      {activeStory && (
        <ModalPortal>
          <div
            className="fixed inset-0 z-[70] flex items-center justify-center bg-black/95 p-3"
            onClick={() => setActiveStory(null)}
          >
            <div
              className="relative flex max-h-[92dvh] w-full max-w-sm flex-col overflow-hidden rounded-3xl bg-zinc-950 shadow-2xl"
              onClick={(e) => e.stopPropagation()}
            >
              <div className="flex items-center justify-between gap-2 bg-gradient-to-b from-black/80 to-transparent px-4 py-3 text-white">
                <div className="flex min-w-0 items-center gap-2.5">
                  <AvatarCircle
                    name={activeStory.authorName}
                    avatarUrl={activeStory.authorAvatarUrl}
                    size="sm"
                  />
                  <div className="min-w-0">
                    <p className="truncate text-xs font-bold">{activeStory.authorName}</p>
                    <p className="truncate text-[10px] text-white/70">
                      {activeStory.workoutTitle || "Treino do Dia"} · 🔥 {activeStory.streakDays}d · {formatRelativeTime(activeStory.createdAt)}
                    </p>
                  </div>
                </div>
                <div className="flex items-center gap-1">
                  {activeStory.isMine && (
                    <button
                      type="button"
                      onClick={() => void handleDeletePost(activeStory.id)}
                      className="rounded-full p-2 text-white/80 hover:bg-white/10 hover:text-red-400"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  )}
                  <button
                    type="button"
                    onClick={() => setActiveStory(null)}
                    className="rounded-full p-2 text-white/80 hover:bg-white/10"
                  >
                    <X className="h-5 w-5" />
                  </button>
                </div>
              </div>

              <div className="relative flex-1 overflow-hidden bg-black">
                <img
                  src={normalizeMediaUrl(activeStory.mediaUrl) ?? activeStory.mediaUrl}
                  alt={activeStory.caption || "Storie do treino"}
                  className="max-h-[65dvh] w-full object-contain"
                />
                {overview && overview.stories.length > 1 && (() => {
                  const idx = overview.stories.findIndex((s) => s.id === activeStory.id);
                  if (idx === -1) return null;
                  return (
                    <>
                      {idx > 0 && (
                        <button
                          type="button"
                          onClick={() => setActiveStory(overview.stories[idx - 1])}
                          aria-label="Storie anterior"
                          className="absolute left-2 top-1/2 -translate-y-1/2 flex h-9 w-9 items-center justify-center rounded-full bg-black/60 text-white"
                        >
                          <ChevronLeft className="h-5 w-5" />
                        </button>
                      )}
                      {idx < overview.stories.length - 1 && (
                        <button
                          type="button"
                          onClick={() => setActiveStory(overview.stories[idx + 1])}
                          aria-label="Próximo storie"
                          className="absolute right-2 top-1/2 -translate-y-1/2 flex h-9 w-9 items-center justify-center rounded-full bg-black/60 text-white"
                        >
                          <ChevronRight className="h-5 w-5" />
                        </button>
                      )}
                    </>
                  );
                })()}
              </div>

              <div className="space-y-2.5 bg-zinc-950 px-4 py-3.5 text-white">
                {activeStory.caption && (
                  <p className="text-xs leading-relaxed text-white/90">
                    {activeStory.caption}
                  </p>
                )}
                <div className="flex items-center justify-center gap-2">
                  {EMOJI_UI.map((em) => {
                    const count = activeStory.reactionCounts?.[em.key] ?? 0;
                    const active = activeStory.myReaction === em.key;
                    return (
                      <button
                        key={em.key}
                        type="button"
                        onClick={() => void handleReact(activeStory.id, em.key)}
                        className={`inline-flex items-center gap-1.5 rounded-full border px-3.5 py-1.5 text-xs font-bold transition-transform active:scale-95 ${
                          active
                            ? "border-accent bg-accent text-white"
                            : "border-white/20 bg-white/10 text-white"
                        }`}
                      >
                        <span>{em.icon}</span>
                        {count > 0 && <span>{count}</span>}
                      </button>
                    );
                  })}
                </div>
              </div>
            </div>
          </div>
        </ModalPortal>
      )}

      {/* MODAL: Perfil do Amigo */}
      {profileModalOpen && (
        <ModalPortal>
          <div
            className="fixed inset-0 z-50 flex items-end justify-center bg-black/75 backdrop-blur-sm sm:items-center sm:p-4"
            onClick={() => setProfileModalOpen(false)}
          >
            <div
              onClick={(e) => e.stopPropagation()}
              className="animate-sheet-up sm:animate-modal-in flex max-h-[90dvh] w-full max-w-md flex-col overflow-hidden rounded-t-[28px] border border-hairline-strong bg-surface shadow-2xl sm:rounded-3xl"
            >
              <div className="flex justify-center pt-2.5 pb-1 sm:hidden">
                <div className="h-1 w-10 rounded-full bg-hairline-strong" />
              </div>

              <div className="flex items-center justify-between border-b border-hairline px-5 py-3.5">
                <h3 className="text-base font-bold text-ink">Perfil do atleta</h3>
                <button
                  type="button"
                  onClick={() => setProfileModalOpen(false)}
                  className="rounded-full p-1 text-ink-muted hover:bg-elevated hover:text-ink"
                >
                  <X className="h-4 w-4" />
                </button>
              </div>

              <div className="flex-1 space-y-4 overflow-y-auto p-5">
                {loadingProfile || !friendProfile ? (
                  <div className="flex flex-col items-center gap-3 py-12 text-center">
                    <div className="h-6 w-6 animate-spin rounded-full border-2 border-hairline border-t-accent" />
                    <p className="text-xs text-ink-muted">Carregando perfil...</p>
                  </div>
                ) : (
                  <>
                    {/* Header identity */}
                    <div className="flex items-center gap-3.5">
                      <AvatarCircle
                        name={friendProfile.fullName}
                        avatarUrl={friendProfile.avatarUrl}
                        size="lg"
                        ring={friendProfile.trainedToday}
                      />
                      <div className="min-w-0 flex-1">
                        <div className="flex items-center gap-2">
                          <h4 className="truncate text-lg font-extrabold text-ink">
                            {friendProfile.fullName}
                          </h4>
                          {friendProfile.trainedToday && (
                            <span className="shrink-0 rounded-full bg-[#22C55E]/15 px-2 py-0.5 text-[10px] font-bold text-[#22C55E]">
                              Treinou hoje ✓
                            </span>
                          )}
                        </div>
                        <p className="font-mono text-xs font-bold text-accent">
                          {friendProfile.friendCode}
                        </p>
                        <p className="mt-0.5 text-[11px] text-ink-muted">
                          No FITRAA desde{" "}
                          {new Date(friendProfile.memberSince).toLocaleDateString("pt-BR", {
                            month: "short",
                            year: "numeric",
                          })}
                        </p>
                      </div>
                    </div>

                    {/* Active routine pill */}
                    {friendProfile.activeSplitName && (
                      <div className="rounded-2xl border border-hairline bg-canvas px-3.5 py-2.5">
                        <p className="text-[10px] font-bold uppercase tracking-wider text-ink-muted">
                          Rotina atual
                        </p>
                        <p className="mt-0.5 text-sm font-bold text-ink">
                          {friendProfile.activeSplitName}
                          {friendProfile.daysPerWeek ? ` · ${friendProfile.daysPerWeek}x/sem` : ""}
                        </p>
                      </div>
                    )}

                    {/* 4 KPI tiles */}
                    <div className="grid grid-cols-2 gap-2.5">
                      <div className="rounded-2xl border border-hairline bg-canvas p-3">
                        <p className="text-[11px] text-ink-muted">Sequência atual</p>
                        <p className="mt-0.5 text-lg font-extrabold text-ink">
                          🔥 {friendProfile.streakDays}d
                        </p>
                        <p className="text-[10px] text-ink-muted">
                          recorde {friendProfile.longestStreakDays}d
                        </p>
                      </div>
                      <div className="rounded-2xl border border-hairline bg-canvas p-3">
                        <p className="text-[11px] text-ink-muted">Sequência juntos</p>
                        <p className="mt-0.5 text-lg font-extrabold text-accent">
                          🤝 {friendProfile.sharedStreakDays}d
                        </p>
                        <p className="text-[10px] text-ink-muted">
                          {friendProfile.totalWorkoutsCompleted} treinos totais
                        </p>
                      </div>
                      <div className="rounded-2xl border border-hairline bg-canvas p-3">
                        <p className="text-[11px] text-ink-muted">Últimos 28 dias</p>
                        <p className="mt-0.5 text-lg font-extrabold text-ink">
                          {friendProfile.completedWorkouts28d} treinos
                        </p>
                        <p className="text-[10px] text-ink-muted">
                          {friendProfile.totalSets28d} séries
                        </p>
                      </div>
                      <div className="rounded-2xl border border-hairline bg-canvas p-3">
                        <p className="text-[11px] text-ink-muted">Volume 28d</p>
                        <p className="mt-0.5 font-mono text-base font-extrabold text-ink">
                          {Math.round(friendProfile.totalVolume28dKg).toLocaleString("pt-BR")} kg
                        </p>
                        <p className="text-[10px] text-ink-muted">carga × reps</p>
                      </div>
                    </div>

                    {/* Top exercises */}
                    {friendProfile.topExercises.length > 0 && (
                      <div className="space-y-2">
                        <p className="text-xs font-bold text-ink">Melhores marcas</p>
                        <div className="space-y-1.5">
                          {friendProfile.topExercises.map((ex) => (
                            <div
                              key={ex.exerciseId}
                              className="flex items-center justify-between gap-2 rounded-2xl bg-canvas px-3 py-2 text-xs"
                            >
                              <span className="truncate font-semibold text-ink">
                                {ex.exerciseName}
                              </span>
                              <span className="shrink-0 font-mono font-bold text-accent">
                                {ex.bestWeightKg} kg × {ex.repsAtBest}
                              </span>
                            </div>
                          ))}
                        </div>
                      </div>
                    )}

                    {/* Recent workout photos */}
                    {friendProfile.recentPosts.length > 0 && (
                      <div className="space-y-2">
                        <p className="text-xs font-bold text-ink">Fotos de treino</p>
                        <div className="grid grid-cols-3 gap-1.5">
                          {friendProfile.recentPosts.slice(0, 6).map((p) => (
                            <button
                              key={p.id}
                              type="button"
                              onClick={() => {
                                setProfileModalOpen(false);
                                setActiveStory(p);
                              }}
                              className="aspect-square overflow-hidden rounded-xl bg-black"
                            >
                              <img
                                src={normalizeMediaUrl(p.mediaUrl) ?? p.mediaUrl}
                                alt={p.workoutTitle || "Foto"}
                                className="h-full w-full object-cover"
                              />
                            </button>
                          ))}
                        </div>
                      </div>
                    )}

                    {/* Quick invite CTA if it's a friend */}
                    {overview?.friends.find((f) => f.userId === friendProfile.userId) && (
                      <button
                        type="button"
                        onClick={() => {
                          const matched = overview.friends.find(
                            (f) => f.userId === friendProfile.userId
                          );
                          if (matched) {
                            setProfileModalOpen(false);
                            setInviteTarget(matched);
                            setInviteMode("SENDER_WORKOUT");
                            setInviteNote("");
                          }
                        }}
                        className="btn-primary min-h-[44px] w-full rounded-2xl text-xs"
                      >
                        <Dumbbell className="h-4 w-4" />
                        <span>Convidar para treinar hoje</span>
                      </button>
                    )}
                  </>
                )}
              </div>
            </div>
          </div>
        </ModalPortal>
      )}

      {/* MODAL: Confirmar Remover Amigo (Zero browser confirm) */}
      {confirmRemove && (
        <ModalPortal>
          <div
            className="fixed inset-0 z-50 flex items-end justify-center bg-black/75 backdrop-blur-sm sm:items-center sm:p-4"
            onClick={() => setConfirmRemove(null)}
          >
            <div
              onClick={(e) => e.stopPropagation()}
              className="animate-sheet-up sm:animate-modal-in w-full max-w-sm rounded-t-[28px] border border-hairline-strong bg-surface p-5 shadow-2xl sm:rounded-3xl space-y-4"
            >
              <div className="space-y-1">
                <h3 className="text-base font-bold text-ink">Remover amigo?</h3>
                <p className="text-xs text-ink-secondary">
                  Você e <strong>{confirmRemove.fullName}</strong> deixarão de ver os stories, ranking e sequência em conjunto.
                </p>
              </div>
              <div className="grid grid-cols-2 gap-2">
                <button
                  type="button"
                  onClick={() => setConfirmRemove(null)}
                  className="btn-secondary min-h-[42px] rounded-2xl text-xs"
                >
                  Cancelar
                </button>
                <button
                  type="button"
                  disabled={busyId === confirmRemove.friendshipId}
                  onClick={() => void handleConfirmRemoveFriend()}
                  className="min-h-[42px] rounded-2xl bg-[#EF4444] text-xs font-bold text-white"
                >
                  Remover
                </button>
              </div>
            </div>
          </div>
        </ModalPortal>
      )}
    </div>
  );
}

export default function FriendsPage() {
  return (
    <Suspense
      fallback={
        <div className="flex flex-col items-center gap-3 py-16 text-center">
          <div className="h-6 w-6 animate-spin rounded-full border-2 border-hairline border-t-accent" />
          <p className="text-xs text-ink-muted">Carregando comunidade...</p>
        </div>
      }
    >
      <FriendsContent />
    </Suspense>
  );
}
