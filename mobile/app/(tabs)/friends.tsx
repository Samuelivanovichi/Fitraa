import React, { useCallback, useEffect, useMemo, useRef, useState } from "react";
import {
  ActivityIndicator,
  Animated,
  Easing,
  KeyboardAvoidingView,
  Modal,
  Platform,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Switch,
  Text,
  TextInput,
  View,
} from "react-native";
import { SafeAreaView, useSafeAreaInsets } from "react-native-safe-area-context";
import { useFocusEffect, useRouter } from "expo-router";
import { Image } from "expo-image";
import { LinearGradient } from "expo-linear-gradient";
import AsyncStorage from "@react-native-async-storage/async-storage";
import * as Clipboard from "expo-clipboard";
import * as ImagePicker from "expo-image-picker";
import * as ImageManipulator from "expo-image-manipulator";
import { CameraView, useCameraPermissions } from "expo-camera";
import {
  Award,
  Camera,
  Check,
  Copy,
  Dumbbell,
  Flag,
  Flame,
  Heart,
  Image as ImageIcon,
  MessageCircle,
  Plus,
  QrCode,
  Search,
  Send,
  Swords,
  Trash2,
  Trophy,
  UserMinus,
  UserPlus,
  Users,
  X,
  Zap,
} from "lucide-react-native";
import { useAuth } from "../../src/contexts/AuthContext";
import { useTheme } from "../../src/contexts/ThemeContext";
import { useTutorial } from "../../src/contexts/TutorialContext";
import { AvatarView } from "../../src/components/AvatarView";
import { AppSheetModal, ConfirmDialog } from "../../src/components/AppModal";
import { TutorialTarget } from "../../src/components/TutorialTarget";
import {
  ReactionIcon,
  UNISEX_REACTIONS,
} from "../../src/components/ReactionIcons";
import { socialApi } from "../../src/lib/endpoints";
import { resolveMediaUrl } from "../../src/lib/apiClient";
import {
  formatFitnessLevel,
  formatGoal,
  formatRelativeTime,
  formatVolume,
} from "../../src/lib/format";
import {
  getCached,
  getCachedSync,
  invalidateCachePrefix,
  isCacheFresh,
  setCached,
} from "../../src/lib/sqliteCache";
import {
  markLocalWindowDirty,
  syncFourMonthBundle,
} from "../../src/lib/localWorkoutStore";
import { fitraaNative } from "../../src/lib/nativeBridge";
import type {
  FriendProfileView,
  FriendSummaryView,
  JointWorkoutMode,
  PostCommentView,
  ReactionEmoji,
  ReportReasonCategory,
  SocialOverviewView,
  UserSearchResultView,
  WorkoutPostView,
} from "../../src/lib/types";

type SocialTab = "FEED" | "FRIENDS" | "DUELS";

interface StoryProfileGroup {
  userId: string;
  authorName: string;
  authorAvatarUrl: string | null;
  isMine: boolean;
  latestCreatedAt: string;
  stories: WorkoutPostView[];
  unseenCount: number;
  hasUnseen: boolean;
  firstUnseenIdx: number;
}

interface StoryViewerSession {
  groups: StoryProfileGroup[];
  groupIdx: number;
  slideIdx: number;
  replayMode: boolean;
  restartSeq: number;
}

const STORY_MAX_MS = 24 * 60 * 60 * 1000;
const STORY_DURATION_MS = 6000;
const SEEN_STORIES_STORAGE_KEY = "fitraa_seen_story_ids_v1";
const STORY_RING_GRADIENT = ["#F58529", "#DD2A7B", "#8134AF"] as const;

function formatShortStoryAgo(iso: string, nowMs: number): string {
  const ts = Date.parse(iso);
  if (!Number.isFinite(ts)) return "";
  const diffSec = Math.max(0, Math.floor((nowMs - ts) / 1000));
  if (diffSec < 60) return "agora";
  const mins = Math.floor(diffSec / 60);
  if (mins < 60) return `${mins}m`;
  const hours = Math.floor(mins / 60);
  if (hours < 24) return `${hours}h`;
  return `${Math.floor(hours / 24)}d`;
}

const REPORT_REASONS: { key: ReportReasonCategory; label: string }[] = [
  { key: "SEXUAL_CONTENT", label: "Conteúdo sexual / nudez" },
  { key: "VIOLENCE_AGGRESSION", label: "Violência ou agressão" },
  { key: "HARASSMENT_HATE", label: "Assédio ou discurso de ódio" },
  { key: "OBSCENE_TEXT", label: "Texto obsceno / ofensivo" },
  { key: "SPAM_SCAM", label: "Spam ou golpe" },
  { key: "OTHER", label: "Outro motivo" },
];

function isStoryStillActive(post: WorkoutPostView, nowMs: number): boolean {
  const createdMs = Date.parse(post.createdAt);
  if (Number.isFinite(createdMs) && nowMs - createdMs >= STORY_MAX_MS) {
    return false;
  }
  if (post.expiresAt) {
    const expMs = Date.parse(post.expiresAt);
    if (Number.isFinite(expMs) && expMs <= nowMs) {
      return false;
    }
  }
  return true;
}

function isFeedStillActive(post: WorkoutPostView, nowMs: number): boolean {
  if (!post.expiresAt) return true;
  const expMs = Date.parse(post.expiresAt);
  return !Number.isFinite(expMs) || expMs > nowMs;
}

function formatStoryRemaining(post: WorkoutPostView, nowMs: number): string | null {
  const createdMs = Date.parse(post.createdAt);
  const expMs = post.expiresAt ? Date.parse(post.expiresAt) : NaN;
  const hardLimit = Number.isFinite(createdMs) ? createdMs + STORY_MAX_MS : NaN;
  const effectiveExp =
    Number.isFinite(expMs) && Number.isFinite(hardLimit)
      ? Math.min(expMs, hardLimit)
      : Number.isFinite(hardLimit)
        ? hardLimit
        : expMs;
  if (!Number.isFinite(effectiveExp)) return null;
  const remMs = effectiveExp - nowMs;
  if (remMs <= 0) return null;
  const hours = Math.floor(remMs / (1000 * 60 * 60));
  if (hours >= 1) return `resta ${hours}h`;
  const mins = Math.max(1, Math.ceil(remMs / (1000 * 60)));
  return `resta ${mins}min`;
}

function formatFeedRemainingDays(expiresAt: string | null | undefined, nowMs: number): string | null {
  if (!expiresAt) return null;
  const diffMs = Date.parse(expiresAt) - nowMs;
  if (!Number.isFinite(diffMs) || diffMs <= 0) return null;
  const days = Math.ceil(diffMs / (1000 * 60 * 60 * 24));
  return days === 1 ? "expira em 1 dia" : `expira em ${days}d`;
}

export default function FriendsScreen() {
  const router = useRouter();
  const { user } = useAuth();
  const { colors } = useTheme();
  const { subTabDirective } = useTutorial();
  const insets = useSafeAreaInsets();

  const [tab, setTab] = useState<SocialTab>("FEED");

  useEffect(() => {
    if (subTabDirective?.tab === "friends") {
      if (
        subTabDirective.subTab === "FEED" ||
        subTabDirective.subTab === "FRIENDS" ||
        subTabDirective.subTab === "DUELS"
      ) {
        setTab(subTabDirective.subTab);
      }
    }
  }, [subTabDirective]);
  const [overview, setOverview] = useState<SocialOverviewView | null>(() =>
    getCachedSync<SocialOverviewView>("social_overview")
  );
  const [loading, setLoading] = useState(
    () => !getCachedSync<SocialOverviewView>("social_overview")
  );
  const [refreshing, setRefreshing] = useState(false);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [nowMs, setNowMs] = useState<number>(() => Date.now());

  // Floating animated unisex reaction icon burst when reacting to a Story (no text)
  const [storyBurst, setStoryBurst] = useState<{
    id: number;
    type: ReactionEmoji;
  } | null>(null);
  const burstAnim = useRef(new Animated.Value(0)).current;

  useEffect(() => {
    const id = setInterval(() => setNowMs(Date.now()), 30_000);
    return () => clearInterval(id);
  }, []);

  // Leitor de QR Code para adicionar amigos
  const [camPerm, requestCamPerm] = useCameraPermissions();
  const [qrScannerOpen, setQrScannerOpen] = useState(false);
  const qrScannedRef = useRef(false);

  // Persistência de stories já visualizados (não repete stories já vistos, só se clicar para rever)
  const [seenStoryMap, setSeenStoryMap] = useState<Record<string, number>>({});
  const seenStoryMapRef = useRef<Record<string, number>>({});

  // Instagram-style Story viewer session (fila congelada para evitar reordenação durante visualização)
  const [storySession, setStorySession] = useState<StoryViewerSession | null>(null);
  const resumeStorySessionRef = useRef<StoryViewerSession | null>(null);
  const storyProgressAnim = useRef(new Animated.Value(0)).current;
  const storyProgressValRef = useRef(0);
  const storyProgressLoopRef = useRef<Animated.CompositeAnimation | null>(null);
  const [storyHolding, setStoryHolding] = useState(false);
  const holdTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const didHoldRef = useRef(false);
  const [storyQuickReply, setStoryQuickReply] = useState("");
  const [storyQuickReplyFocused, setStoryQuickReplyFocused] = useState(false);
  const [sendingStoryReply, setSendingStoryReply] = useState(false);
  const [storyReplyToast, setStoryReplyToast] = useState<string | null>(null);

  // Feed Instagram: double-tap para curtir + animação de coração sobre a foto
  const lastFeedTapRef = useRef<Record<string, number>>({});
  const [heartBurstPostId, setHeartBurstPostId] = useState<string | null>(null);
  const feedHeartAnim = useRef(new Animated.Value(0)).current;

  useEffect(() => {
    let active = true;
    void (async () => {
      try {
        const raw = await AsyncStorage.getItem(SEEN_STORIES_STORAGE_KEY);
        if (!raw || !active) return;
        const parsed = JSON.parse(raw) as Record<string, number>;
        const cutoff = Date.now() - 48 * 60 * 60 * 1000;
        const pruned: Record<string, number> = {};
        for (const [k, v] of Object.entries(parsed || {})) {
          if (typeof v === "number" && v > cutoff) pruned[k] = v;
        }
        seenStoryMapRef.current = pruned;
        setSeenStoryMap(pruned);
      } catch {
        /* ignore corrupted cache */
      }
    })();
    return () => {
      active = false;
    };
  }, []);

  const markStorySeen = useCallback((storyId: string) => {
    if (!storyId || seenStoryMapRef.current[storyId]) return;
    const now = Date.now();
    const cutoff = now - 48 * 60 * 60 * 1000;
    const next: Record<string, number> = { [storyId]: now };
    for (const [k, v] of Object.entries(seenStoryMapRef.current)) {
      if (v > cutoff) next[k] = v;
    }
    seenStoryMapRef.current = next;
    setSeenStoryMap(next);
    void AsyncStorage.setItem(SEEN_STORIES_STORAGE_KEY, JSON.stringify(next)).catch(
      () => {}
    );
  }, []);

  // Comments modal (works for both Stories and Feed posts)
  const [commentPost, setCommentPost] = useState<WorkoutPostView | null>(null);
  const [comments, setComments] = useState<PostCommentView[]>([]);
  const [loadingComments, setLoadingComments] = useState(false);
  const [commentDraft, setCommentDraft] = useState("");
  const [sendingComment, setSendingComment] = useState(false);
  const [commentError, setCommentError] = useState<string | null>(null);

  // Report ticket modal (Story or Feed post -> support ticket with image + caption + text)
  const [reportTarget, setReportTarget] = useState<WorkoutPostView | null>(null);
  const [reportReason, setReportReason] = useState<ReportReasonCategory>("SEXUAL_CONTENT");
  const [reportText, setReportText] = useState("");
  const [reportHide, setReportHide] = useState(true);
  const [sendingReport, setSendingReport] = useState(false);
  const [reportError, setReportError] = useState<string | null>(null);

  // Quick Gallery Feed post composer
  const [galleryPreviewUri, setGalleryPreviewUri] = useState<string | null>(null);
  const [galleryCaption, setGalleryCaption] = useState("");
  const [postingGallery, setPostingGallery] = useState(false);

  // Friend search (by Name or Friend Code ONLY)
  const [searchQuery, setSearchQuery] = useState("");
  const [searchResults, setSearchResults] = useState<UserSearchResultView[]>([]);
  const [searching, setSearching] = useState(false);
  const [codeCopied, setCodeCopied] = useState(false);

  // Friend Profile Modal
  const [friendProfile, setFriendProfile] = useState<FriendProfileView | null>(null);
  const [loadingProfile, setLoadingProfile] = useState(false);

  // Joint Workout Invite Modal
  const [jointTarget, setJointTarget] = useState<FriendSummaryView | null>(null);
  const [jointMode, setJointMode] = useState<JointWorkoutMode>("SENDER_WORKOUT");
  const [jointNote, setJointNote] = useState("");
  const [sendingJoint, setSendingJoint] = useState(false);

  // Confirm dialogs
  const [removeFriendTarget, setRemoveFriendTarget] = useState<FriendSummaryView | null>(null);
  const [deletePostTarget, setDeletePostTarget] = useState<WorkoutPostView | null>(null);
  const [actionBusy, setActionBusy] = useState(false);

  const loadOverview = useCallback(async (silent = false, force = false) => {
    const syncHit = getCachedSync<SocialOverviewView>("social_overview");
    if (syncHit) {
      setOverview(syncHit);
      setLoading(false);
      if (!force && isCacheFresh("social_overview", 180_000)) {
        setRefreshing(false);
        return;
      }
    } else {
      const cached = await getCached<SocialOverviewView>("social_overview");
      if (cached) {
        setOverview(cached);
        setLoading(false);
        if (!force && isCacheFresh("social_overview", 180_000)) {
          setRefreshing(false);
          return;
        }
      } else if (!silent) {
        setLoading(true);
      }
    }
    try {
      const fresh = await socialApi.getOverview();
      setOverview(fresh);
      await setCached("social_overview", fresh);
    } catch (err) {
      if (!syncHit) {
        setErrorMsg(
          err instanceof Error ? err.message : "Erro ao carregar aba Amigos."
        );
      }
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, []);

  useFocusEffect(
    useCallback(() => {
      setNowMs(Date.now());
      // Sempre revalida ao voltar para a aba para descartar stories que completaram 24h
      void loadOverview(true, true);
    }, [loadOverview])
  );

  useEffect(() => {
    const trimmed = searchQuery.trim().replace(/^FITRAA:/i, "").trim();
    if (trimmed.length < 2) {
      setSearchResults([]);
      return;
    }
    const timer = setTimeout(async () => {
      setSearching(true);
      try {
        const res = await socialApi.searchUsers(trimmed);
        setSearchResults(res);
      } catch {
        setSearchResults([]);
      } finally {
        setSearching(false);
      }
    }, 300);
    return () => clearTimeout(timer);
  }, [searchQuery]);

  const handleAddByTypedCode = async () => {
    const cleaned = searchQuery
      .trim()
      .replace(/^FITRAA:/i, "")
      .trim()
      .toUpperCase();
    if (cleaned.length < 4) return;
    setActionBusy(true);
    setErrorMsg(null);
    setStatusMsg(null);
    try {
      await socialApi.sendFriendRequest({ friendCode: cleaned });
      setStatusMsg(`Pedido de amizade enviado para ${cleaned}.`);
      setSearchQuery("");
      setSearchResults([]);
      await loadOverview(true, true);
      fitraaNative.vibrate("workout_done");
    } catch (err) {
      setErrorMsg(
        err instanceof Error ? err.message : "Código de amizade não encontrado."
      );
    } finally {
      setActionBusy(false);
    }
  };

  const handlePickGalleryForFeed = async () => {
    setErrorMsg(null);
    const perm = await ImagePicker.requestMediaLibraryPermissionsAsync();
    if (!perm.granted) {
      setErrorMsg("Permita acesso à galeria para escolher uma foto.");
      return;
    }
    const res = await ImagePicker.launchImageLibraryAsync({
      mediaTypes: ["images"],
      allowsEditing: true,
      aspect: [4, 5],
      quality: 0.88,
    });
    if (!res.canceled && res.assets[0]?.uri) {
      setGalleryCaption("");
      setGalleryPreviewUri(res.assets[0].uri);
    }
  };

  const handlePublishGalleryFeed = async () => {
    if (!galleryPreviewUri) return;
    setPostingGallery(true);
    setErrorMsg(null);
    try {
      const compressed = await ImageManipulator.manipulateAsync(
        galleryPreviewUri,
        [{ resize: { width: 1200 } }],
        { compress: 0.82, format: ImageManipulator.SaveFormat.JPEG }
      );
      await socialApi.createPost(
        compressed.uri,
        "FEED",
        galleryCaption.trim() || undefined
      );
      setGalleryPreviewUri(null);
      setGalleryCaption("");
      await invalidateCachePrefix("social_");
      await loadOverview(true, true);
      fitraaNative.vibrate("workout_done");
      setStatusMsg("Foto publicada no feed dos amigos.");
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : "Erro ao publicar foto.");
    } finally {
      setPostingGallery(false);
    }
  };

  const triggerStoryReactionBurst = useCallback(
    (reaction: ReactionEmoji) => {
      setStoryBurst({
        id: Date.now(),
        type: reaction,
      });
      burstAnim.setValue(0);
      Animated.timing(burstAnim, {
        toValue: 1,
        duration: 780,
        useNativeDriver: true,
      }).start(() => {
        setStoryBurst(null);
      });
    },
    [burstAnim]
  );

  const handleReact = async (
    postId: string,
    reaction: ReactionEmoji,
    inStoryViewer = false
  ) => {
    fitraaNative.vibrate("tap");
    if (inStoryViewer) {
      triggerStoryReactionBurst(reaction);
    }
    try {
      const updated = await socialApi.reactToPost(postId, reaction);
      setOverview((prev) => {
        if (!prev) return prev;
        const next = {
          ...prev,
          stories: prev.stories.map((p) => (p.id === postId ? updated : p)),
          feedPosts: prev.feedPosts.map((p) => (p.id === postId ? updated : p)),
        };
        void setCached("social_overview", next);
        return next;
      });
    } catch {
      /* ignore */
    }
  };

  const handleFeedPhotoTap = (post: WorkoutPostView) => {
    const now = Date.now();
    const prevTap = lastFeedTapRef.current[post.id] ?? 0;
    lastFeedTapRef.current[post.id] = now;
    if (now - prevTap < 310) {
      lastFeedTapRef.current[post.id] = 0;
      fitraaNative.vibrate("tap");
      setHeartBurstPostId(post.id);
      feedHeartAnim.setValue(0);
      Animated.sequence([
        Animated.spring(feedHeartAnim, {
          toValue: 1,
          friction: 5,
          tension: 110,
          useNativeDriver: true,
        }),
        Animated.timing(feedHeartAnim, {
          toValue: 0,
          duration: 380,
          delay: 140,
          useNativeDriver: true,
        }),
      ]).start(() => {
        setHeartBurstPostId((curr) => (curr === post.id ? null : curr));
      });
      if (post.myReaction !== "HEART") {
        void handleReact(post.id, "HEART", false);
      }
    }
  };

  const handleOpenQrScanner = async () => {
    setErrorMsg(null);
    const perm = camPerm?.granted ? camPerm : await requestCamPerm();
    if (!perm?.granted) {
      setErrorMsg("Permita acesso à câmera para escanear o QR Code.");
      return;
    }
    qrScannedRef.current = false;
    setQrScannerOpen(true);
  };

  const handleQrBarcodeScanned = async (rawData: string) => {
    if (qrScannedRef.current) return;
    qrScannedRef.current = true;
    setQrScannerOpen(false);
    const cleaned = rawData.trim().replace(/^FITRAA:/i, "").trim().toUpperCase();
    if (!cleaned || cleaned.length < 4) {
      setErrorMsg("QR Code inválido.");
      return;
    }
    setSearchQuery(cleaned);
    setActionBusy(true);
    setErrorMsg(null);
    try {
      await socialApi.sendFriendRequest({ friendCode: cleaned });
      setStatusMsg(`Pedido de amizade enviado para ${cleaned}.`);
      await loadOverview(true, true);
      fitraaNative.vibrate("workout_done");
    } catch (err) {
      setErrorMsg(
        err instanceof Error ? err.message : "Não foi possível adicionar este código."
      );
    } finally {
      setActionBusy(false);
    }
  };

  const handleDeletePost = async () => {
    if (!deletePostTarget) return;
    const target = deletePostTarget;
    const prevOverview = overview;
    // Remoção otimista imediata (0ms)
    setDeletePostTarget(null);
    setStorySession(null);
    setErrorMsg(null);
    if (overview) {
      const next = {
        ...overview,
        stories: overview.stories.filter((p) => p.id !== target.id),
        feedPosts: overview.feedPosts.filter((p) => p.id !== target.id),
      };
      setOverview(next);
      void setCached("social_overview", next);
    }
    fitraaNative.vibrate("tap");
    try {
      await socialApi.deletePost(target.id);
      await invalidateCachePrefix("social_");
      void loadOverview(true, true);
    } catch (err) {
      setOverview(prevOverview);
      if (prevOverview) void setCached("social_overview", prevOverview);
      setErrorMsg(err instanceof Error ? err.message : "Erro ao excluir publicação.");
    }
  };

  const handleSendFriendRequest = async (targetUserId: string) => {
    setErrorMsg(null);
    setSearchResults((prev) =>
      prev.map((u) =>
        u.userId === targetUserId
          ? { ...u, relationshipStatus: "PENDING_SENT" }
          : u
      )
    );
    fitraaNative.vibrate("tap");
    setStatusMsg("Pedido de amizade enviado.");
    try {
      await socialApi.sendFriendRequest({ targetUserId });
      void loadOverview(true, true);
    } catch (err) {
      setStatusMsg(null);
      setErrorMsg(err instanceof Error ? err.message : "Erro ao enviar pedido.");
    }
  };

  const handleRespondFriend = async (friendshipId: string, accept: boolean) => {
    const prevOverview = overview;
    setErrorMsg(null);
    if (overview) {
      const next = {
        ...overview,
        incomingRequests: overview.incomingRequests.filter(
          (r) => r.friendshipId !== friendshipId
        ),
      };
      setOverview(next);
      void setCached("social_overview", next);
    }
    fitraaNative.vibrate("tap");
    try {
      await socialApi.respondFriendRequest(friendshipId, accept);
      void loadOverview(true, true);
    } catch (err) {
      setOverview(prevOverview);
      if (prevOverview) void setCached("social_overview", prevOverview);
      setErrorMsg(err instanceof Error ? err.message : "Erro ao responder pedido.");
    }
  };

  const handleRemoveFriend = async () => {
    if (!removeFriendTarget) return;
    const target = removeFriendTarget;
    const prevOverview = overview;
    setRemoveFriendTarget(null);
    setErrorMsg(null);
    if (overview) {
      const next = {
        ...overview,
        friends: overview.friends.filter(
          (f) => f.friendshipId !== target.friendshipId
        ),
      };
      setOverview(next);
      void setCached("social_overview", next);
    }
    fitraaNative.vibrate("tap");
    try {
      await socialApi.removeFriendship(target.friendshipId);
      void loadOverview(true, true);
    } catch (err) {
      setOverview(prevOverview);
      if (prevOverview) void setCached("social_overview", prevOverview);
      setErrorMsg(err instanceof Error ? err.message : "Erro ao remover amigo.");
    }
  };

  const handleCancelOutgoing = async (friendshipId: string) => {
    setActionBusy(true);
    setErrorMsg(null);
    try {
      await socialApi.removeFriendship(friendshipId);
      await loadOverview(true, true);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : "Erro ao cancelar pedido.");
    } finally {
      setActionBusy(false);
    }
  };

  const handleOpenFriendProfile = async (friendUserId: string) => {
    setLoadingProfile(true);
    try {
      const prof = await socialApi.getFriendProfile(friendUserId);
      setFriendProfile(prof);
    } catch (err) {
      setErrorMsg(
        err instanceof Error ? err.message : "Não foi possível abrir o perfil."
      );
    } finally {
      setLoadingProfile(false);
    }
  };

  const handleSendJointInvite = async () => {
    if (!jointTarget) return;
    setSendingJoint(true);
    setErrorMsg(null);
    try {
      await socialApi.inviteJointWorkout({
        friendUserId: jointTarget.userId,
        mode: jointMode,
        note: jointNote.trim() || undefined,
      });
      setJointTarget(null);
      setJointNote("");
      setStatusMsg(`Convite de treino enviado para ${jointTarget.fullName}.`);
      await loadOverview(true, true);
      fitraaNative.vibrate("workout_done");
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : "Erro ao convidar.");
    } finally {
      setSendingJoint(false);
    }
  };

  const handleRespondJoint = async (inviteId: string, accept: boolean) => {
    setActionBusy(true);
    setErrorMsg(null);
    try {
      await socialApi.respondJointWorkout(inviteId, accept);
      if (accept) {
        markLocalWindowDirty();
        await invalidateCachePrefix("workout_day_");
        void syncFourMonthBundle(true);
        setStatusMsg("Treino em dupla confirmado e sincronizado no seu dia.");
      }
      await loadOverview(true, true);
      fitraaNative.vibrate("tap");
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : "Erro ao responder convite.");
    } finally {
      setActionBusy(false);
    }
  };

  const openCommentsForPost = async (
    post: WorkoutPostView,
    fromStorySession?: StoryViewerSession | null
  ) => {
    if (fromStorySession) {
      resumeStorySessionRef.current = fromStorySession;
      setStorySession(null);
    } else {
      resumeStorySessionRef.current = null;
    }
    setCommentError(null);
    setCommentDraft("");
    setComments([]);
    setCommentPost(post);
    setLoadingComments(true);
    try {
      const list = await socialApi.listComments(post.id);
      setComments(list);
    } catch (err) {
      setCommentError(
        err instanceof Error ? err.message : "Não foi possível carregar comentários."
      );
    } finally {
      setLoadingComments(false);
    }
  };

  const closeCommentsModal = () => {
    setCommentPost(null);
    setCommentError(null);
    const resume = resumeStorySessionRef.current;
    resumeStorySessionRef.current = null;
    if (resume) {
      setTimeout(() => setStorySession(resume), 80);
    }
  };

  const handleSendComment = async () => {
    if (!commentPost || sendingComment) return;
    const trimmed = commentDraft.trim();
    if (!trimmed) return;
    setSendingComment(true);
    setCommentError(null);
    try {
      const created = await socialApi.addComment(commentPost.id, trimmed);
      setComments((prev) => [...prev, created]);
      setCommentDraft("");
      setOverview((prev) => {
        if (!prev) return prev;
        const bump = (p: WorkoutPostView) =>
          p.id === commentPost.id
            ? { ...p, commentCount: (p.commentCount ?? 0) + 1 }
            : p;
        return {
          ...prev,
          stories: prev.stories.map(bump),
          feedPosts: prev.feedPosts.map(bump),
        };
      });
      fitraaNative.vibrate("tap");
    } catch (err) {
      setCommentError(
        err instanceof Error ? err.message : "Não foi possível publicar o comentário."
      );
    } finally {
      setSendingComment(false);
    }
  };

  const handleDeleteComment = async (commentId: string) => {
    if (!commentPost) return;
    const prevList = comments;
    setComments((list) => list.filter((c) => c.id !== commentId));
    setOverview((prev) => {
      if (!prev) return prev;
      const dec = (p: WorkoutPostView) =>
        p.id === commentPost.id
          ? { ...p, commentCount: Math.max(0, (p.commentCount ?? 1) - 1) }
          : p;
      return {
        ...prev,
        stories: prev.stories.map(dec),
        feedPosts: prev.feedPosts.map(dec),
      };
    });
    fitraaNative.vibrate("tick");
    try {
      await socialApi.deleteComment(commentPost.id, commentId);
    } catch {
      setComments(prevList);
    }
  };

  const openReportForPost = (post: WorkoutPostView, fromStory = false) => {
    if (fromStory) {
      setStorySession(null);
    }
    setReportReason("SEXUAL_CONTENT");
    setReportText("");
    setReportHide(true);
    setReportError(null);
    setTimeout(() => setReportTarget(post), fromStory ? 80 : 0);
  };

  const handleSubmitReport = async () => {
    if (!reportTarget || sendingReport) return;
    const trimmed = reportText.trim();
    if (trimmed.length < 8) {
      setReportError("Descreva o ocorrido com pelo menos 8 caracteres.");
      return;
    }
    setSendingReport(true);
    setReportError(null);
    try {
      const ticket = await socialApi.reportPost(reportTarget.id, {
        reasonCategory: reportReason,
        ticketContent: trimmed,
        hideForReporter: reportHide,
      });
      const reportedId = reportTarget.id;
      setReportTarget(null);
      if (ticket.hiddenForReporter) {
        setOverview((prev) => {
          if (!prev) return prev;
          const next = {
            ...prev,
            stories: prev.stories.filter((p) => p.id !== reportedId),
            feedPosts: prev.feedPosts.filter((p) => p.id !== reportedId),
          };
          void setCached("social_overview", next);
          return next;
        });
      }
      fitraaNative.vibrate("workout_done");
      setStatusMsg(
        `Denúncia enviada (Ticket #${ticket.protocol}). O suporte recebeu a imagem, o texto e seu relato para análise.`
      );
    } catch (err) {
      setReportError(
        err instanceof Error ? err.message : "Não foi possível enviar a denúncia."
      );
    } finally {
      setSendingReport(false);
    }
  };

  const stories = useMemo(
    () => (overview?.stories ?? []).filter((st) => isStoryStillActive(st, nowMs)),
    [overview?.stories, nowMs]
  );
  const feedPosts = useMemo(
    () => (overview?.feedPosts ?? []).filter((p) => isFeedStillActive(p, nowMs)),
    [overview?.feedPosts, nowMs]
  );

  // Group stories by userId (Instagram-style: 1 avatar ring per profile, unseen first, seen after)
  const storyGroups = useMemo<StoryProfileGroup[]>(() => {
    const byUser = new Map<string, StoryProfileGroup>();
    for (const st of stories) {
      const existing = byUser.get(st.userId);
      if (!existing) {
        byUser.set(st.userId, {
          userId: st.userId,
          authorName: st.authorName,
          authorAvatarUrl: st.authorAvatarUrl,
          isMine: st.isMine,
          latestCreatedAt: st.createdAt,
          stories: [st],
          unseenCount: 0,
          hasUnseen: false,
          firstUnseenIdx: 0,
        });
      } else {
        existing.stories.push(st);
        if (st.createdAt > existing.latestCreatedAt) {
          existing.latestCreatedAt = st.createdAt;
        }
      }
    }
    const groups = Array.from(byUser.values()).map((g) => {
      const sorted = g.stories
        .slice()
        .sort((a, b) => a.createdAt.localeCompare(b.createdAt));
      let unseenCount = 0;
      let firstUnseenIdx = -1;
      for (let i = 0; i < sorted.length; i++) {
        if (!seenStoryMap[sorted[i].id]) {
          unseenCount++;
          if (firstUnseenIdx === -1) firstUnseenIdx = i;
        }
      }
      return {
        ...g,
        stories: sorted,
        unseenCount,
        hasUnseen: unseenCount > 0,
        firstUnseenIdx: firstUnseenIdx >= 0 ? firstUnseenIdx : 0,
      };
    });
    // Instagram order: Seu story primeiro -> amigos com stories NOVOS -> amigos já vistos
    groups.sort((a, b) => {
      if (a.isMine !== b.isMine) return a.isMine ? -1 : 1;
      if (a.hasUnseen !== b.hasUnseen) return a.hasUnseen ? -1 : 1;
      return b.latestCreatedAt.localeCompare(a.latestCreatedAt);
    });
    return groups;
  }, [stories, seenStoryMap]);

  const myStoryGroup = useMemo(
    () => storyGroups.find((g) => g.isMine) ?? null,
    [storyGroups]
  );
  const friendStoryGroups = useMemo(
    () => storyGroups.filter((g) => !g.isMine),
    [storyGroups]
  );
  const unseenStoryUserIds = useMemo(() => {
    const set = new Set<string>();
    for (const g of storyGroups) {
      if (g.hasUnseen) set.add(g.userId);
    }
    return set;
  }, [storyGroups]);

  const openStoryGroup = useCallback(
    (targetUserId: string) => {
      const idx = storyGroups.findIndex((g) => g.userId === targetUserId);
      if (idx < 0) return;
      const target = storyGroups[idx];
      const hasUnseen = target.hasUnseen;
      storyProgressValRef.current = 0;
      storyProgressAnim.setValue(0);
      setStoryHolding(false);
      setStoryQuickReply("");
      setStoryQuickReplyFocused(false);
      setStoryReplyToast(null);
      setStorySession({
        groups: storyGroups,
        groupIdx: idx,
        slideIdx: hasUnseen ? target.firstUnseenIdx : 0,
        replayMode: !hasUnseen,
        restartSeq: 0,
      });
    },
    [storyGroups, storyProgressAnim]
  );

  const liveStoryById = useMemo(() => {
    const map = new Map<string, WorkoutPostView>();
    for (const s of stories) map.set(s.id, s);
    return map;
  }, [stories]);

  const activeStoryGroup =
    storySession !== null ? storySession.groups[storySession.groupIdx] ?? null : null;
  const activeStorySnapshot =
    activeStoryGroup && storySession !== null
      ? activeStoryGroup.stories[storySession.slideIdx] ?? null
      : null;
  const activeStory = activeStorySnapshot
    ? liveStoryById.get(activeStorySnapshot.id) ?? activeStorySnapshot
    : null;

  // Marca o story atual como visto assim que ele aparece na tela
  useEffect(() => {
    if (activeStory?.id) {
      markStorySeen(activeStory.id);
    }
  }, [activeStory?.id, markStorySeen]);

  const handleStoryPrev = useCallback(() => {
    setStorySession((curr) => {
      if (!curr) return null;
      if (curr.slideIdx > 0) {
        return {
          ...curr,
          slideIdx: curr.slideIdx - 1,
          replayMode: true,
        };
      }
      if (curr.groupIdx > 0) {
        const prevGroup = curr.groups[curr.groupIdx - 1];
        return {
          ...curr,
          groupIdx: curr.groupIdx - 1,
          slideIdx: Math.max(0, prevGroup.stories.length - 1),
          replayMode: true,
        };
      }
      // Já está no primeiro slide: reinicia a barra de progresso
      storyProgressValRef.current = 0;
      storyProgressAnim.setValue(0);
      return { ...curr, restartSeq: curr.restartSeq + 1 };
    });
  }, [storyProgressAnim]);

  const handleStoryNext = useCallback(() => {
    setStorySession((curr) => {
      if (!curr) return null;
      const grp = curr.groups[curr.groupIdx];
      if (!grp) return null;

      // 1) Próximo slide dentro do mesmo perfil
      if (curr.replayMode) {
        if (curr.slideIdx + 1 < grp.stories.length) {
          return { ...curr, slideIdx: curr.slideIdx + 1 };
        }
      } else {
        for (let sIdx = curr.slideIdx + 1; sIdx < grp.stories.length; sIdx++) {
          if (!seenStoryMapRef.current[grp.stories[sIdx].id]) {
            return { ...curr, slideIdx: sIdx };
          }
        }
      }

      // 2) Próximo perfil que tenha pelo menos 1 story NOVO (não visto)
      for (let gIdx = curr.groupIdx + 1; gIdx < curr.groups.length; gIdx++) {
        const candidate = curr.groups[gIdx];
        const nextUnseenIdx = candidate.stories.findIndex(
          (st) => !seenStoryMapRef.current[st.id]
        );
        if (nextUnseenIdx >= 0) {
          return {
            ...curr,
            groupIdx: gIdx,
            slideIdx: nextUnseenIdx,
            replayMode: false,
          };
        }
      }

      // 3) Não há mais stories novos: fecha o visualizador (sem repetir já vistos)
      return null;
    });
  }, []);

  const handleStoryNextRef = useRef(handleStoryNext);
  handleStoryNextRef.current = handleStoryNext;

  // Reseta a barra sempre que muda de perfil ou slide
  useEffect(() => {
    if (!storySession) {
      storyProgressLoopRef.current?.stop();
      storyProgressValRef.current = 0;
      storyProgressAnim.setValue(0);
      return;
    }
    storyProgressValRef.current = 0;
    storyProgressAnim.setValue(0);
    setStoryQuickReply("");
  }, [
    storySession?.groupIdx,
    storySession?.slideIdx,
    storySession?.restartSeq,
    storyProgressAnim,
    Boolean(storySession),
  ]);

  // Motor da barra de progresso por story (6s, pausa ao segurar, digitar ou abrir comentários)
  const storyPaused =
    !storySession ||
    !activeStory ||
    storyHolding ||
    storyQuickReplyFocused ||
    sendingStoryReply ||
    Boolean(commentPost) ||
    Boolean(reportTarget) ||
    Boolean(deletePostTarget);

  useEffect(() => {
    const subId = storyProgressAnim.addListener(({ value }) => {
      storyProgressValRef.current = value;
    });
    return () => {
      storyProgressAnim.removeListener(subId);
    };
  }, [storyProgressAnim]);

  useEffect(() => {
    storyProgressLoopRef.current?.stop();
    if (storyPaused) return;

    const currentProgress = Math.min(0.99, Math.max(0, storyProgressValRef.current));
    const remainingMs = Math.max(
      180,
      Math.round((1 - currentProgress) * STORY_DURATION_MS)
    );
    const anim = Animated.timing(storyProgressAnim, {
      toValue: 1,
      duration: remainingMs,
      easing: Easing.linear,
      useNativeDriver: false,
    });
    storyProgressLoopRef.current = anim;
    anim.start(({ finished }) => {
      if (finished) {
        handleStoryNextRef.current();
      }
    });
    return () => {
      anim.stop();
    };
  }, [
    storyPaused,
    storySession?.groupIdx,
    storySession?.slideIdx,
    storySession?.restartSeq,
    storyProgressAnim,
  ]);

  const handleStoryTouchStart = () => {
    didHoldRef.current = false;
    if (holdTimerRef.current) clearTimeout(holdTimerRef.current);
    holdTimerRef.current = setTimeout(() => {
      didHoldRef.current = true;
      setStoryHolding(true);
    }, 200);
  };

  const handleStoryTouchEnd = (side: "LEFT" | "RIGHT") => {
    if (holdTimerRef.current) {
      clearTimeout(holdTimerRef.current);
      holdTimerRef.current = null;
    }
    if (didHoldRef.current) {
      didHoldRef.current = false;
      setStoryHolding(false);
      return;
    }
    if (side === "LEFT") {
      handleStoryPrev();
    } else {
      handleStoryNext();
    }
  };

  const handleSendStoryQuickReply = async () => {
    if (!activeStory || sendingStoryReply) return;
    const trimmed = storyQuickReply.trim();
    if (!trimmed) return;
    setSendingStoryReply(true);
    try {
      await socialApi.addComment(activeStory.id, trimmed);
      setStoryQuickReply("");
      setStoryQuickReplyFocused(false);
      setOverview((prev) => {
        if (!prev) return prev;
        const bump = (p: WorkoutPostView) =>
          p.id === activeStory.id
            ? { ...p, commentCount: (p.commentCount ?? 0) + 1 }
            : p;
        return {
          ...prev,
          stories: prev.stories.map(bump),
          feedPosts: prev.feedPosts.map(bump),
        };
      });
      fitraaNative.vibrate("tap");
      setStoryReplyToast("Resposta enviada");
      setTimeout(() => setStoryReplyToast(null), 1800);
    } catch (err) {
      setStoryReplyToast(
        err instanceof Error ? err.message : "Não foi possível enviar"
      );
      setTimeout(() => setStoryReplyToast(null), 2400);
    } finally {
      setSendingStoryReply(false);
    }
  };

  const incomingCount =
    (overview?.incomingRequests?.length ?? 0) +
    (overview?.jointInvites?.filter((i) => i.incoming && i.status === "PENDING")
      .length ?? 0);

  return (
    <SafeAreaView
      edges={["top"]}
      style={[styles.safe, { backgroundColor: colors.canvas }]}
    >
      {/* Top Header */}
      <View style={[styles.header, { borderBottomColor: colors.border }]}>
        <View style={styles.headerTop}>
          <Text style={[styles.headerTitle, { color: colors.ink }]}>Amigos</Text>
          <View style={styles.headerActions}>
            <TutorialTarget id="friends-story-btn">
              <Pressable
                onPress={() => router.push("/camera-story?mode=STORY")}
                style={[styles.camPill, { backgroundColor: colors.accent }]}
              >
                <Camera size={15} color={colors.onAccent} />
                <Text style={{ color: colors.onAccent, fontSize: 12, fontWeight: "800" }}>
                  Story
                </Text>
              </Pressable>
            </TutorialTarget>
            <Pressable
              onPress={handlePickGalleryForFeed}
              style={[
                styles.camPill,
                { backgroundColor: colors.surface, borderWidth: 1, borderColor: colors.border },
              ]}
            >
              <ImageIcon size={15} color={colors.ink} />
              <Text style={{ color: colors.ink, fontSize: 12, fontWeight: "700" }}>
                Foto
              </Text>
            </Pressable>
          </View>
        </View>

        <View
          style={[
            styles.segmentWrap,
            { backgroundColor: colors.surface, borderColor: colors.border },
          ]}
        >
          {(
            [
              { key: "FEED", label: "Feed" },
              {
                key: "FRIENDS",
                label: incomingCount > 0 ? `Amigos (${incomingCount})` : "Amigos",
              },
              { key: "DUELS", label: "Disputas" },
            ] as { key: SocialTab; label: string }[]
          ).map((item) => {
            const active = tab === item.key;
            const btn = (
              <Pressable
                key={item.key}
                onPress={() => setTab(item.key)}
                style={[
                  styles.segmentBtn,
                  active && { backgroundColor: colors.accent },
                ]}
              >
                <Text
                  style={{
                    color: active ? colors.onAccent : colors.inkSecondary,
                    fontSize: 13,
                    fontWeight: "800",
                  }}
                >
                  {item.label}
                </Text>
              </Pressable>
            );
            return item.key === "FRIENDS" ? (
              <TutorialTarget
                key={item.key}
                id="friends-subtab-friends"
                style={{ flex: 1 }}
              >
                {btn}
              </TutorialTarget>
            ) : (
              btn
            );
          })}
        </View>
      </View>

      <KeyboardAvoidingView
        style={{ flex: 1 }}
        behavior={Platform.OS === "ios" ? "padding" : undefined}
      >
      <ScrollView
        contentContainerStyle={styles.scroll}
        showsVerticalScrollIndicator={false}
        keyboardShouldPersistTaps="handled"
        refreshControl={
          <RefreshControl
            refreshing={refreshing}
            onRefresh={() => {
              setRefreshing(true);
              void loadOverview(true, true);
            }}
            tintColor={colors.accent}
          />
        }
      >
        {statusMsg ? (
          <View
            style={[
              styles.banner,
              { backgroundColor: `${colors.success}18`, borderColor: `${colors.success}55` },
            ]}
          >
            <Text style={{ color: colors.success, fontSize: 13, fontWeight: "700", flex: 1 }}>
              {statusMsg}
            </Text>
            <Pressable onPress={() => setStatusMsg(null)}>
              <X size={15} color={colors.success} />
            </Pressable>
          </View>
        ) : null}

        {errorMsg ? (
          <View
            style={[
              styles.banner,
              { backgroundColor: `${colors.danger}18`, borderColor: `${colors.danger}55` },
            ]}
          >
            <Text style={{ color: colors.danger, fontSize: 13, fontWeight: "700", flex: 1 }}>
              {errorMsg}
            </Text>
            <Pressable onPress={() => setErrorMsg(null)}>
              <X size={15} color={colors.danger} />
            </Pressable>
          </View>
        ) : null}

        {loading && !overview ? (
          <ActivityIndicator
            size="large"
            color={colors.accent}
            style={{ paddingVertical: 60 }}
          />
        ) : tab === "FEED" ? (
          <>
            {/* Stories Strip (estilo Instagram: Seu story + novos com anel vibrante + já vistos em cinza) */}
            <ScrollView
              horizontal
              showsHorizontalScrollIndicator={false}
              contentContainerStyle={styles.storiesRow}
            >
              {/* Seu story: se já publicou, abre seus stories; o "+" sempre posta novo */}
              <View style={styles.storyItem}>
                <Pressable
                  onPress={() =>
                    myStoryGroup
                      ? openStoryGroup(myStoryGroup.userId)
                      : router.push("/camera-story?mode=STORY")
                  }
                  style={styles.addStoryWrap}
                >
                  {myStoryGroup && myStoryGroup.hasUnseen ? (
                    <LinearGradient
                      colors={STORY_RING_GRADIENT}
                      start={{ x: 0, y: 1 }}
                      end={{ x: 1, y: 0 }}
                      style={styles.igStoryRingOuter}
                    >
                      <View
                        style={[
                          styles.igStoryRingGap,
                          { backgroundColor: colors.canvas },
                        ]}
                      >
                        <AvatarView
                          name={user?.fullName}
                          avatarUrl={user?.avatarUrl}
                          size={60}
                        />
                      </View>
                    </LinearGradient>
                  ) : myStoryGroup ? (
                    <View
                      style={[
                        styles.igStoryRingSeen,
                        { borderColor: colors.border },
                      ]}
                    >
                      <AvatarView
                        name={user?.fullName}
                        avatarUrl={user?.avatarUrl}
                        size={60}
                      />
                    </View>
                  ) : (
                    <View style={styles.igStoryNoRing}>
                      <AvatarView
                        name={user?.fullName}
                        avatarUrl={user?.avatarUrl}
                        size={62}
                      />
                    </View>
                  )}
                  <Pressable
                    onPress={() => router.push("/camera-story?mode=STORY")}
                    hitSlop={8}
                    style={[
                      styles.addPlusBadge,
                      { backgroundColor: colors.accent, borderColor: colors.canvas },
                    ]}
                  >
                    <Plus size={13} color={colors.onAccent} strokeWidth={3} />
                  </Pressable>
                </Pressable>
                <Text
                  style={[
                    styles.storyName,
                    { color: myStoryGroup?.hasUnseen ? colors.ink : colors.inkSecondary },
                  ]}
                  numberOfLines={1}
                >
                  Seu story
                </Text>
              </View>

              {friendStoryGroups.map((group) => (
                <Pressable
                  key={group.userId}
                  onPress={() => openStoryGroup(group.userId)}
                  style={styles.storyItem}
                >
                  <View style={styles.addStoryWrap}>
                    {group.hasUnseen ? (
                      <LinearGradient
                        colors={STORY_RING_GRADIENT}
                        start={{ x: 0, y: 1 }}
                        end={{ x: 1, y: 0 }}
                        style={styles.igStoryRingOuter}
                      >
                        <View
                          style={[
                            styles.igStoryRingGap,
                            { backgroundColor: colors.canvas },
                          ]}
                        >
                          <AvatarView
                            name={group.authorName}
                            avatarUrl={group.authorAvatarUrl}
                            size={60}
                          />
                        </View>
                      </LinearGradient>
                    ) : (
                      <View
                        style={[
                          styles.igStoryRingSeen,
                          { borderColor: colors.border },
                        ]}
                      >
                        <AvatarView
                          name={group.authorName}
                          avatarUrl={group.authorAvatarUrl}
                          size={60}
                        />
                      </View>
                    )}
                    {group.unseenCount > 1 ? (
                      <View
                        style={[
                          styles.storyCountBadge,
                          {
                            backgroundColor: colors.accent,
                            borderColor: colors.canvas,
                          },
                        ]}
                      >
                        <Text
                          style={{
                            color: colors.onAccent,
                            fontSize: 10,
                            fontWeight: "900",
                          }}
                        >
                          {group.unseenCount}
                        </Text>
                      </View>
                    ) : null}
                  </View>
                  <Text
                    style={[
                      styles.storyName,
                      {
                        color: group.hasUnseen ? colors.ink : colors.inkMuted,
                        fontWeight: group.hasUnseen ? "800" : "600",
                      },
                    ]}
                    numberOfLines={1}
                  >
                    {group.authorName.split(" ")[0]}
                  </Text>
                </Pressable>
              ))}
            </ScrollView>

            {/* Pending Joint Workout Invites */}
            {(overview?.jointInvites ?? [])
              .filter((inv) => inv.status === "PENDING")
              .map((inv) => (
                <View
                  key={inv.id}
                  style={[
                    styles.jointCard,
                    { backgroundColor: colors.card, borderColor: colors.accent },
                  ]}
                >
                  <View style={{ flexDirection: "row", alignItems: "center", gap: 10 }}>
                    <Users size={18} color={colors.accent} />
                    <View style={{ flex: 1 }}>
                      <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "800" }}>
                        {inv.incoming
                          ? `${inv.senderName} convidou para treinar hoje`
                          : `Convite enviado para ${inv.receiverName}`}
                      </Text>
                      <Text style={{ color: colors.inkMuted, fontSize: 12 }}>
                        {inv.mode === "SENDER_WORKOUT"
                          ? "Treino do remetente"
                          : inv.mode === "RECEIVER_WORKOUT"
                            ? "Seu treino"
                            : "Treino híbrido"}
                        {inv.note ? ` · ${inv.note}` : ""}
                      </Text>
                    </View>
                  </View>
                  {inv.incoming ? (
                    <View style={{ flexDirection: "row", gap: 8, marginTop: 6 }}>
                      <Pressable
                        onPress={() => handleRespondJoint(inv.id, true)}
                        disabled={actionBusy}
                        style={[styles.smallBtn, { backgroundColor: colors.accent }]}
                      >
                        <Check size={14} color={colors.onAccent} />
                        <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 12 }}>
                          Aceitar treino
                        </Text>
                      </Pressable>
                      <Pressable
                        onPress={() => handleRespondJoint(inv.id, false)}
                        disabled={actionBusy}
                        style={[
                          styles.smallBtn,
                          { backgroundColor: colors.surfaceAlt, borderWidth: 1, borderColor: colors.border },
                        ]}
                      >
                        <Text style={{ color: colors.ink, fontWeight: "700", fontSize: 12 }}>
                          Recusar
                        </Text>
                      </Pressable>
                    </View>
                  ) : null}
                </View>
              ))}

            {/* Quick Composer Bar */}
            <View
              style={[
                styles.composerCard,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <AvatarView name={user?.fullName} avatarUrl={user?.avatarUrl} size={38} />
              <Text style={{ color: colors.inkSecondary, fontSize: 13, flex: 1 }}>
                Registre o treino de hoje no feed
              </Text>
              <Pressable
                onPress={() => router.push("/camera-story?mode=FEED")}
                style={[styles.composerBtn, { backgroundColor: colors.accentSoft }]}
              >
                <Camera size={16} color={colors.accent} />
              </Pressable>
              <Pressable
                onPress={handlePickGalleryForFeed}
                style={[styles.composerBtn, { backgroundColor: colors.surfaceAlt }]}
              >
                <ImageIcon size={16} color={colors.ink} />
              </Pressable>
            </View>

            {/* Feed Posts */}
            {feedPosts.length === 0 ? (
              <View
                style={[
                  styles.emptyCard,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <Camera size={32} color={colors.inkMuted} />
                <Text style={{ color: colors.ink, fontSize: 17, fontWeight: "800" }}>
                  Feed ainda vazio
                </Text>
                <Text
                  style={{
                    color: colors.inkSecondary,
                    fontSize: 13,
                    textAlign: "center",
                    lineHeight: 19,
                  }}
                >
                  Publique a primeira foto do seu treino ou adicione amigos na aba ao lado.
                </Text>
                <Pressable
                  onPress={() => router.push("/camera-story?mode=FEED")}
                  style={[styles.primaryBtn, { backgroundColor: colors.accent, marginTop: 6 }]}
                >
                  <Camera size={16} color={colors.onAccent} />
                  <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
                    Tirar foto do treino
                  </Text>
                </Pressable>
              </View>
            ) : (
              feedPosts.map((post) => {
                const imgUrl = resolveMediaUrl(post.mediaUrl);
                const expLabel = formatFeedRemainingDays(post.expiresAt, nowMs);
                const commentCount = post.commentCount ?? 0;
                const liked = post.myReaction === "HEART";
                const totalReactions = Object.values(post.reactionCounts ?? {}).reduce(
                  (acc, val) => acc + (val ?? 0),
                  0
                );
                const activeReactionTypes = UNISEX_REACTIONS.filter(
                  (r) => (post.reactionCounts?.[r.key] ?? 0) > 0
                ).slice(0, 3);
                const authorHasUnseenStory = unseenStoryUserIds.has(post.userId);
                return (
                  <View
                    key={post.id}
                    style={[
                      styles.feedCard,
                      { backgroundColor: colors.card, borderColor: colors.border },
                    ]}
                  >
                    {/* Cabeçalho estilo Instagram */}
                    <View style={styles.feedHeader}>
                      <View style={styles.feedAuthor}>
                        <Pressable
                          onPress={() => {
                            if (authorHasUnseenStory) {
                              openStoryGroup(post.userId);
                            } else if (!post.isMine) {
                              void handleOpenFriendProfile(post.userId);
                            }
                          }}
                        >
                          {authorHasUnseenStory ? (
                            <LinearGradient
                              colors={STORY_RING_GRADIENT}
                              start={{ x: 0, y: 1 }}
                              end={{ x: 1, y: 0 }}
                              style={styles.igMiniRingOuter}
                            >
                              <View
                                style={[
                                  styles.igMiniRingGap,
                                  { backgroundColor: colors.card },
                                ]}
                              >
                                <AvatarView
                                  name={post.authorName}
                                  avatarUrl={post.authorAvatarUrl}
                                  size={34}
                                />
                              </View>
                            </LinearGradient>
                          ) : (
                            <AvatarView
                              name={post.authorName}
                              avatarUrl={post.authorAvatarUrl}
                              size={38}
                            />
                          )}
                        </Pressable>

                        <Pressable
                          onPress={() =>
                            !post.isMine && void handleOpenFriendProfile(post.userId)
                          }
                          style={{ flex: 1 }}
                        >
                          <Text
                            style={{ color: colors.ink, fontSize: 14, fontWeight: "800" }}
                            numberOfLines={1}
                          >
                            {post.authorName}
                          </Text>
                          <Text
                            style={{ color: colors.inkMuted, fontSize: 11.5 }}
                            numberOfLines={1}
                          >
                            {post.workoutTitle
                              ? post.workoutTitle
                              : formatRelativeTime(post.createdAt)}
                          </Text>
                        </Pressable>
                      </View>

                      <View style={{ flexDirection: "row", alignItems: "center", gap: 9 }}>
                        <View
                          style={[
                            styles.streakTag,
                            { backgroundColor: colors.accentSoft },
                          ]}
                        >
                          <Flame size={12} color={colors.accent} />
                          <Text style={{ color: colors.accent, fontSize: 11, fontWeight: "800" }}>
                            {post.streakDays}d
                          </Text>
                        </View>
                        {post.isMine ? (
                          <Pressable
                            onPress={() => setDeletePostTarget(post)}
                            hitSlop={10}
                          >
                            <Trash2 size={16} color={colors.inkMuted} />
                          </Pressable>
                        ) : (
                          <Pressable
                            onPress={() => openReportForPost(post, false)}
                            hitSlop={10}
                          >
                            <Flag size={16} color={colors.inkMuted} />
                          </Pressable>
                        )}
                      </View>
                    </View>

                    {/* Foto com duplo toque para curtir */}
                    {imgUrl ? (
                      <Pressable
                        onPress={() => handleFeedPhotoTap(post)}
                        style={styles.feedPhotoWrap}
                      >
                        <Image
                          source={{ uri: imgUrl }}
                          style={styles.feedPhoto}
                          contentFit="cover"
                          cachePolicy="memory-disk"
                          transition={150}
                        />
                        {heartBurstPostId === post.id ? (
                          <Animated.View
                            pointerEvents="none"
                            style={[
                              styles.feedHeartBurst,
                              {
                                opacity: feedHeartAnim,
                                transform: [
                                  {
                                    scale: feedHeartAnim.interpolate({
                                      inputRange: [0, 1],
                                      outputRange: [0.45, 1.18],
                                    }),
                                  },
                                ],
                              },
                            ]}
                          >
                            <Heart size={82} color="#FFFFFF" fill="#F43F5E" />
                          </Animated.View>
                        ) : null}
                      </Pressable>
                    ) : null}

                    {/* Rodapé estilo Instagram: Curtir + Comentar + Reações unissex + Legenda + Comentários */}
                    <View style={styles.feedFooter}>
                      <View style={styles.igActionBar}>
                        <View style={styles.igActionLeft}>
                          <Pressable
                            onPress={() => handleReact(post.id, "HEART", false)}
                            hitSlop={8}
                            style={styles.igIconAction}
                          >
                            <Heart
                              size={24}
                              color={liked ? "#F43F5E" : colors.ink}
                              fill={liked ? "#F43F5E" : "transparent"}
                              strokeWidth={2.1}
                            />
                          </Pressable>

                          <Pressable
                            onPress={() => void openCommentsForPost(post)}
                            hitSlop={8}
                            style={styles.igIconAction}
                          >
                            <MessageCircle
                              size={23}
                              color={colors.ink}
                              strokeWidth={2.1}
                            />
                            {commentCount > 0 ? (
                              <Text
                                style={{
                                  color: colors.ink,
                                  fontSize: 13,
                                  fontWeight: "800",
                                }}
                              >
                                {commentCount}
                              </Text>
                            ) : null}
                          </Pressable>

                          {/* Reações rápidas unissex desenhadas (sem texto) */}
                          <View style={styles.igQuickReactions}>
                            {UNISEX_REACTIONS.filter((r) => r.key !== "HEART").map(
                              ({ key, tint }) => {
                                const active = post.myReaction === key;
                                return (
                                  <Pressable
                                    key={key}
                                    onPress={() => handleReact(post.id, key, false)}
                                    style={[
                                      styles.igQuickReactBtn,
                                      active && {
                                        backgroundColor: `${tint}26`,
                                        borderColor: tint,
                                      },
                                    ]}
                                  >
                                    <ReactionIcon type={key} size={19} />
                                  </Pressable>
                                );
                              }
                            )}
                          </View>
                        </View>

                        {expLabel ? (
                          <Text
                            style={{
                              color: colors.inkMuted,
                              fontSize: 10.5,
                              fontWeight: "700",
                            }}
                          >
                            {expLabel}
                          </Text>
                        ) : null}
                      </View>

                      {/* Contador de curtidas e reações */}
                      {totalReactions > 0 ? (
                        <View style={styles.igLikesSummaryRow}>
                          <View style={{ flexDirection: "row", alignItems: "center", gap: 2 }}>
                            {activeReactionTypes.map((r) => (
                              <ReactionIcon key={r.key} type={r.key} size={15} />
                            ))}
                          </View>
                          <Text
                            style={{
                              color: colors.ink,
                              fontSize: 13,
                              fontWeight: "800",
                            }}
                          >
                            {totalReactions === 1
                              ? "1 curtida"
                              : `${totalReactions} curtidas e reações`}
                          </Text>
                        </View>
                      ) : null}

                      {/* Legenda estilo Instagram com nome em negrito inline */}
                      {post.caption ? (
                        <Text style={{ color: colors.ink, fontSize: 13.5, lineHeight: 19 }}>
                          <Text style={{ fontWeight: "800" }}>{post.authorName} </Text>
                          {post.caption}
                        </Text>
                      ) : null}

                      {/* Link de comentários + barra rápida de adicionar comentário */}
                      {commentCount > 0 ? (
                        <Pressable
                          onPress={() => void openCommentsForPost(post)}
                          hitSlop={4}
                        >
                          <Text
                            style={{
                              color: colors.inkMuted,
                              fontSize: 13,
                              fontWeight: "600",
                            }}
                          >
                            {commentCount === 1
                              ? "Ver 1 comentário"
                              : `Ver todos os ${commentCount} comentários`}
                          </Text>
                        </Pressable>
                      ) : null}

                      <Pressable
                        onPress={() => void openCommentsForPost(post)}
                        style={styles.igQuickCommentRow}
                      >
                        <AvatarView
                          name={user?.fullName}
                          avatarUrl={user?.avatarUrl}
                          size={24}
                        />
                        <Text
                          style={{
                            color: colors.inkMuted,
                            fontSize: 12.5,
                            flex: 1,
                          }}
                        >
                          Adicione um comentário...
                        </Text>
                        <Text style={{ color: colors.inkMuted, fontSize: 11 }}>
                          {formatRelativeTime(post.createdAt)}
                        </Text>
                      </Pressable>
                    </View>
                  </View>
                );
              })
            )}
          </>
        ) : tab === "FRIENDS" ? (
          <>
            {/* My Friend Code */}
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
                SEU CÓDIGO DE AMIZADE
              </Text>
              <View style={styles.codeRow}>
                <Text
                  style={{
                    color: colors.ink,
                    fontSize: 22,
                    fontWeight: "900",
                    letterSpacing: 1.8,
                  }}
                >
                  {overview?.myFriendCode || "FIT-000000"}
                </Text>
                <Pressable
                  onPress={async () => {
                    if (!overview?.myFriendCode) return;
                    await Clipboard.setStringAsync(overview.myFriendCode);
                    setCodeCopied(true);
                    fitraaNative.vibrate("tap");
                    setTimeout(() => setCodeCopied(false), 2000);
                  }}
                  style={[styles.copyBtn, { backgroundColor: colors.accentSoft }]}
                >
                  <Copy size={14} color={colors.accent} />
                  <Text style={{ color: colors.accent, fontWeight: "800", fontSize: 12 }}>
                    {codeCopied ? "Copiado" : "Copiar"}
                  </Text>
                </Pressable>
              </View>
            </View>

            {/* Buscar por Nome, Código ou QR Code */}
            <View style={{ flexDirection: "row", gap: 8, alignItems: "center" }}>
              <View
                style={[
                  styles.searchWrap,
                  { flex: 1, backgroundColor: colors.surface, borderColor: colors.border },
                ]}
              >
                <Search size={17} color={colors.inkMuted} />
                <TextInput
                  value={searchQuery}
                  onChangeText={setSearchQuery}
                  placeholder="Buscar por nome ou código FIT-..."
                  placeholderTextColor={colors.inkMuted}
                  autoCapitalize="none"
                  style={{ flex: 1, color: colors.ink, fontSize: 14 }}
                />
                {searching ? (
                  <ActivityIndicator size="small" color={colors.accent} />
                ) : searchQuery.length > 0 ? (
                  <Pressable onPress={() => setSearchQuery("")}>
                    <X size={16} color={colors.inkMuted} />
                  </Pressable>
                ) : null}
              </View>
              <Pressable
                onPress={handleOpenQrScanner}
                style={[
                  styles.searchWrap,
                  {
                    width: 48,
                    paddingHorizontal: 0,
                    justifyContent: "center",
                    backgroundColor: colors.accentSoft,
                    borderColor: colors.accent,
                  },
                ]}
              >
                <QrCode size={19} color={colors.accent} />
              </Pressable>
            </View>

            {/^((FITRAA:)?FIT-[A-Z0-9]{4,}|[A-Z0-9]{6,8})$/i.test(searchQuery.trim()) &&
            searchResults.length === 0 &&
            !searching ? (
              <Pressable
                onPress={() => void handleAddByTypedCode()}
                disabled={actionBusy}
                style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
              >
                <UserPlus size={16} color={colors.onAccent} />
                <Text style={{ color: colors.onAccent, fontSize: 13.5, fontWeight: "800" }}>
                  Adicionar pelo código {searchQuery.trim().replace(/^FITRAA:/i, "").toUpperCase()}
                </Text>
              </Pressable>
            ) : null}

            {searchResults.length > 0 ? (
              <View
                style={[
                  styles.card,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
                  RESULTADOS DA BUSCA
                </Text>
                {searchResults.map((u) => (
                  <View key={u.userId} style={styles.personRow}>
                    <AvatarView name={u.fullName} avatarUrl={u.avatarUrl} size={42} />
                    <View style={{ flex: 1 }}>
                      <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "800" }}>
                        {u.fullName}
                      </Text>
                      <Text style={{ color: colors.inkMuted, fontSize: 11 }}>
                        {u.friendCode}
                      </Text>
                    </View>
                    {u.relationshipStatus === "NONE" ? (
                      <Pressable
                        onPress={() => handleSendFriendRequest(u.userId)}
                        style={[styles.miniPill, { backgroundColor: colors.accent }]}
                      >
                        <UserPlus size={14} color={colors.onAccent} />
                        <Text style={{ color: colors.onAccent, fontSize: 12, fontWeight: "800" }}>
                          Adicionar
                        </Text>
                      </Pressable>
                    ) : (
                      <Text style={{ color: colors.inkMuted, fontSize: 11, fontWeight: "700" }}>
                        {u.relationshipStatus === "FRIENDS"
                          ? "Amigo"
                          : u.relationshipStatus === "PENDING_SENT"
                            ? "Enviado"
                            : "Recebido"}
                      </Text>
                    )}
                  </View>
                ))}
              </View>
            ) : null}

            {/* Incoming Friend Requests */}
            {(overview?.incomingRequests?.length ?? 0) > 0 ? (
              <View
                style={[
                  styles.card,
                  { backgroundColor: colors.card, borderColor: colors.accent },
                ]}
              >
                <Text style={[styles.eyebrow, { color: colors.accent }]}>
                  PEDIDOS RECEBIDOS
                </Text>
                {overview!.incomingRequests.map((req) => (
                  <View key={req.friendshipId} style={styles.personRow}>
                    <AvatarView name={req.fullName} avatarUrl={req.avatarUrl} size={40} />
                    <Text
                      style={{ color: colors.ink, fontSize: 14, fontWeight: "800", flex: 1 }}
                    >
                      {req.fullName}
                    </Text>
                    <Pressable
                      onPress={() => handleRespondFriend(req.friendshipId, true)}
                      style={[styles.iconAction, { backgroundColor: colors.accent }]}
                    >
                      <Check size={16} color={colors.onAccent} />
                    </Pressable>
                    <Pressable
                      onPress={() => handleRespondFriend(req.friendshipId, false)}
                      style={[
                        styles.iconAction,
                        { backgroundColor: colors.surfaceAlt, borderWidth: 1, borderColor: colors.border },
                      ]}
                    >
                      <X size={16} color={colors.ink} />
                    </Pressable>
                  </View>
                ))}
              </View>
            ) : null}

            {/* Outgoing Friend Requests */}
            {(overview?.outgoingRequests?.length ?? 0) > 0 ? (
              <View
                style={[
                  styles.card,
                  { backgroundColor: colors.card, borderColor: colors.border },
                ]}
              >
                <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
                  PEDIDOS ENVIADOS
                </Text>
                {overview!.outgoingRequests.map((req) => (
                  <View key={req.friendshipId} style={styles.personRow}>
                    <AvatarView name={req.fullName} avatarUrl={req.avatarUrl} size={38} />
                    <Text
                      style={{ color: colors.ink, fontSize: 14, fontWeight: "700", flex: 1 }}
                    >
                      {req.fullName}
                    </Text>
                    <Pressable
                      onPress={() => handleCancelOutgoing(req.friendshipId)}
                      style={[
                        styles.miniPill,
                        { backgroundColor: colors.surfaceAlt, borderWidth: 1, borderColor: colors.border },
                      ]}
                    >
                      <Text style={{ color: colors.inkSecondary, fontSize: 11, fontWeight: "700" }}>
                        Cancelar
                      </Text>
                    </Pressable>
                  </View>
                ))}
              </View>
            ) : null}

            {/* Confirmed Friends */}
            <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
              SEUS AMIGOS ({overview?.friends?.length ?? 0})
            </Text>

            {(overview?.friends?.length ?? 0) === 0 ? (
              <View
                style={[
                  styles.card,
                  { backgroundColor: colors.card, borderColor: colors.border, alignItems: "center" },
                ]}
              >
                <Text style={{ color: colors.inkSecondary, fontSize: 13, textAlign: "center" }}>
                  Busque um amigo pelo nome, escaneie o QR Code ou compartilhe seu código {overview?.myFriendCode}.
                </Text>
              </View>
            ) : (
              overview!.friends.map((fr) => (
                <View
                  key={fr.friendshipId}
                  style={[
                    styles.card,
                    { backgroundColor: colors.card, borderColor: colors.border },
                  ]}
                >
                  <Pressable
                    onPress={() => handleOpenFriendProfile(fr.userId)}
                    style={styles.personRow}
                  >
                    <AvatarView
                      name={fr.fullName}
                      avatarUrl={fr.avatarUrl}
                      size={46}
                      ringColor={fr.trainedToday ? colors.success : undefined}
                    />
                    <View style={{ flex: 1 }}>
                      <Text style={{ color: colors.ink, fontSize: 15, fontWeight: "800" }}>
                        {fr.fullName}
                      </Text>
                      <Text style={{ color: colors.inkMuted, fontSize: 12, marginTop: 2 }}>
                        {fr.streakDays}d sequência · {fr.sharedStreakDays}d em dupla
                      </Text>
                    </View>
                    {fr.trainedToday ? (
                      <View
                        style={[
                          styles.donePill,
                          { backgroundColor: `${colors.success}1F` },
                        ]}
                      >
                        <Text style={{ color: colors.success, fontSize: 11, fontWeight: "800" }}>
                          Treinou hoje
                        </Text>
                      </View>
                    ) : null}
                  </Pressable>

                  <View style={{ flexDirection: "row", gap: 8 }}>
                    <Pressable
                      onPress={() => handleOpenFriendProfile(fr.userId)}
                      style={[
                        styles.smallBtn,
                        { backgroundColor: colors.surfaceAlt, borderWidth: 1, borderColor: colors.border },
                      ]}
                    >
                      <Text style={{ color: colors.ink, fontSize: 12, fontWeight: "700" }}>
                        Ver perfil
                      </Text>
                    </Pressable>
                    <Pressable
                      onPress={() => {
                        setJointTarget(fr);
                        setJointMode("SENDER_WORKOUT");
                        setJointNote("");
                      }}
                      style={[styles.smallBtn, { backgroundColor: colors.accent }]}
                    >
                      <Users size={13} color={colors.onAccent} />
                      <Text style={{ color: colors.onAccent, fontSize: 12, fontWeight: "800" }}>
                        Treinar junto
                      </Text>
                    </Pressable>
                    <Pressable
                      onPress={() => setRemoveFriendTarget(fr)}
                      style={[
                        styles.iconAction,
                        { backgroundColor: `${colors.danger}16`, borderWidth: 1, borderColor: `${colors.danger}44` },
                      ]}
                    >
                      <UserMinus size={15} color={colors.danger} />
                    </Pressable>
                  </View>
                </View>
              ))
            )}
          </>
        ) : (
          /* DUELS & LEADERBOARD TAB */
          <>
            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <View style={{ flexDirection: "row", alignItems: "center", gap: 8 }}>
                <Trophy size={16} color={colors.accent} />
                <Text style={[styles.eyebrow, { color: colors.ink }]}>
                  RANKING 28 DIAS
                </Text>
              </View>
              {(overview?.leaderboard ?? []).map((entry) => (
                <View
                  key={entry.userId}
                  style={[
                    styles.rankRow,
                    {
                      backgroundColor: entry.isMe ? colors.accentSoft : colors.canvas,
                      borderColor: entry.isMe ? colors.accent : colors.border,
                    },
                  ]}
                >
                  <Text style={{ color: colors.accent, fontWeight: "900", width: 26 }}>
                    #{entry.rank}
                  </Text>
                  <AvatarView name={entry.fullName} avatarUrl={entry.avatarUrl} size={34} />
                  <View style={{ flex: 1 }}>
                    <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "800" }}>
                      {entry.fullName} {entry.isMe ? "(Você)" : ""}
                    </Text>
                    <Text style={{ color: colors.inkMuted, fontSize: 11 }}>
                      {entry.completedWorkouts28d} treinos · {entry.streakDays}d sequência
                    </Text>
                  </View>
                  <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "900" }}>
                    {formatVolume(entry.totalVolumeKg)}
                  </Text>
                </View>
              ))}
            </View>

            <View
              style={[
                styles.card,
                { backgroundColor: colors.card, borderColor: colors.border },
              ]}
            >
              <View style={{ flexDirection: "row", alignItems: "center", gap: 8 }}>
                <Swords size={16} color={colors.accent} />
                <Text style={[styles.eyebrow, { color: colors.ink }]}>
                  DISPUTA POR EXERCÍCIO
                </Text>
              </View>
              {(overview?.exerciseDuels?.length ?? 0) === 0 ? (
                <Text style={{ color: colors.inkMuted, fontSize: 13 }}>
                  Quando você e seus amigos registrarem cargas no mesmo exercício, a disputa aparece aqui.
                </Text>
              ) : (
                overview!.exerciseDuels.map((duel) => (
                  <View
                    key={duel.exerciseId}
                    style={[
                      styles.duelBox,
                      { backgroundColor: colors.canvas, borderColor: colors.border },
                    ]}
                  >
                    <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "800" }}>
                      {duel.exerciseName}
                    </Text>
                    {duel.participants.map((p, idx) => (
                      <View key={p.userId} style={styles.duelRow}>
                        <Text
                          style={{
                            color: idx === 0 ? colors.accent : colors.inkSecondary,
                            fontWeight: "800",
                            fontSize: 13,
                            flex: 1,
                          }}
                        >
                          {idx + 1}. {p.fullName}
                        </Text>
                        <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "800" }}>
                          {p.bestWeightKg} kg x {p.repsAtBest}
                        </Text>
                      </View>
                    ))}
                  </View>
                ))
              )}
            </View>
          </>
        )}
      </ScrollView>
      </KeyboardAvoidingView>

      {/* Full-Screen Authentic Instagram-Style Story Viewer */}
      <Modal
        visible={Boolean(activeStory && activeStoryGroup && storySession)}
        transparent={false}
        animationType="fade"
        statusBarTranslucent
        onRequestClose={() => setStorySession(null)}
      >
        {activeStory && activeStoryGroup && storySession ? (
          <KeyboardAvoidingView
            behavior={Platform.OS === "ios" ? "padding" : undefined}
            style={[
              styles.storyModalSafe,
              {
                paddingTop: Math.max(insets.top, 24),
                paddingBottom: Math.max(insets.bottom, 10),
              },
            ]}
          >
            {/* Card principal do Story (9:16 com barra superior sobreposta sobre a foto, estilo Instagram) */}
            <View style={styles.storyMediaWrap}>
              {resolveMediaUrl(activeStory.mediaUrl) ? (
                <Image
                  source={{ uri: resolveMediaUrl(activeStory.mediaUrl)! }}
                  style={StyleSheet.absoluteFill}
                  contentFit="cover"
                  cachePolicy="memory"
                />
              ) : null}

              {/* Zonas de toque: esquerda 32% volta, direita 68% avança, segurar pausa */}
              <View style={styles.tapZones}>
                <Pressable
                  style={{ flex: 0.32 }}
                  onPressIn={handleStoryTouchStart}
                  onPressOut={() => handleStoryTouchEnd("LEFT")}
                />
                <Pressable
                  style={{ flex: 0.68 }}
                  onPressIn={handleStoryTouchStart}
                  onPressOut={() => handleStoryTouchEnd("RIGHT")}
                />
              </View>

              {/* Gradiente superior + barras cronometradas + foto e nome do usuário */}
              <LinearGradient
                pointerEvents="box-none"
                colors={["rgba(0,0,0,0.72)", "rgba(0,0,0,0.22)", "transparent"]}
                style={[styles.storyTopOverlay, storyHolding && { opacity: 0.25 }]}
              >
                {/* Barras divididas por quantidade de stories do perfil, carregando ao longo de 6s */}
                <View style={styles.storyBars}>
                  {activeStoryGroup.stories.map((st, idx) => {
                    const isDone = idx < storySession.slideIdx;
                    const isCurrent = idx === storySession.slideIdx;
                    return (
                      <View key={st.id} style={styles.storyBarTrack}>
                        {isDone ? (
                          <View style={[styles.storyBarFill, { width: "100%" }]} />
                        ) : isCurrent ? (
                          <Animated.View
                            style={[
                              styles.storyBarFill,
                              {
                                width: storyProgressAnim.interpolate({
                                  inputRange: [0, 1],
                                  outputRange: ["0%", "100%"],
                                }),
                              },
                            ]}
                          />
                        ) : null}
                      </View>
                    );
                  })}
                </View>

                {/* Foto + nome + tempo + ações no topo */}
                <View style={styles.storyTop}>
                  <Pressable
                    onPress={() => {
                      if (!activeStory.isMine) {
                        const targetUid = activeStory.userId;
                        setStorySession(null);
                        setTimeout(() => void handleOpenFriendProfile(targetUid), 90);
                      }
                    }}
                    style={{ flexDirection: "row", alignItems: "center", gap: 10, flex: 1 }}
                  >
                    <AvatarView
                      name={activeStory.authorName}
                      avatarUrl={activeStory.authorAvatarUrl}
                      size={36}
                      ringColor="rgba(255,255,255,0.85)"
                    />
                    <View style={{ flex: 1 }}>
                      <View style={{ flexDirection: "row", alignItems: "center", gap: 6 }}>
                        <Text
                          style={styles.storyHeaderName}
                          numberOfLines={1}
                        >
                          {activeStory.isMine ? "Seu story" : activeStory.authorName}
                        </Text>
                        <Text style={styles.storyHeaderTime}>
                          {formatShortStoryAgo(activeStory.createdAt, nowMs)}
                        </Text>
                      </View>
                      <Text style={styles.storyHeaderSub} numberOfLines={1}>
                        {activeStory.workoutTitle
                          ? `${activeStory.workoutTitle} · `
                          : ""}
                        {activeStory.streakDays}d sequência ·{" "}
                        {formatStoryRemaining(activeStory, nowMs) ?? "24h"}
                      </Text>
                    </View>
                  </Pressable>

                  <View style={{ flexDirection: "row", alignItems: "center", gap: 14 }}>
                    {activeStory.isMine ? (
                      <Pressable
                        onPress={() => {
                          const target = activeStory;
                          setStorySession(null);
                          setTimeout(() => setDeletePostTarget(target), 80);
                        }}
                        hitSlop={10}
                      >
                        <Trash2 size={19} color="#FCA5A5" />
                      </Pressable>
                    ) : (
                      <Pressable
                        onPress={() => openReportForPost(activeStory, true)}
                        hitSlop={10}
                      >
                        <Flag size={18} color="#FCA5A5" />
                      </Pressable>
                    )}
                    <Pressable onPress={() => setStorySession(null)} hitSlop={10}>
                      <X size={24} color="#FFFFFF" />
                    </Pressable>
                  </View>
                </View>
              </LinearGradient>

              {/* Legenda sobreposta na base da foto (quando existe) */}
              {activeStory.caption ? (
                <LinearGradient
                  pointerEvents="none"
                  colors={["transparent", "rgba(0,0,0,0.68)"]}
                  style={[
                    styles.storyCaptionOverlay,
                    storyHolding && { opacity: 0.25 },
                  ]}
                >
                  <Text style={styles.storyCaptionText}>{activeStory.caption}</Text>
                </LinearGradient>
              ) : null}

              {/* Toast discreto ao enviar resposta rápida */}
              {storyReplyToast ? (
                <View pointerEvents="none" style={styles.storyToastPill}>
                  <Text style={{ color: "#FFFFFF", fontSize: 12.5, fontWeight: "800" }}>
                    {storyReplyToast}
                  </Text>
                </View>
              ) : null}

              {/* Floating drawn reaction burst overlay (somente desenho, sem texto) */}
              {storyBurst ? (
                <Animated.View
                  pointerEvents="none"
                  style={[
                    styles.storyBurstOverlay,
                    {
                      opacity: burstAnim.interpolate({
                        inputRange: [0, 0.2, 0.78, 1],
                        outputRange: [0, 1, 1, 0],
                      }),
                      transform: [
                        {
                          translateY: burstAnim.interpolate({
                            inputRange: [0, 1],
                            outputRange: [24, -86],
                          }),
                        },
                        {
                          scale: burstAnim.interpolate({
                            inputRange: [0, 0.28, 1],
                            outputRange: [0.55, 1.25, 1.0],
                          }),
                        },
                      ],
                    },
                  ]}
                >
                  <ReactionIcon type={storyBurst.type} size={68} />
                </Animated.View>
              ) : null}
            </View>

            {/* Barra inferior estilo Instagram: reações unissex + campo de resposta + curtir + comentários */}
            <View style={[styles.storyBottom, storyHolding && { opacity: 0.3 }]}>
              <View style={styles.storyUnisexBar}>
                {UNISEX_REACTIONS.map(({ key, tint }) => {
                  const active = activeStory.myReaction === key;
                  const count = activeStory.reactionCounts?.[key] ?? 0;
                  return (
                    <Pressable
                      key={key}
                      onPress={() => handleReact(activeStory.id, key, true)}
                      style={[
                        styles.storyIconReactBtn,
                        active && {
                          backgroundColor: `${tint}44`,
                          borderColor: tint,
                        },
                      ]}
                    >
                      <ReactionIcon type={key} size={23} />
                      {count > 0 ? (
                        <View
                          style={[
                            styles.storyReactCountDot,
                            { backgroundColor: active ? tint : "rgba(24,24,27,0.9)" },
                          ]}
                        >
                          <Text style={{ color: "#FFFFFF", fontSize: 9.5, fontWeight: "900" }}>
                            {count}
                          </Text>
                        </View>
                      ) : null}
                    </Pressable>
                  );
                })}
              </View>

              <View style={styles.igStoryReplyRow}>
                <View style={styles.igStoryInputPill}>
                  <TextInput
                    value={storyQuickReply}
                    onChangeText={setStoryQuickReply}
                    onFocus={() => setStoryQuickReplyFocused(true)}
                    onBlur={() => setStoryQuickReplyFocused(false)}
                    placeholder="Enviar comentário..."
                    placeholderTextColor="rgba(255,255,255,0.68)"
                    maxLength={280}
                    returnKeyType="send"
                    onSubmitEditing={() => void handleSendStoryQuickReply()}
                    style={styles.igStoryTextInput}
                  />
                  {storyQuickReply.trim().length > 0 ? (
                    <Pressable
                      onPress={() => void handleSendStoryQuickReply()}
                      disabled={sendingStoryReply}
                      hitSlop={8}
                    >
                      {sendingStoryReply ? (
                        <ActivityIndicator size="small" color="#FFFFFF" />
                      ) : (
                        <Send size={17} color="#FFFFFF" />
                      )}
                    </Pressable>
                  ) : null}
                </View>

                <Pressable
                  onPress={() => handleReact(activeStory.id, "HEART", true)}
                  hitSlop={8}
                  style={styles.igStorySideIcon}
                >
                  <Heart
                    size={24}
                    color={activeStory.myReaction === "HEART" ? "#F43F5E" : "#FFFFFF"}
                    fill={activeStory.myReaction === "HEART" ? "#F43F5E" : "transparent"}
                  />
                </Pressable>

                <Pressable
                  onPress={() => void openCommentsForPost(activeStory, storySession)}
                  hitSlop={8}
                  style={styles.igStorySideIcon}
                >
                  <MessageCircle size={23} color="#FFFFFF" />
                  {(activeStory.commentCount ?? 0) > 0 ? (
                    <View style={styles.igStoryCommentBadge}>
                      <Text style={{ color: "#FFFFFF", fontSize: 9.5, fontWeight: "900" }}>
                        {activeStory.commentCount}
                      </Text>
                    </View>
                  ) : null}
                </Pressable>
              </View>
            </View>
          </KeyboardAvoidingView>
        ) : null}
      </Modal>

      {/* Gallery Feed Post Modal */}
      <AppSheetModal
        visible={Boolean(galleryPreviewUri)}
        onClose={() => setGalleryPreviewUri(null)}
        title="Publicar no feed"
        subtitle="Visível apenas para seus amigos"
      >
        {galleryPreviewUri ? (
          <View style={{ gap: 14 }}>
            <Image
              source={{ uri: galleryPreviewUri }}
              style={styles.galleryPreviewImg}
              contentFit="cover"
            />
            <TextInput
              value={galleryCaption}
              onChangeText={setGalleryCaption}
              placeholder="Como foi o treino de hoje?"
              placeholderTextColor={colors.inkMuted}
              maxLength={220}
              style={[
                styles.modalInput,
                {
                  backgroundColor: colors.canvas,
                  borderColor: colors.border,
                  color: colors.ink,
                },
              ]}
            />
            <Pressable
              onPress={handlePublishGalleryFeed}
              disabled={postingGallery}
              style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
            >
              {postingGallery ? (
                <ActivityIndicator size="small" color={colors.onAccent} />
              ) : (
                <>
                  <Send size={16} color={colors.onAccent} />
                  <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
                    Publicar foto
                  </Text>
                </>
              )}
            </Pressable>
          </View>
        ) : null}
      </AppSheetModal>

      {/* Friend Profile Modal */}
      <AppSheetModal
        visible={Boolean(friendProfile) || loadingProfile}
        onClose={() => setFriendProfile(null)}
        title={friendProfile?.fullName || "Perfil do amigo"}
        subtitle={friendProfile?.friendCode}
      >
        {loadingProfile ? (
          <ActivityIndicator size="small" color={colors.accent} style={{ padding: 20 }} />
        ) : friendProfile ? (
          <View style={{ gap: 14 }}>
            <View style={{ flexDirection: "row", alignItems: "center", gap: 12 }}>
              <AvatarView
                name={friendProfile.fullName}
                avatarUrl={friendProfile.avatarUrl}
                size={60}
                ringColor={colors.accent}
              />
              <View style={{ flex: 1 }}>
                <Text style={{ color: colors.ink, fontSize: 17, fontWeight: "900" }}>
                  {friendProfile.fullName}
                </Text>
                <Text style={{ color: colors.inkSecondary, fontSize: 12, marginTop: 2 }}>
                  {friendProfile.activeSplitName || "Sem rotina ativa"}
                </Text>
                <Text style={{ color: colors.inkMuted, fontSize: 12 }}>
                  {friendProfile.fitnessLevel
                    ? formatFitnessLevel(friendProfile.fitnessLevel as never)
                    : ""}{" "}
                  {friendProfile.primaryGoal
                    ? `· ${formatGoal(friendProfile.primaryGoal as never)}`
                    : ""}
                </Text>
              </View>
            </View>

            <View style={styles.profileStatsRow}>
              <View
                style={[
                  styles.profileStatBox,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <Text style={{ color: colors.accent, fontSize: 18, fontWeight: "900" }}>
                  {friendProfile.streakDays}d
                </Text>
                <Text style={{ color: colors.inkMuted, fontSize: 11 }}>Sequência</Text>
              </View>
              <View
                style={[
                  styles.profileStatBox,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <Text style={{ color: colors.ink, fontSize: 18, fontWeight: "900" }}>
                  {friendProfile.sharedStreakDays}d
                </Text>
                <Text style={{ color: colors.inkMuted, fontSize: 11 }}>Em dupla</Text>
              </View>
              <View
                style={[
                  styles.profileStatBox,
                  { backgroundColor: colors.canvas, borderColor: colors.border },
                ]}
              >
                <Text style={{ color: colors.ink, fontSize: 18, fontWeight: "900" }}>
                  {friendProfile.totalWorkoutsCompleted}
                </Text>
                <Text style={{ color: colors.inkMuted, fontSize: 11 }}>Treinos</Text>
              </View>
            </View>

            {friendProfile.topExercises.length > 0 ? (
              <View style={{ gap: 6 }}>
                <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
                  PRINCIPAIS CARGAS
                </Text>
                {friendProfile.topExercises.slice(0, 5).map((ex) => (
                  <View
                    key={ex.exerciseId}
                    style={[
                      styles.prRow,
                      { backgroundColor: colors.canvas, borderColor: colors.border },
                    ]}
                  >
                    <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "700", flex: 1 }}>
                      {ex.exerciseName}
                    </Text>
                    <Text style={{ color: colors.accent, fontSize: 13, fontWeight: "900" }}>
                      {ex.bestWeightKg} kg x {ex.repsAtBest}
                    </Text>
                  </View>
                ))}
              </View>
            ) : null}
          </View>
        ) : null}
      </AppSheetModal>

      {/* Joint Workout Invite Modal */}
      <AppSheetModal
        visible={Boolean(jointTarget)}
        onClose={() => setJointTarget(null)}
        title={`Treinar com ${jointTarget?.fullName || ""}`}
        subtitle="Escolha qual treino vocês farão juntos hoje"
        centered
      >
        <View style={{ gap: 10 }}>
          {(
            [
              { key: "SENDER_WORKOUT", label: "Meu treino de hoje" },
              { key: "RECEIVER_WORKOUT", label: "Treino do meu amigo" },
              { key: "HYBRID", label: "Treino híbrido (combinado)" },
            ] as { key: JointWorkoutMode; label: string }[]
          ).map((opt) => {
            const active = jointMode === opt.key;
            return (
              <Pressable
                key={opt.key}
                onPress={() => setJointMode(opt.key)}
                style={[
                  styles.modeOption,
                  {
                    backgroundColor: active ? colors.accentSoft : colors.canvas,
                    borderColor: active ? colors.accent : colors.border,
                  },
                ]}
              >
                <Text
                  style={{
                    color: active ? colors.accent : colors.ink,
                    fontWeight: "800",
                    fontSize: 14,
                  }}
                >
                  {opt.label}
                </Text>
              </Pressable>
            );
          })}

          <TextInput
            value={jointNote}
            onChangeText={setJointNote}
            placeholder="Horário ou academia (opcional)"
            placeholderTextColor={colors.inkMuted}
            style={[
              styles.modalInput,
              {
                backgroundColor: colors.canvas,
                borderColor: colors.border,
                color: colors.ink,
              },
            ]}
          />

          <Pressable
            onPress={handleSendJointInvite}
            disabled={sendingJoint}
            style={[styles.primaryBtn, { backgroundColor: colors.accent }]}
          >
            {sendingJoint ? (
              <ActivityIndicator size="small" color={colors.onAccent} />
            ) : (
              <Text style={{ color: colors.onAccent, fontWeight: "800", fontSize: 14 }}>
                Enviar convite
              </Text>
            )}
          </Pressable>
        </View>
      </AppSheetModal>

      {/* Comments Sheet (Stories & Feed) */}
      <AppSheetModal
        visible={Boolean(commentPost)}
        onClose={closeCommentsModal}
        title="Comentários"
        subtitle={
          commentPost
            ? `${commentPost.authorName} · ${commentPost.postType === "STORY" ? "Story" : "Feed"}`
            : undefined
        }
      >
        <View style={{ gap: 12 }}>
          {commentError ? (
            <View
              style={[
                styles.banner,
                { backgroundColor: `${colors.danger}18`, borderColor: `${colors.danger}55` },
              ]}
            >
              <Text style={{ color: colors.danger, fontSize: 12.5, fontWeight: "700", flex: 1 }}>
                {commentError}
              </Text>
            </View>
          ) : null}

          {loadingComments ? (
            <ActivityIndicator color={colors.accent} style={{ paddingVertical: 20 }} />
          ) : comments.length === 0 ? (
            <Text style={{ color: colors.inkMuted, fontSize: 13, textAlign: "center", paddingVertical: 14 }}>
              Nenhum comentário ainda. Seja o primeiro a incentivar!
            </Text>
          ) : (
            <View style={{ gap: 10 }}>
              {comments.map((c) => (
                <View
                  key={c.id}
                  style={[
                    styles.commentItem,
                    { backgroundColor: colors.canvas, borderColor: colors.border },
                  ]}
                >
                  <AvatarView
                    name={c.authorName}
                    avatarUrl={c.authorAvatarUrl}
                    size={32}
                  />
                  <View style={{ flex: 1, gap: 2 }}>
                    <View style={{ flexDirection: "row", alignItems: "center", gap: 6 }}>
                      <Text style={{ color: colors.ink, fontSize: 12.5, fontWeight: "800" }}>
                        {c.authorName}
                      </Text>
                      <Text style={{ color: colors.inkMuted, fontSize: 10.5 }}>
                        {formatRelativeTime(c.createdAt)}
                      </Text>
                    </View>
                    <Text style={{ color: colors.inkSecondary, fontSize: 13, lineHeight: 18 }}>
                      {c.content}
                    </Text>
                  </View>
                  {c.isMine || commentPost?.isMine ? (
                    <Pressable
                      onPress={() => void handleDeleteComment(c.id)}
                      hitSlop={10}
                    >
                      <Trash2 size={14} color={colors.inkMuted} />
                    </Pressable>
                  ) : null}
                </View>
              ))}
            </View>
          )}

          <View style={{ flexDirection: "row", gap: 8, alignItems: "center", marginTop: 4 }}>
            <TextInput
              value={commentDraft}
              onChangeText={setCommentDraft}
              placeholder="Escreva um comentário..."
              placeholderTextColor={colors.inkMuted}
              maxLength={320}
              style={[
                styles.modalInput,
                {
                  flex: 1,
                  backgroundColor: colors.canvas,
                  borderColor: colors.border,
                  color: colors.ink,
                },
              ]}
            />
            <Pressable
              onPress={handleSendComment}
              disabled={sendingComment || !commentDraft.trim()}
              style={[
                styles.sendSquareBtn,
                {
                  backgroundColor: commentDraft.trim() ? colors.accent : colors.surfaceAlt,
                  opacity: sendingComment ? 0.6 : 1,
                },
              ]}
            >
              {sendingComment ? (
                <ActivityIndicator size="small" color={colors.onAccent} />
              ) : (
                <Send
                  size={16}
                  color={commentDraft.trim() ? colors.onAccent : colors.inkMuted}
                />
              )}
            </Pressable>
          </View>
        </View>
      </AppSheetModal>

      {/* Report Ticket Modal (sends image + caption + ticket text to support) */}
      <AppSheetModal
        visible={Boolean(reportTarget)}
        onClose={() => {
          if (!sendingReport) setReportTarget(null);
        }}
        title="Reportar publicação"
        subtitle="Enviaremos a imagem, a legenda e seu relato via ticket ao suporte"
        centered
      >
        {reportTarget ? (
          <View style={{ gap: 12 }}>
            <View
              style={[
                styles.reportPreviewBox,
                { backgroundColor: colors.canvas, borderColor: colors.border },
              ]}
            >
              {resolveMediaUrl(reportTarget.mediaUrl) ? (
                <Image
                  source={{ uri: resolveMediaUrl(reportTarget.mediaUrl)! }}
                  style={styles.reportThumb}
                  contentFit="cover"
                />
              ) : null}
              <View style={{ flex: 1, gap: 2 }}>
                <Text style={{ color: colors.ink, fontSize: 13, fontWeight: "800" }}>
                  {reportTarget.authorName} ·{" "}
                  {reportTarget.postType === "STORY" ? "Story" : "Post no Feed"}
                </Text>
                <Text
                  style={{ color: colors.inkSecondary, fontSize: 12 }}
                  numberOfLines={2}
                >
                  {reportTarget.caption || "(Sem legenda na imagem)"}
                </Text>
              </View>
            </View>

            {reportError ? (
              <Text style={{ color: colors.danger, fontSize: 12.5, fontWeight: "700" }}>
                {reportError}
              </Text>
            ) : null}

            <Text style={[styles.eyebrow, { color: colors.inkMuted }]}>
              Motivo da denúncia
            </Text>
            <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 7 }}>
              {REPORT_REASONS.map((r) => {
                const active = reportReason === r.key;
                return (
                  <Pressable
                    key={r.key}
                    onPress={() => setReportReason(r.key)}
                    style={[
                      styles.reportReasonChip,
                      {
                        backgroundColor: active ? colors.accentSoft : colors.canvas,
                        borderColor: active ? colors.accent : colors.border,
                      },
                    ]}
                  >
                    <Text
                      style={{
                        color: active ? colors.accent : colors.ink,
                        fontSize: 12,
                        fontWeight: "700",
                      }}
                    >
                      {r.label}
                    </Text>
                  </Pressable>
                );
              })}
            </View>

            <TextInput
              value={reportText}
              onChangeText={setReportText}
              placeholder="Descreva o problema encontrado nesta publicação (mín. 8 caracteres)..."
              placeholderTextColor={colors.inkMuted}
              multiline
              maxLength={1000}
              style={[
                styles.reportTextarea,
                {
                  backgroundColor: colors.canvas,
                  borderColor: colors.border,
                  color: colors.ink,
                },
              ]}
            />

            <View style={{ flexDirection: "row", alignItems: "center", justifyContent: "space-between", gap: 10 }}>
              <Text style={{ color: colors.inkSecondary, fontSize: 12.5, fontWeight: "600", flex: 1 }}>
                Ocultar esta publicação imediatamente para mim
              </Text>
              <Switch
                value={reportHide}
                onValueChange={setReportHide}
                trackColor={{ false: colors.border, true: colors.accent }}
                thumbColor="#FFFFFF"
              />
            </View>

            <Pressable
              onPress={handleSubmitReport}
              disabled={sendingReport}
              style={[
                styles.primaryBtn,
                { backgroundColor: colors.danger, opacity: sendingReport ? 0.65 : 1 },
              ]}
            >
              {sendingReport ? (
                <ActivityIndicator size="small" color="#FFFFFF" />
              ) : (
                <>
                  <Flag size={15} color="#FFFFFF" />
                  <Text style={{ color: "#FFFFFF", fontWeight: "800", fontSize: 14 }}>
                    Enviar ticket de denúncia
                  </Text>
                </>
              )}
            </Pressable>
          </View>
        ) : null}
      </AppSheetModal>

      <ConfirmDialog
        visible={Boolean(removeFriendTarget)}
        title="Remover amigo"
        message={`Deseja remover ${removeFriendTarget?.fullName || ""} da sua lista de amigos?`}
        confirmLabel="Remover"
        destructive
        busy={actionBusy}
        onConfirm={handleRemoveFriend}
        onCancel={() => setRemoveFriendTarget(null)}
      />

      <ConfirmDialog
        visible={Boolean(deletePostTarget)}
        title="Excluir publicação"
        message="Esta foto será removida do feed e dos stories."
        confirmLabel="Excluir"
        destructive
        busy={actionBusy}
        onConfirm={handleDeletePost}
        onCancel={() => setDeletePostTarget(null)}
      />

      {/* Leitor de QR Code para adicionar amigo */}
      <Modal
        visible={qrScannerOpen}
        animationType="slide"
        statusBarTranslucent
        onRequestClose={() => setQrScannerOpen(false)}
      >
        <View
          style={{
            flex: 1,
            backgroundColor: "#000000",
            paddingTop: Math.max(insets.top, 26),
            paddingBottom: Math.max(insets.bottom, 16),
          }}
        >
          <View
            style={{
              flexDirection: "row",
              alignItems: "center",
              justifyContent: "space-between",
              paddingHorizontal: 16,
              paddingVertical: 14,
            }}
          >
            <Text style={{ color: "#FFFFFF", fontSize: 17, fontWeight: "800" }}>
              Escanear QR Code do amigo
            </Text>
            <Pressable onPress={() => setQrScannerOpen(false)} hitSlop={12}>
              <X size={24} color="#FFFFFF" />
            </Pressable>
          </View>
          <View style={{ flex: 1, overflow: "hidden", borderRadius: 20, margin: 16 }}>
            <CameraView
              style={StyleSheet.absoluteFill}
              facing="back"
              barcodeScannerSettings={{ barcodeTypes: ["qr"] }}
              onBarcodeScanned={
                qrScannerOpen
                  ? ({ data }) => void handleQrBarcodeScanned(data)
                  : undefined
              }
            />
          </View>
          <Text
            style={{
              color: "#D4D4D8",
              fontSize: 13,
              textAlign: "center",
              paddingHorizontal: 24,
              paddingBottom: 16,
            }}
          >
            Aponte a câmera para o QR Code na aba Perfil → Convite do seu amigo.
          </Text>
        </View>
      </Modal>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1 },
  header: {
    paddingHorizontal: 18,
    paddingTop: 12,
    paddingBottom: 14,
    borderBottomWidth: StyleSheet.hairlineWidth,
    gap: 12,
  },
  headerTop: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
  },
  headerTitle: { fontSize: 22, fontWeight: "900" },
  headerActions: { flexDirection: "row", gap: 8 },
  camPill: {
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
    paddingHorizontal: 12,
    height: 36,
    borderRadius: 12,
  },
  segmentWrap: {
    flexDirection: "row",
    borderRadius: 14,
    borderWidth: 1,
    padding: 4,
    gap: 4,
  },
  segmentBtn: {
    flex: 1,
    height: 36,
    borderRadius: 10,
    alignItems: "center",
    justifyContent: "center",
  },
  scroll: { padding: 16, paddingBottom: 34, gap: 14 },
  banner: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
    padding: 12,
    borderRadius: 14,
    borderWidth: 1,
  },
  storiesRow: { gap: 14, paddingVertical: 4 },
  storyItem: { width: 72, alignItems: "center", gap: 5 },
  addStoryWrap: { position: "relative" },
  igStoryRingOuter: {
    width: 68,
    height: 68,
    borderRadius: 34,
    padding: 2.5,
    alignItems: "center",
    justifyContent: "center",
  },
  igStoryRingGap: {
    width: 63,
    height: 63,
    borderRadius: 31.5,
    alignItems: "center",
    justifyContent: "center",
  },
  igStoryRingSeen: {
    width: 68,
    height: 68,
    borderRadius: 34,
    borderWidth: 2,
    alignItems: "center",
    justifyContent: "center",
  },
  igStoryNoRing: {
    width: 68,
    height: 68,
    borderRadius: 34,
    alignItems: "center",
    justifyContent: "center",
  },
  igMiniRingOuter: {
    width: 40,
    height: 40,
    borderRadius: 20,
    padding: 2,
    alignItems: "center",
    justifyContent: "center",
  },
  igMiniRingGap: {
    width: 36,
    height: 36,
    borderRadius: 18,
    alignItems: "center",
    justifyContent: "center",
  },
  addPlusBadge: {
    position: "absolute",
    bottom: 0,
    right: 0,
    width: 22,
    height: 22,
    borderRadius: 11,
    borderWidth: 2,
    alignItems: "center",
    justifyContent: "center",
  },
  storyCountBadge: {
    position: "absolute",
    top: -1,
    right: -1,
    minWidth: 20,
    height: 20,
    borderRadius: 10,
    borderWidth: 2,
    paddingHorizontal: 4,
    alignItems: "center",
    justifyContent: "center",
  },
  storyName: { fontSize: 11.5, fontWeight: "700" },
  jointCard: { borderRadius: 18, borderWidth: 1, padding: 14, gap: 8 },
  composerCard: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
    padding: 12,
    borderRadius: 18,
    borderWidth: 1,
  },
  composerBtn: {
    width: 40,
    height: 40,
    borderRadius: 12,
    alignItems: "center",
    justifyContent: "center",
  },
  emptyCard: {
    borderRadius: 20,
    borderWidth: 1,
    padding: 26,
    alignItems: "center",
    gap: 10,
  },
  feedCard: {
    borderRadius: 22,
    borderWidth: 1,
    overflow: "hidden",
  },
  feedHeader: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    paddingHorizontal: 14,
    paddingVertical: 11,
  },
  feedAuthor: { flexDirection: "row", alignItems: "center", gap: 10, flex: 1 },
  streakTag: {
    flexDirection: "row",
    alignItems: "center",
    gap: 4,
    paddingHorizontal: 9,
    paddingVertical: 4,
    borderRadius: 999,
  },
  feedPhotoWrap: {
    width: "100%",
    position: "relative",
    backgroundColor: "#111114",
  },
  feedPhoto: {
    width: "100%",
    aspectRatio: 4 / 5,
    backgroundColor: "#111114",
  },
  feedHeartBurst: {
    ...StyleSheet.absoluteFillObject,
    alignItems: "center",
    justifyContent: "center",
  },
  feedFooter: { paddingHorizontal: 14, paddingTop: 10, paddingBottom: 13, gap: 8 },
  igActionBar: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    gap: 8,
  },
  igActionLeft: {
    flexDirection: "row",
    alignItems: "center",
    gap: 14,
    flex: 1,
  },
  igIconAction: {
    flexDirection: "row",
    alignItems: "center",
    gap: 5,
  },
  igQuickReactions: {
    flexDirection: "row",
    alignItems: "center",
    gap: 4,
    marginLeft: 2,
  },
  igQuickReactBtn: {
    width: 30,
    height: 30,
    borderRadius: 15,
    borderWidth: 1,
    borderColor: "transparent",
    alignItems: "center",
    justifyContent: "center",
  },
  igLikesSummaryRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
  },
  igQuickCommentRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 9,
    paddingTop: 2,
  },
  reactionRow: { flexDirection: "row", gap: 8 },
  reactionScrollRow: { gap: 7, paddingVertical: 1 },
  unisexReactRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    gap: 6,
  },
  unisexFeedBtn: {
    flex: 1,
    height: 38,
    borderRadius: 12,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 4,
  },
  storyUnisexBar: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    gap: 8,
    marginBottom: 10,
  },
  storyIconReactBtn: {
    flex: 1,
    height: 46,
    borderRadius: 23,
    borderWidth: 1.2,
    borderColor: "rgba(255,255,255,0.22)",
    backgroundColor: "rgba(255,255,255,0.12)",
    alignItems: "center",
    justifyContent: "center",
    position: "relative",
  },
  storyReactCountDot: {
    position: "absolute",
    top: -5,
    right: -3,
    minWidth: 18,
    height: 18,
    borderRadius: 9,
    paddingHorizontal: 4,
    alignItems: "center",
    justifyContent: "center",
    borderWidth: 1,
    borderColor: "rgba(255,255,255,0.45)",
  },
  reactionPillBtn: {
    height: 35,
    paddingHorizontal: 11,
    borderRadius: 10,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 5,
  },
  commentTriggerRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 8,
    borderRadius: 12,
    borderWidth: 1,
    paddingHorizontal: 12,
    paddingVertical: 10,
  },
  commentItem: {
    flexDirection: "row",
    alignItems: "flex-start",
    gap: 10,
    borderRadius: 13,
    borderWidth: 1,
    padding: 10,
  },
  sendSquareBtn: {
    width: 48,
    height: 48,
    borderRadius: 14,
    alignItems: "center",
    justifyContent: "center",
  },
  reportPreviewBox: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
    borderRadius: 14,
    borderWidth: 1,
    padding: 10,
  },
  reportThumb: {
    width: 52,
    height: 52,
    borderRadius: 10,
    backgroundColor: "#111114",
  },
  reportReasonChip: {
    borderRadius: 10,
    borderWidth: 1,
    paddingHorizontal: 11,
    paddingVertical: 8,
  },
  reportTextarea: {
    minHeight: 88,
    borderRadius: 14,
    borderWidth: 1,
    paddingHorizontal: 13,
    paddingVertical: 10,
    fontSize: 13.5,
    textAlignVertical: "top",
  },
  reactionBtn: {
    flex: 1,
    height: 36,
    borderRadius: 10,
    borderWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 5,
  },
  card: { borderRadius: 18, borderWidth: 1, padding: 16, gap: 10 },
  eyebrow: { fontSize: 12.5, fontWeight: "700" },
  codeRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
  },
  copyBtn: {
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
    paddingHorizontal: 12,
    paddingVertical: 8,
    borderRadius: 10,
  },
  searchWrap: {
    height: 48,
    borderRadius: 14,
    borderWidth: 1,
    paddingHorizontal: 14,
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
  },
  personRow: { flexDirection: "row", alignItems: "center", gap: 10 },
  miniPill: {
    flexDirection: "row",
    alignItems: "center",
    gap: 5,
    paddingHorizontal: 12,
    height: 34,
    borderRadius: 10,
  },
  iconAction: {
    width: 36,
    height: 36,
    borderRadius: 10,
    alignItems: "center",
    justifyContent: "center",
  },
  donePill: { paddingHorizontal: 10, paddingVertical: 5, borderRadius: 999 },
  smallBtn: {
    flex: 1,
    height: 36,
    borderRadius: 10,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 5,
  },
  rankRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
    padding: 10,
    borderRadius: 14,
    borderWidth: 1,
  },
  duelBox: { borderRadius: 14, borderWidth: 1, padding: 12, gap: 6 },
  duelRow: { flexDirection: "row", alignItems: "center", justifyContent: "space-between" },
  storyModalSafe: { flex: 1, backgroundColor: "#000000" },
  storyTopOverlay: {
    position: "absolute",
    top: 0,
    left: 0,
    right: 0,
    paddingTop: 10,
    paddingBottom: 22,
    zIndex: 4,
  },
  storyBars: {
    flexDirection: "row",
    gap: 4,
    paddingHorizontal: 10,
  },
  storyBarTrack: {
    flex: 1,
    height: 2.5,
    borderRadius: 2,
    backgroundColor: "rgba(255,255,255,0.34)",
    overflow: "hidden",
  },
  storyBarFill: {
    height: "100%",
    borderRadius: 2,
    backgroundColor: "#FFFFFF",
  },
  storyTop: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    paddingHorizontal: 12,
    paddingTop: 10,
  },
  storyHeaderName: {
    color: "#FFFFFF",
    fontSize: 13.5,
    fontWeight: "800",
    textShadowColor: "rgba(0,0,0,0.45)",
    textShadowOffset: { width: 0, height: 1 },
    textShadowRadius: 3,
  },
  storyHeaderTime: {
    color: "rgba(255,255,255,0.78)",
    fontSize: 12,
    fontWeight: "700",
  },
  storyHeaderSub: {
    color: "rgba(255,255,255,0.82)",
    fontSize: 11,
    marginTop: 1,
  },
  storyMediaWrap: {
    flex: 1,
    borderRadius: 16,
    overflow: "hidden",
    marginHorizontal: 6,
    backgroundColor: "#111114",
    position: "relative",
  },
  storyCaptionOverlay: {
    position: "absolute",
    left: 0,
    right: 0,
    bottom: 0,
    paddingHorizontal: 14,
    paddingTop: 28,
    paddingBottom: 14,
  },
  storyCaptionText: {
    color: "#FFFFFF",
    fontSize: 14,
    lineHeight: 20,
    fontWeight: "600",
    textShadowColor: "rgba(0,0,0,0.5)",
    textShadowOffset: { width: 0, height: 1 },
    textShadowRadius: 3,
  },
  storyToastPill: {
    position: "absolute",
    alignSelf: "center",
    bottom: 22,
    backgroundColor: "rgba(24,24,27,0.88)",
    borderRadius: 999,
    paddingHorizontal: 14,
    paddingVertical: 7,
    borderWidth: 1,
    borderColor: "rgba(255,255,255,0.2)",
  },
  tapZones: { ...StyleSheet.absoluteFillObject, flexDirection: "row", zIndex: 2 },
  storyBurstOverlay: {
    position: "absolute",
    left: 0,
    right: 0,
    bottom: "36%",
    alignItems: "center",
    justifyContent: "center",
    gap: 6,
    zIndex: 5,
  },
  storyBurstPill: {
    paddingHorizontal: 14,
    paddingVertical: 6,
    borderRadius: 999,
  },
  storyBottom: { paddingHorizontal: 12, paddingTop: 10, paddingBottom: 4, gap: 10 },
  igStoryReplyRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 12,
  },
  igStoryInputPill: {
    flex: 1,
    height: 44,
    borderRadius: 22,
    borderWidth: 1,
    borderColor: "rgba(255,255,255,0.42)",
    backgroundColor: "rgba(255,255,255,0.08)",
    paddingHorizontal: 15,
    flexDirection: "row",
    alignItems: "center",
    gap: 8,
  },
  igStoryTextInput: {
    flex: 1,
    color: "#FFFFFF",
    fontSize: 13.5,
    paddingVertical: 0,
  },
  igStorySideIcon: {
    width: 34,
    height: 34,
    alignItems: "center",
    justifyContent: "center",
    position: "relative",
  },
  igStoryCommentBadge: {
    position: "absolute",
    top: -3,
    right: -5,
    minWidth: 16,
    height: 16,
    borderRadius: 8,
    backgroundColor: "#F43F5E",
    paddingHorizontal: 3,
    alignItems: "center",
    justifyContent: "center",
  },
  storyReactPill: {
    height: 40,
    paddingHorizontal: 13,
    borderRadius: 999,
    borderWidth: 1,
    borderColor: "rgba(255,255,255,0.22)",
    backgroundColor: "rgba(255,255,255,0.14)",
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 6,
  },
  storyCommentBar: {
    height: 44,
    borderRadius: 999,
    borderWidth: 1,
    borderColor: "rgba(255,255,255,0.28)",
    backgroundColor: "rgba(255,255,255,0.10)",
    paddingHorizontal: 14,
    flexDirection: "row",
    alignItems: "center",
    gap: 9,
  },
  galleryPreviewImg: {
    width: "100%",
    aspectRatio: 4 / 5,
    borderRadius: 16,
  },
  modalInput: {
    height: 48,
    borderRadius: 14,
    borderWidth: 1,
    paddingHorizontal: 14,
    fontSize: 14,
  },
  primaryBtn: {
    height: 48,
    borderRadius: 14,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
    width: "100%",
  },
  profileStatsRow: { flexDirection: "row", gap: 8 },
  profileStatBox: {
    flex: 1,
    borderRadius: 14,
    borderWidth: 1,
    paddingVertical: 12,
    alignItems: "center",
  },
  prRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    padding: 12,
    borderRadius: 12,
    borderWidth: 1,
  },
  modeOption: {
    padding: 14,
    borderRadius: 14,
    borderWidth: 1,
  },
});
