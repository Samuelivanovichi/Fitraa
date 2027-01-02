import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from "react";
import { View } from "react-native";
import AsyncStorage from "@react-native-async-storage/async-storage";
import { useRouter, useSegments } from "expo-router";
import { useAuth } from "./AuthContext";
import { fitraaNative } from "../lib/nativeBridge";

/**
 * MODO DE APROVAÇÃO TEMPORÁRIO:
 * - true: abre o tutorial automaticamente toda vez que o app inicia (1x por abertura de app),
 *         para que você possa testar e aprovar todos os passos.
 * - false: exibe estritamente 1 única vez por usuário (gravado em AsyncStorage) e NUNCA MAIS depois.
 */
export const TUTORIAL_APPROVAL_ALWAYS_SHOW_ON_LAUNCH = true;

export type MainTabKey = "today" | "calendar" | "friends" | "profile";

export interface TutorialRect {
  x: number;
  y: number;
  width: number;
  height: number;
}

export interface TutorialStep {
  id: string;
  targetId: string;
  /** Aba que deve estar aberta para exibir este botão. */
  requiredTab: MainTabKey;
  /** Rótulo amigável exibido no topo do cartão. */
  sectionLabel: string;
  /** Sub-aba preparada antes de destacar o botão (ex: garantir que estamos em Calendário antes de pedir para tocar em Rotinas). */
  preSubTab?: string;
  /** Ao tocar no botão destacado, abre de verdade esta aba principal! */
  onTapOpenTab?: MainTabKey;
  /** Ao tocar no botão destacado, abre de verdade esta sub-aba! */
  onTapSubTab?: string;
  /** Curta instrução de ação (Fase 1). */
  tapPrompt: string;
  /** Título curto e humanizado da explicação (Fase 2). */
  title: string;
  /** Explicação curta, direta e humanizada (leitura fácil em menos de 5 segundos). */
  description: string;
  /** Ajusta a borda do recorte para botões circulares/compactos ou pílulas. */
  spotlightShape?: "pill" | "rounded" | "tab";
}

export const INTERACTIVE_TUTORIAL_STEPS: TutorialStep[] = [
  {
    id: "step-today-tools",
    targetId: "today-tools",
    requiredTab: "today",
    sectionLabel: "Aba Treino",
    tapPrompt: "Toque na calculadora",
    title: "Calculadora e cronômetro",
    description:
      "Monte as anilhas da barra sem fazer conta de cabeça, estime sua carga máxima (1RM) e use o cronômetro livre.",
    spotlightShape: "rounded",
  },
  {
    id: "step-today-date",
    targetId: "today-date",
    requiredTab: "today",
    sectionLabel: "Aba Treino",
    tapPrompt: "Toque em HOJE ou nas setas",
    title: "Navegue entre os dias",
    description:
      "Volte para rever treinos que você já concluiu ou avance para conferir o que vai treinar nos próximos dias.",
    spotlightShape: "pill",
  },
  {
    id: "step-open-calendar",
    targetId: "tab-btn-calendar",
    requiredTab: "today",
    sectionLabel: "Aba Calendário",
    onTapOpenTab: "calendar",
    onTapSubTab: "CALENDAR",
    tapPrompt: "Toque na aba Calendário",
    title: "Seu calendário do ano",
    description:
      "Veja seus dias treinados, descansos e feriados do ano inteiro em um só lugar — tudo atualizado sozinho.",
    spotlightShape: "tab",
  },
  {
    id: "step-calendar-routines",
    targetId: "calendar-subtab-routines",
    requiredTab: "calendar",
    sectionLabel: "Aba Calendário",
    preSubTab: "CALENDAR",
    onTapSubTab: "ROUTINES",
    tapPrompt: "Toque em Rotinas",
    title: "Onde ficam suas fichas",
    description:
      "Aqui ficam todas as suas fichas de treino: troque a rotina ativa, edite os exercícios, compartilhe ou apague.",
    spotlightShape: "pill",
  },
  {
    id: "step-calendar-create",
    targetId: "calendar-create-routine",
    requiredTab: "calendar",
    sectionLabel: "Aba Rotinas",
    preSubTab: "ROUTINES",
    tapPrompt: "Toque em Criar rotina",
    title: "Monte do seu jeito",
    description:
      "Crie uma rotina manual do zero, gere uma ficha sob medida para seu objetivo ou importe o código de um amigo.",
    spotlightShape: "rounded",
  },
  {
    id: "step-open-friends",
    targetId: "tab-btn-friends",
    requiredTab: "calendar",
    sectionLabel: "Aba Amigos",
    onTapOpenTab: "friends",
    onTapSubTab: "FEED",
    tapPrompt: "Toque na aba Amigos",
    title: "Feed e stories de treino",
    description:
      "Acompanhe os treinos dos seus amigos no feed de 7 dias e nos stories de 24 horas, com curtidas, reações e comentários.",
    spotlightShape: "tab",
  },
  {
    id: "step-friends-story",
    targetId: "friends-story-btn",
    requiredTab: "friends",
    sectionLabel: "Aba Amigos",
    preSubTab: "FEED",
    tapPrompt: "Toque em Story",
    title: "Poste seu treino rápido",
    description:
      "Tire uma foto na hora ou escolha da galeria para postar nos seus stories por 24 horas ou no feed dos amigos.",
    spotlightShape: "pill",
  },
  {
    id: "step-friends-list",
    targetId: "friends-subtab-friends",
    requiredTab: "friends",
    sectionLabel: "Aba Amigos",
    preSubTab: "FEED",
    onTapSubTab: "FRIENDS",
    tapPrompt: "Toque na aba Amigos",
    title: "Adicione e treine junto",
    description:
      "Encontre amigos por nome, código ou QR Code, convide para treinar junto no mesmo dia e veja a sequência de cada um.",
    spotlightShape: "pill",
  },
  {
    id: "step-open-profile",
    targetId: "tab-btn-profile",
    requiredTab: "friends",
    sectionLabel: "Aba Perfil",
    onTapOpenTab: "profile",
    onTapSubTab: "PROGRESS",
    tapPrompt: "Toque na aba Perfil",
    title: "Sua evolução em números",
    description:
      "Confira sua sequência de dias, gráficos de consistência mensal e o recorde de peso em cada exercício.",
    spotlightShape: "tab",
  },
  {
    id: "step-profile-ficha",
    targetId: "profile-subtab-ficha",
    requiredTab: "profile",
    sectionLabel: "Aba Perfil",
    preSubTab: "PROGRESS",
    onTapSubTab: "FICHA",
    tapPrompt: "Toque em Ficha",
    title: "Sua ficha técnica completa",
    description:
      "Informe peso, aparelhos que faltam na academia, itens de casa, lesões e esportes para adaptar seus treinos.",
    spotlightShape: "pill",
  },
  {
    id: "step-profile-settings",
    targetId: "profile-settings-btn",
    requiredTab: "profile",
    sectionLabel: "Aba Perfil",
    preSubTab: "FICHA",
    tapPrompt: "Toque em Configurações",
    title: "Deixe com a sua cara",
    description:
      "Escolha tema e cores, troque o som do alarme de descanso e gerencie sua privacidade quando quiser.",
    spotlightShape: "rounded",
  },
];

export type TutorialPhase = "TAP_TARGET" | "EXPLAINING";

export interface SubTabDirective {
  tab: "calendar" | "friends" | "profile";
  subTab: string;
  seq: number;
}

interface TutorialContextValue {
  isActive: boolean;
  stepIndex: number;
  totalSteps: number;
  currentStep: TutorialStep | null;
  phase: TutorialPhase;
  targetRect: TutorialRect | null;
  overlaySize: { width: number; height: number };
  subTabDirective: SubTabDirective | null;
  registerTarget: (id: string, node: View | null) => void;
  registerOverlayNode: (node: View | null) => void;
  registerTabNavigator: (fn: ((tab: MainTabKey) => void) | null) => void;
  remeasureActiveTarget: () => void;
  startTutorial: (manualReplay?: boolean) => void;
  skipTutorial: () => void;
  onTargetTapped: () => void;
  advanceStep: () => void;
}

const TutorialContext = createContext<TutorialContextValue | null>(null);

const storageKeyForUser = (userId: string) =>
  `fitraa_interactive_tutorial_done_v2_${userId}`;

export function TutorialProvider({ children }: { children: React.ReactNode }) {
  const { user, isAuthenticated, isLoading } = useAuth();
  const router = useRouter();
  const segments = useSegments();

  const [isActive, setIsActive] = useState(false);
  const [stepIndex, setStepIndex] = useState(0);
  const [phase, setPhase] = useState<TutorialPhase>("TAP_TARGET");
  const [targetRect, setTargetRect] = useState<TutorialRect | null>(null);
  const [overlaySize, setOverlaySize] = useState<{ width: number; height: number }>({
    width: 0,
    height: 0,
  });
  const [subTabDirective, setSubTabDirective] = useState<SubTabDirective | null>(null);

  const targetsRef = useRef<Map<string, View>>(new Map());
  const overlayNodeRef = useRef<View | null>(null);
  const tabNavFnRef = useRef<((tab: MainTabKey) => void) | null>(null);
  const launchedSessionForUserRef = useRef<string | null>(null);
  const directiveSeqRef = useRef(0);
  const measureTimersRef = useRef<ReturnType<typeof setTimeout>[]>([]);

  const currentTabFromSegments: MainTabKey | null = useMemo(() => {
    const segs = segments as string[];
    if (segs[0] !== "(tabs)") return null;
    const second = segs[1];
    if (
      second === "today" ||
      second === "calendar" ||
      second === "friends" ||
      second === "profile"
    ) {
      return second;
    }
    return "today";
  }, [segments]);

  const currentTabRef = useRef<MainTabKey | null>(currentTabFromSegments);
  currentTabRef.current = currentTabFromSegments;

  const currentStep = isActive ? INTERACTIVE_TUTORIAL_STEPS[stepIndex] ?? null : null;
  const currentStepRef = useRef<TutorialStep | null>(currentStep);
  currentStepRef.current = currentStep;

  const clearMeasureTimers = useCallback(() => {
    for (const t of measureTimersRef.current) {
      clearTimeout(t);
    }
    measureTimersRef.current = [];
  }, []);

  const switchMainTab = useCallback(
    (tab: MainTabKey) => {
      if (tabNavFnRef.current) {
        try {
          tabNavFnRef.current(tab);
          return;
        } catch {
          /* fallback to expo-router below */
        }
      }
      router.navigate(`/(tabs)/${tab}` as "/(tabs)/today");
    },
    [router]
  );

  const registerTarget = useCallback((id: string, node: View | null) => {
    if (node) {
      targetsRef.current.set(id, node);
    } else {
      targetsRef.current.delete(id);
    }
  }, []);

  const registerOverlayNode = useCallback((node: View | null) => {
    overlayNodeRef.current = node;
  }, []);

  const registerTabNavigator = useCallback((fn: ((tab: MainTabKey) => void) | null) => {
    tabNavFnRef.current = fn;
  }, []);

  const markCompleted = useCallback(async () => {
    if (!user?.id) return;
    try {
      await AsyncStorage.setItem(storageKeyForUser(user.id), "done");
    } catch {
      /* ignore */
    }
  }, [user?.id]);

  /**
   * Mede o botão-alvo E o próprio container raiz do overlay via measureInWindow.
   * Subtrair (overlayX, overlayY) cancela 100% qualquer diferença de StatusBar.currentHeight,
   * notch ou edge-to-edge no Android e iOS — alinhamento exato de 0px!
   */
  const measureOnce = useCallback((targetId: string, expectedTab: MainTabKey) => {
    const isTabBarBtn = targetId.startsWith("tab-btn-");
    if (!isTabBarBtn && currentTabRef.current && currentTabRef.current !== expectedTab) {
      return;
    }

    const overlayNode = overlayNodeRef.current;
    const targetNode = targetsRef.current.get(targetId);
    if (!overlayNode || !targetNode) {
      return;
    }

    overlayNode.measureInWindow((ox, oy, ow, oh) => {
      if (ow < 50 || oh < 50) return;
      setOverlaySize((prev) =>
        Math.abs(prev.width - ow) > 1 || Math.abs(prev.height - oh) > 1
          ? { width: ow, height: oh }
          : prev
      );

      targetNode.measureInWindow((tx, ty, tw, th) => {
        if (tw < 8 || th < 8) return;
        const relX = tx - ox;
        const relY = ty - oy;
        const withinScreen =
          relX >= -6 &&
          relX + tw <= ow + 6 &&
          relY >= -6 &&
          relY + th <= oh + 6;
        if (!withinScreen) return;

        setTargetRect((prev) => {
          if (
            prev &&
            Math.abs(prev.x - relX) < 1 &&
            Math.abs(prev.y - relY) < 1 &&
            Math.abs(prev.width - tw) < 1 &&
            Math.abs(prev.height - th) < 1
          ) {
            return prev;
          }
          return { x: relX, y: relY, width: tw, height: th };
        });
      });
    });
  }, []);

  const scheduleMeasure = useCallback(
    (targetId: string, expectedTab: MainTabKey) => {
      clearMeasureTimers();
      // 4 passadas curtas para pegar layout inicial + fim de animação de aba/sub-aba
      const delays = [80, 220, 450, 820];
      for (const delay of delays) {
        const timer = setTimeout(() => {
          measureOnce(targetId, expectedTab);
        }, delay);
        measureTimersRef.current.push(timer);
      }
    },
    [clearMeasureTimers, measureOnce]
  );

  const remeasureActiveTarget = useCallback(() => {
    const step = currentStepRef.current;
    if (!step) return;
    measureOnce(step.targetId, step.requiredTab);
  }, [measureOnce]);

  const prepareStep = useCallback(
    (step: TutorialStep) => {
      setTargetRect(null);
      setPhase("TAP_TARGET");
      switchMainTab(step.requiredTab);
      if (step.preSubTab && step.requiredTab !== "today") {
        directiveSeqRef.current += 1;
        setSubTabDirective({
          tab: step.requiredTab,
          subTab: step.preSubTab,
          seq: directiveSeqRef.current,
        });
      }
      scheduleMeasure(step.targetId, step.requiredTab);
    },
    [switchMainTab, scheduleMeasure]
  );

  // Re-mede assim que a aba de fato mudar nos segments (garantia extra após troca de aba)
  useEffect(() => {
    if (!isActive || !currentStep) return;
    const expectedTab =
      phase === "EXPLAINING" && currentStep.onTapOpenTab
        ? currentStep.onTapOpenTab
        : currentStep.requiredTab;
    if (currentTabFromSegments === expectedTab || currentStep.targetId.startsWith("tab-btn-")) {
      scheduleMeasure(currentStep.targetId, expectedTab);
    }
  }, [isActive, currentStep, phase, currentTabFromSegments, scheduleMeasure]);

  const startTutorial = useCallback(
    (manualReplay = false) => {
      if (!isAuthenticated) return;
      if (manualReplay) {
        fitraaNative.vibrate("tap");
      }
      setStepIndex(0);
      setIsActive(true);
      prepareStep(INTERACTIVE_TUTORIAL_STEPS[0]);
    },
    [isAuthenticated, prepareStep]
  );

  const skipTutorial = useCallback(() => {
    clearMeasureTimers();
    fitraaNative.vibrate("tick");
    setIsActive(false);
    setTargetRect(null);
    void markCompleted();
  }, [clearMeasureTimers, markCompleted]);

  const onTargetTapped = useCallback(() => {
    if (!currentStep || phase !== "TAP_TARGET") return;
    fitraaNative.vibrate("tap");

    // Abre DE VERDADE a aba principal ou sub-aba ao tocar no botão destacado!
    const destTab = currentStep.onTapOpenTab ?? currentStep.requiredTab;
    if (currentStep.onTapOpenTab) {
      switchMainTab(currentStep.onTapOpenTab);
    }
    if (currentStep.onTapSubTab && destTab !== "today") {
      directiveSeqRef.current += 1;
      setSubTabDirective({
        tab: destTab,
        subTab: currentStep.onTapSubTab,
        seq: directiveSeqRef.current,
      });
    }
    setPhase("EXPLAINING");
  }, [currentStep, phase, switchMainTab]);

  const advanceStep = useCallback(() => {
    if (!isActive) return;
    const nextIdx = stepIndex + 1;
    if (nextIdx >= INTERACTIVE_TUTORIAL_STEPS.length) {
      clearMeasureTimers();
      fitraaNative.vibrate("workout_done");
      setIsActive(false);
      setTargetRect(null);
      void markCompleted();
      switchMainTab("today");
      return;
    }
    fitraaNative.vibrate("tick");
    setStepIndex(nextIdx);
    prepareStep(INTERACTIVE_TUTORIAL_STEPS[nextIdx]);
  }, [isActive, stepIndex, clearMeasureTimers, markCompleted, prepareStep, switchMainTab]);

  // Dispara automaticamente ao entrar nas abas principais
  useEffect(() => {
    if (isLoading || !isAuthenticated || !user?.id || !user.onboardingCompleted) {
      return;
    }
    const inTabs = segments[0] === "(tabs)";
    if (!inTabs) return;
    if (launchedSessionForUserRef.current === user.id) return;
    launchedSessionForUserRef.current = user.id;

    let cancelled = false;
    void (async () => {
      try {
        if (!TUTORIAL_APPROVAL_ALWAYS_SHOW_ON_LAUNCH) {
          const done = await AsyncStorage.getItem(storageKeyForUser(user.id));
          if (done) return;
        }
        if (!cancelled) {
          setTimeout(() => {
            if (!cancelled) {
              startTutorial(false);
            }
          }, 650);
        }
      } catch {
        /* ignore */
      }
    })();

    return () => {
      cancelled = true;
    };
  }, [isLoading, isAuthenticated, user?.id, user?.onboardingCompleted, segments, startTutorial]);

  useEffect(() => {
    if (!isAuthenticated) {
      clearMeasureTimers();
      setIsActive(false);
      setTargetRect(null);
      launchedSessionForUserRef.current = null;
    }
  }, [isAuthenticated, clearMeasureTimers]);

  useEffect(() => () => clearMeasureTimers(), [clearMeasureTimers]);

  const value = useMemo<TutorialContextValue>(
    () => ({
      isActive,
      stepIndex,
      totalSteps: INTERACTIVE_TUTORIAL_STEPS.length,
      currentStep,
      phase,
      targetRect,
      overlaySize,
      subTabDirective,
      registerTarget,
      registerOverlayNode,
      registerTabNavigator,
      remeasureActiveTarget,
      startTutorial,
      skipTutorial,
      onTargetTapped,
      advanceStep,
    }),
    [
      isActive,
      stepIndex,
      currentStep,
      phase,
      targetRect,
      overlaySize,
      subTabDirective,
      registerTarget,
      registerOverlayNode,
      registerTabNavigator,
      remeasureActiveTarget,
      startTutorial,
      skipTutorial,
      onTargetTapped,
      advanceStep,
    ]
  );

  return (
    <TutorialContext.Provider value={value}>
      {children}
    </TutorialContext.Provider>
  );
}

export function useTutorial(): TutorialContextValue {
  const ctx = useContext(TutorialContext);
  if (!ctx) {
    throw new Error("useTutorial deve ser usado dentro de TutorialProvider");
  }
  return ctx;
}
