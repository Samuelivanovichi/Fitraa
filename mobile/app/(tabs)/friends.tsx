import React, { useCallback, useEffect, useMemo, useRef, useState } from "react";
import {
  ActivityIndicator,
  Animated,
  Modal,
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
import { AvatarView } from "../../src/components/AvatarView";
import { AppSheetModal, ConfirmDialog } from "../../src/components/AppModal";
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
}

const STORY_MAX_MS = 24 * 60 * 60 * 1000;

interface CreativeReactionSpec {
  key: ReactionEmoji;
  emoji: string;
  label: string;
  hypeText: string;
  tint: string;
}

const REACTIONS: CreativeReactionSpec[] = [
  { key: "FIRE", emoji: "🔥", label: "Pegando fogo", hypeText: "Pegando fogo!", tint: "#F97316" },
  { key: "MUSCLE", emoji: "💪", label: "Brabo", hypeText: "Treino brabo!", tint: "#EF4444" },
  { key: "ROCKET", emoji: "🚀", label: "Voando", hypeText: "Evolução voando!", tint: "#3B82F6" },
  { key: "TROPHY", emoji: "🏆", label: "Lenda", hypeText: "Nível lenda!", tint: "#EAB308" },
  { key: "SHOCK", emoji: "⚡", label: "Sinistro", hypeText: "Carga sinistra!", tint: "#A855F7" },
  { key: "CROWN", emoji: "👑", label: "Rei", hypeText: "Rei do treino!", tint: "#F59E0B" },
  { key: "CLAP", emoji: "👏", label: "Respeito", hypeText: "Máximo respeito!", tint: "#10B981" },
  { key: "HEART", emoji: "❤️", label: "Inspirou", hypeText: "Inspirou demais!", tint: "#EC4899" },
];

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
  const insets = useSafeAreaInsets();

  const [tab, setTab] = useState<SocialTab>("FEED");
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

  // Floating animated emoji burst when reacting to a Story
  const [storyBurst, setStoryBurst] = useState<{
    id: number;
    emoji: string;
    hypeText: string;
    tint: string;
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

  // Instagram-style Story viewer (separated by profile!)
  const [storyCursor, setStoryCursor] = useState<{
    groupIdx: number;
    slideIdx: number;
  } | null>(null);
  const resumeStoryCursorRef = useRef<{ groupIdx: number; slideIdx: number } | null>(null);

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
      const spec = REACTIONS.find((r) => r.key === reaction);
      if (!spec) return;
      setStoryBurst({
        id: Date.now(),
        emoji: spec.emoji,
        hypeText: spec.hypeText,
        tint: spec.tint,
      });
      burstAnim.setValue(0);
      Animated.timing(burstAnim, {
        toValue: 1,
        duration: 850,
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
    setStoryCursor(null);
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
    fromStoryCursor?: { groupIdx: number; slideIdx: number } | null
  ) => {
    if (fromStoryCursor) {
      resumeStoryCursorRef.current = fromStoryCursor;
      setStoryCursor(null);
    } else {
      resumeStoryCursorRef.current = null;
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
    const resume = resumeStoryCursorRef.current;
    resumeStoryCursorRef.current = null;
    if (resume) {
      setTimeout(() => setStoryCursor(resume), 80);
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
      setStoryCursor(null);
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

  // Group stories by userId (Instagram-style: 1 avatar ring per profile, chronological slides inside each profile)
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
        });
      } else {
        existing.stories.push(st);
        if (st.createdAt > existing.latestCreatedAt) {
          existing.latestCreatedAt = st.createdAt;
        }
      }
    }
    const groups = Array.from(byUser.values()).map((g) => ({
      ...g,
      stories: g.stories
        .slice()
        .sort((a, b) => a.createdAt.localeCompare(b.createdAt)),
    }));
    groups.sort((a, b) => {
      if (a.isMine !== b.isMine) return a.isMine ? -1 : 1;
      return b.latestCreatedAt.localeCompare(a.latestCreatedAt);
    });
    return groups;
  }, [stories]);

  const activeStoryGroup =
    storyCursor !== null ? storyGroups[storyCursor.groupIdx] ?? null : null;
  const activeStory =
    activeStoryGroup && storyCursor !== null
      ? activeStoryGroup.stories[storyCursor.slideIdx] ?? null
      : null;

  const handleStoryPrev = () => {
    if (!storyCursor) return;
    if (storyCursor.slideIdx > 0) {
      setStoryCursor({
        groupIdx: storyCursor.groupIdx,
        slideIdx: storyCursor.slideIdx - 1,
      });
    } else if (storyCursor.groupIdx > 0) {
      const prevGroup = storyGroups[storyCursor.groupIdx - 1];
      setStoryCursor({
        groupIdx: storyCursor.groupIdx - 1,
        slideIdx: Math.max(0, prevGroup.stories.length - 1),
      });
    }
  };

  const handleStoryNext = () => {
    if (!storyCursor || !activeStoryGroup) return;
    if (storyCursor.slideIdx + 1 < activeStoryGroup.stories.length) {
      setStoryCursor({
        groupIdx: storyCursor.groupIdx,
        slideIdx: storyCursor.slideIdx + 1,
      });
    } else if (storyCursor.groupIdx + 1 < storyGroups.length) {
      setStoryCursor({
        groupIdx: storyCursor.groupIdx + 1,
        slideIdx: 0,
      });
    } else {
      setStoryCursor(null);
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
            <Pressable
              onPress={() => router.push("/camera-story?mode=STORY")}
              style={[styles.camPill, { backgroundColor: colors.accent }]}
            >
              <Camera size={15} color={colors.onAccent} />
              <Text style={{ color: colors.onAccent, fontSize: 12, fontWeight: "800" }}>
                Story
              </Text>
            </Pressable>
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
            return (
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
          })}
        </View>
      </View>

      <ScrollView
        contentContainerStyle={styles.scroll}
        showsVerticalScrollIndicator={false}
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
            {/* Stories Strip */}
            <ScrollView
              horizontal
              showsHorizontalScrollIndicator={false}
              contentContainerStyle={styles.storiesRow}
            >
              {/* Add Story (Opens Live Native Camera Directly!) */}
              <Pressable
                onPress={() => router.push("/camera-story?mode=STORY")}
                style={styles.storyItem}
              >
                <View style={styles.addStoryWrap}>
                  <AvatarView
                    name={user?.fullName}
                    avatarUrl={user?.avatarUrl}
                    size={62}
                  />
                  <View
                    style={[
                      styles.addPlusBadge,
                      { backgroundColor: colors.accent, borderColor: colors.canvas },
                    ]}
                  >
                    <Plus size={14} color={colors.onAccent} strokeWidth={3} />
                  </View>
                </View>
                <Text
                  style={[styles.storyName, { color: colors.ink }]}
                  numberOfLines={1}
                >
                  Adicionar
                </Text>
              </Pressable>

              {storyGroups.map((group, gIdx) => (
                <Pressable
                  key={group.userId}
                  onPress={() => setStoryCursor({ groupIdx: gIdx, slideIdx: 0 })}
                  style={styles.storyItem}
                >
                  <View style={styles.addStoryWrap}>
                    <AvatarView
                      name={group.authorName}
                      avatarUrl={group.authorAvatarUrl}
                      size={62}
                      ringColor={colors.accent}
                    />
                    {group.stories.length > 1 ? (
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
                          {group.stories.length}
                        </Text>
                      </View>
                    ) : null}
                  </View>
                  <Text
                    style={[styles.storyName, { color: colors.inkSecondary }]}
                    numberOfLines={1}
                  >
                    {group.isMine ? "Seu story" : group.authorName.split(" ")[0]}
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
                return (
                  <View
                    key={post.id}
                    style={[
                      styles.feedCard,
                      { backgroundColor: colors.card, borderColor: colors.border },
                    ]}
                  >
                    <View style={styles.feedHeader}>
                      <Pressable
                        onPress={() =>
                          !post.isMine && handleOpenFriendProfile(post.userId)
                        }
                        style={styles.feedAuthor}
                      >
                        <AvatarView
                          name={post.authorName}
                          avatarUrl={post.authorAvatarUrl}
                          size={40}
                        />
                        <View style={{ flex: 1 }}>
                          <Text style={{ color: colors.ink, fontSize: 14, fontWeight: "800" }}>
                            {post.authorName}
                          </Text>
                          <Text
                            style={{ color: colors.inkMuted, fontSize: 11 }}
                            numberOfLines={1}
                          >
                            {formatRelativeTime(post.createdAt)}
                            {expLabel ? ` · ${expLabel}` : ""}
                            {post.workoutTitle ? ` · ${post.workoutTitle}` : ""}
                          </Text>
                        </View>
                      </Pressable>

                      <View style={{ flexDirection: "row", alignItems: "center", gap: 8 }}>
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

                    {imgUrl ? (
                      <Image
                        source={{ uri: imgUrl }}
                        style={styles.feedPhoto}
                        contentFit="cover"
                        cachePolicy="memory-disk"
                        transition={150}
                      />
                    ) : null}

                    <View style={styles.feedFooter}>
                      {post.caption ? (
                        <Text style={{ color: colors.ink, fontSize: 14, lineHeight: 20 }}>
                          {post.caption}
                        </Text>
                      ) : null}

                      <ScrollView
                        horizontal
                        showsHorizontalScrollIndicator={false}
                        contentContainerStyle={styles.reactionScrollRow}
                      >
                        {REACTIONS.map(({ key, emoji, label, tint }) => {
                          const count = post.reactionCounts?.[key] ?? 0;
                          const active = post.myReaction === key;
                          return (
                            <Pressable
                              key={key}
                              onPress={() => handleReact(post.id, key, false)}
                              style={[
                                styles.reactionPillBtn,
                                {
                                  backgroundColor: active
                                    ? `${tint}24`
                                    : colors.surfaceAlt,
                                  borderColor: active ? tint : colors.border,
                                },
                              ]}
                            >
                              <Text style={{ fontSize: 15 }}>{emoji}</Text>
                              <Text
                                style={{
                                  color: active ? tint : colors.inkSecondary,
                                  fontSize: 11.5,
                                  fontWeight: active ? "800" : "700",
                                }}
                              >
                                {label}
                                {count > 0 ? ` · ${count}` : ""}
                              </Text>
                            </Pressable>
                          );
                        })}
                      </ScrollView>

                      <Pressable
                        onPress={() => void openCommentsForPost(post)}
                        style={[
                          styles.commentTriggerRow,
                          {
                            backgroundColor: colors.canvas,
                            borderColor: colors.border,
                          },
                        ]}
                      >
                        <MessageCircle size={15} color={colors.inkSecondary} />
                        <Text
                          style={{
                            color: colors.inkSecondary,
                            fontSize: 12.5,
                            fontWeight: "700",
                            flex: 1,
                          }}
                        >
                          {commentCount > 0
                            ? `Ver ${commentCount} ${commentCount === 1 ? "comentário" : "comentários"}`
                            : "Adicionar um comentário..."}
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

      {/* Full-Screen Instagram-Style Story Viewer (grouped per profile!) */}
      <Modal
        visible={Boolean(activeStory && activeStoryGroup)}
        transparent={false}
        animationType="fade"
        statusBarTranslucent
        onRequestClose={() => setStoryCursor(null)}
      >
        {activeStory && activeStoryGroup && storyCursor ? (
          <View
            style={[
              styles.storyModalSafe,
              {
                paddingTop: Math.max(insets.top, 26),
                paddingBottom: Math.max(insets.bottom, 14),
              },
            ]}
          >
            {/* Progress bars: ONLY for the current profile's stories! */}
            <View style={styles.storyBars}>
              {activeStoryGroup.stories.map((st, idx) => (
                <View
                  key={st.id}
                  style={[
                    styles.storyBarSeg,
                    {
                      backgroundColor:
                        idx <= storyCursor.slideIdx
                          ? "#FFFFFF"
                          : "rgba(255,255,255,0.28)",
                    },
                  ]}
                />
              ))}
            </View>

            {/* Story Top Author */}
            <View style={styles.storyTop}>
              <View style={{ flexDirection: "row", alignItems: "center", gap: 10, flex: 1 }}>
                <AvatarView
                  name={activeStory.authorName}
                  avatarUrl={activeStory.authorAvatarUrl}
                  size={38}
                  ringColor={colors.accent}
                />
                <View style={{ flex: 1 }}>
                  <Text
                    style={{ color: "#FFFFFF", fontSize: 14, fontWeight: "800" }}
                    numberOfLines={1}
                  >
                    {activeStory.isMine ? "Seu story" : activeStory.authorName}
                  </Text>
                  <Text style={{ color: "#D4D4D8", fontSize: 11 }}>
                    {formatRelativeTime(activeStory.createdAt)} ·{" "}
                    {formatStoryRemaining(activeStory, nowMs) ?? "24h"} ·{" "}
                    {activeStory.streakDays}d sequência
                    {activeStoryGroup.stories.length > 1
                      ? ` · ${storyCursor.slideIdx + 1}/${activeStoryGroup.stories.length}`
                      : ""}
                  </Text>
                </View>
              </View>
              <View style={{ flexDirection: "row", alignItems: "center", gap: 14 }}>
                {activeStory.isMine ? (
                  <Pressable
                    onPress={() => {
                      const target = activeStory;
                      setStoryCursor(null);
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
                <Pressable onPress={() => setStoryCursor(null)} hitSlop={10}>
                  <X size={24} color="#FFFFFF" />
                </Pressable>
              </View>
            </View>

            {/* Story Image with Prev/Next Tap Zones */}
            <View style={styles.storyMediaWrap}>
              {resolveMediaUrl(activeStory.mediaUrl) ? (
                <Image
                  source={{ uri: resolveMediaUrl(activeStory.mediaUrl)! }}
                  style={StyleSheet.absoluteFill}
                  contentFit="cover"
                />
              ) : null}
              <View style={styles.tapZones}>
                <Pressable style={{ flex: 1 }} onPress={handleStoryPrev} />
                <Pressable style={{ flex: 1.5 }} onPress={handleStoryNext} />
              </View>

              {/* Floating creative reaction burst overlay */}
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
                            outputRange: [28, -90],
                          }),
                        },
                        {
                          scale: burstAnim.interpolate({
                            inputRange: [0, 0.25, 1],
                            outputRange: [0.6, 1.15, 1.0],
                          }),
                        },
                      ],
                    },
                  ]}
                >
                  <Text style={{ fontSize: 54 }}>{storyBurst.emoji}</Text>
                  <View
                    style={[
                      styles.storyBurstPill,
                      { backgroundColor: `${storyBurst.tint}EE` },
                    ]}
                  >
                    <Text style={{ color: "#FFFFFF", fontSize: 13, fontWeight: "900" }}>
                      {storyBurst.hypeText}
                    </Text>
                  </View>
                </Animated.View>
              ) : null}
            </View>

            {/* Caption + Creative 8 Reactions + Comment bar */}
            <View style={styles.storyBottom}>
              {activeStory.caption ? (
                <Text style={{ color: "#FFFFFF", fontSize: 14, marginBottom: 10 }}>
                  {activeStory.caption}
                </Text>
              ) : null}

              <ScrollView
                horizontal
                showsHorizontalScrollIndicator={false}
                contentContainerStyle={{ gap: 8, marginBottom: 10, paddingRight: 8 }}
              >
                {REACTIONS.map(({ key, emoji, label, tint }) => {
                  const active = activeStory.myReaction === key;
                  const count = activeStory.reactionCounts?.[key] ?? 0;
                  return (
                    <Pressable
                      key={key}
                      onPress={() => handleReact(activeStory.id, key, true)}
                      style={[
                        styles.storyReactPill,
                        active && {
                          backgroundColor: `${tint}DD`,
                          borderColor: "#FFFFFF",
                        },
                      ]}
                    >
                      <Text style={{ fontSize: 17 }}>{emoji}</Text>
                      <Text style={{ color: "#FFFFFF", fontSize: 12, fontWeight: "800" }}>
                        {label}
                        {count > 0 ? ` · ${count}` : ""}
                      </Text>
                    </Pressable>
                  );
                })}
              </ScrollView>

              <Pressable
                onPress={() => void openCommentsForPost(activeStory, storyCursor)}
                style={styles.storyCommentBar}
              >
                <MessageCircle size={16} color="#E4E4E7" />
                <Text style={{ color: "#E4E4E7", fontSize: 13, fontWeight: "600", flex: 1 }}>
                  {(activeStory.commentCount ?? 0) > 0
                    ? `Comentários (${activeStory.commentCount}) · Toque para responder`
                    : "Enviar um comentário neste story..."}
                </Text>
                <Send size={15} color="#FFFFFF" />
              </Pressable>
            </View>
          </View>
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
  storyItem: { width: 68, alignItems: "center", gap: 6 },
  addStoryWrap: { position: "relative" },
  addPlusBadge: {
    position: "absolute",
    bottom: 0,
    right: 0,
    width: 24,
    height: 24,
    borderRadius: 12,
    borderWidth: 2,
    alignItems: "center",
    justifyContent: "center",
  },
  storyCountBadge: {
    position: "absolute",
    top: -2,
    right: -2,
    minWidth: 20,
    height: 20,
    borderRadius: 10,
    borderWidth: 2,
    paddingHorizontal: 4,
    alignItems: "center",
    justifyContent: "center",
  },
  storyName: { fontSize: 11, fontWeight: "700" },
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
    padding: 14,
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
  feedPhoto: {
    width: "100%",
    aspectRatio: 4 / 5,
    backgroundColor: "#111114",
  },
  feedFooter: { padding: 14, gap: 10 },
  reactionRow: { flexDirection: "row", gap: 8 },
  reactionScrollRow: { gap: 7, paddingVertical: 1 },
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
  storyBars: {
    flexDirection: "row",
    gap: 4,
    paddingHorizontal: 12,
    paddingTop: 8,
  },
  storyBarSeg: { flex: 1, height: 3, borderRadius: 2 },
  storyTop: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    paddingHorizontal: 14,
    paddingVertical: 12,
  },
  storyMediaWrap: {
    flex: 1,
    borderRadius: 18,
    overflow: "hidden",
    marginHorizontal: 8,
    backgroundColor: "#111114",
  },
  tapZones: { ...StyleSheet.absoluteFillObject, flexDirection: "row" },
  storyBurstOverlay: {
    position: "absolute",
    left: 0,
    right: 0,
    bottom: "36%",
    alignItems: "center",
    justifyContent: "center",
    gap: 6,
  },
  storyBurstPill: {
    paddingHorizontal: 14,
    paddingVertical: 6,
    borderRadius: 999,
  },
  storyBottom: { padding: 14 },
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
