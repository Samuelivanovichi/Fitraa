import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from "react";
import { Dimensions, View } from "react-native";
import AsyncStorage from "@react-native-async-storage/async-storage";
import { useRouter, useSegments } from "expo-router";
import { useAuth } from "./AuthContext";
import { fitraaNative } from "../lib/nativeBridge";

export interface TutorialRect {
  x: number;
  y: number;
  width: number;
  height: number;
}

export interface TutorialStep {
  id: string;
  targetId: string;
  tabRoute: "/(tabs)/today" | "/(tabs)/calendar" | "/(tabs)/friends" | "/(tabs)/profile";
  tabKey: "today" | "calendar" | "friends" | "profile";
  preSubTab?: string;
  onTapSubTab?: string;
  tapPrompt: string;
  title: string;
  description: string;
}

export const INTERACTIVE_TUTORIAL_STEPS: TutorialStep[] = [
  {
    id: "step-today-tools",
    targetId: "today-tools",
    tabRoute: "/(tabs)/today",
    tabKey: "today",
    tapPrompt: "Toque na calculadora",
    title: "Ferramentas de treino",
    description:
      "Calcule as anilhas da barra, descubra sua carga máxima (1RM) e use o cronômetro rápido.",
  },
  {
    id: "step-today-date",
    targetId: "today-date",
    tabRoute: "/(tabs)/today",
    tabKey: "today",
    tapPrompt: "Toque no seletor de dias",
    title: "Navegue pelos dias",
    description:
      "Volte para rever treinos concluídos ou avance para consultar o treino dos próximos dias.",
  },
  {
    id: "step-calendar-routines",
    targetId: "calendar-subtab-routines",
    tabRoute: "/(tabs)/calendar",
    tabKey: "calendar",
    preSubTab: "CALENDAR",
    onTapSubTab: "ROUTINES",
    tapPrompt: "Toque na aba Rotinas",
    title: "Suas fichas de treino",
    description:
      "Aqui ficam todas as suas fichas: ative, edite exercícios, gere código de envio ou exclua.",
  },
  {
    id: "step-calendar-create",
    targetId: "calendar-create-routine",
    tabRoute: "/(tabs)/calendar",
    tabKey: "calendar",
    preSubTab: "ROUTINES",
    tapPrompt: "Toque em Criar rotina",
    title: "Monte do seu jeito",
    description:
      "Crie uma rotina manual do zero, gere uma ficha sob medida ou importe o código de um amigo.",
  },
  {
    id: "step-friends-story",
    targetId: "friends-story-btn",
    tabRoute: "/(tabs)/friends",
    tabKey: "friends",
    preSubTab: "FEED",
    tapPrompt: "Toque em Story",
    title: "Stories de 24 horas",
    description:
      "Publique uma foto do treino por 24h para seus amigos curtirem, reagirem e comentarem.",
  },
  {
    id: "step-friends-list",
    targetId: "friends-subtab-friends",
    tabRoute: "/(tabs)/friends",
    tabKey: "friends",
    preSubTab: "FEED",
    onTapSubTab: "FRIENDS",
    tapPrompt: "Toque na aba Amigos",
    title: "Conecte e treine junto",
    description:
      "Adicione amigos pelo nome, código ou QR Code, convide para treinar junto e veja sequências.",
  },
  {
    id: "step-profile-ficha",
    targetId: "profile-subtab-ficha",
    tabRoute: "/(tabs)/profile",
    tabKey: "profile",
    preSubTab: "PROGRESS",
    onTapSubTab: "FICHA",
    tapPrompt: "Toque na aba Ficha",
    title: "Sua ficha técnica",
    description:
      "Informe aparelhos da academia, itens de casa, lesões e esportes para adaptar tudo ao seu corpo.",
  },
  {
    id: "step-profile-settings",
    targetId: "profile-settings-btn",
    tabRoute: "/(tabs)/profile",
    tabKey: "profile",
    preSubTab: "FICHA",
    tapPrompt: "Toque em Configurações",
    title: "Deixe com a sua cara",
    description:
      "Mude temas e cores, escolha o som do alarme, controle sua privacidade LGPD ou reveja este guia.",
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
  subTabDirective: SubTabDirective | null;
  registerTarget: (id: string, node: View | null) => void;
  startTutorial: (manualReplay?: boolean) => void;
  skipTutorial: () => void;
  onTargetTapped: () => void;
  advanceStep: () => void;
}

const TutorialContext = createContext<TutorialContextValue | null>(null);

const storageKeyForUser = (userId: string) =>
  `fitraa_interactive_tutorial_done_v1_${userId}`;

export function TutorialProvider({ children }: { children: React.ReactNode }) {
  const { user, isAuthenticated, isLoading } = useAuth();
  const router = useRouter();
  const segments = useSegments();

  const [isActive, setIsActive] = useState(false);
  const [stepIndex, setStepIndex] = useState(0);
  const [phase, setPhase] = useState<TutorialPhase>("TAP_TARGET");
  const [targetRect, setTargetRect] = useState<TutorialRect | null>(null);
  const [subTabDirective, setSubTabDirective] = useState<SubTabDirective | null>(null);

  const targetsRef = useRef<Map<string, View>>(new Map());
  const autoCheckedUserRef = useRef<string | null>(null);
  const directiveSeqRef = useRef(0);
  const measureTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const currentStep = isActive ? INTERACTIVE_TUTORIAL_STEPS[stepIndex] ?? null : null;

  const registerTarget = useCallback((id: string, node: View | null) => {
    if (node) {
      targetsRef.current.set(id, node);
    } else {
      targetsRef.current.delete(id);
    }
  }, []);

  const markCompleted = useCallback(async () => {
    if (!user?.id) return;
    try {
      await AsyncStorage.setItem(storageKeyForUser(user.id), "done");
    } catch {
      /* ignore */
    }
  }, [user?.id]);

  const measureCurrentTarget = useCallback((targetId: string, attempt = 0) => {
    if (measureTimerRef.current) clearTimeout(measureTimerRef.current);
    const delay = attempt === 0 ? 220 : 180;
    measureTimerRef.current = setTimeout(() => {
      const node = targetsRef.current.get(targetId);
      const { width: winW, height: winH } = Dimensions.get("window");
      if (!node) {
        if (attempt < 6) {
          measureCurrentTarget(targetId, attempt + 1);
        } else {
          setTargetRect(null);
        }
        return;
      }
      node.measureInWindow((x, y, width, height) => {
        const isVisible =
          width > 4 &&
          height > 4 &&
          x >= -4 &&
          x < winW + 4 &&
          y >= -4 &&
          y < winH + 4;
        if (isVisible) {
          setTargetRect({ x, y, width, height });
        } else if (attempt < 6) {
          measureCurrentTarget(targetId, attempt + 1);
        } else {
          setTargetRect(null);
        }
      });
    }, delay);
  }, []);

  const navigateForStep = useCallback(
    (step: TutorialStep) => {
      setTargetRect(null);
      setPhase("TAP_TARGET");
      router.navigate(step.tabRoute);
      if (step.preSubTab && step.tabKey !== "today") {
        directiveSeqRef.current += 1;
        setSubTabDirective({
          tab: step.tabKey,
          subTab: step.preSubTab,
          seq: directiveSeqRef.current,
        });
      }
      measureCurrentTarget(step.targetId, 0);
    },
    [router, measureCurrentTarget]
  );

  const startTutorial = useCallback(
    (manualReplay = false) => {
      if (!isAuthenticated) return;
      if (manualReplay) {
        fitraaNative.vibrate("tap");
      }
      setStepIndex(0);
      setIsActive(true);
      navigateForStep(INTERACTIVE_TUTORIAL_STEPS[0]);
    },
    [isAuthenticated, navigateForStep]
  );

  const skipTutorial = useCallback(() => {
    if (measureTimerRef.current) clearTimeout(measureTimerRef.current);
    fitraaNative.vibrate("tick");
    setIsActive(false);
    setTargetRect(null);
    void markCompleted();
  }, [markCompleted]);

  const onTargetTapped = useCallback(() => {
    if (!currentStep || phase !== "TAP_TARGET") return;
    fitraaNative.vibrate("tap");
    if (currentStep.onTapSubTab && currentStep.tabKey !== "today") {
      directiveSeqRef.current += 1;
      setSubTabDirective({
        tab: currentStep.tabKey,
        subTab: currentStep.onTapSubTab,
        seq: directiveSeqRef.current,
      });
    }
    setPhase("EXPLAINING");
  }, [currentStep, phase]);

  const advanceStep = useCallback(() => {
    if (!isActive) return;
    const nextIdx = stepIndex + 1;
    if (nextIdx >= INTERACTIVE_TUTORIAL_STEPS.length) {
      if (measureTimerRef.current) clearTimeout(measureTimerRef.current);
      fitraaNative.vibrate("workout_done");
      setIsActive(false);
      setTargetRect(null);
      void markCompleted();
      router.navigate("/(tabs)/today");
      return;
    }
    fitraaNative.vibrate("tick");
    setStepIndex(nextIdx);
    navigateForStep(INTERACTIVE_TUTORIAL_STEPS[nextIdx]);
  }, [isActive, stepIndex, markCompleted, navigateForStep, router]);

  // Auto-launch once on first authenticated visit to main tabs after onboarding
  useEffect(() => {
    if (isLoading || !isAuthenticated || !user?.id || !user.onboardingCompleted) {
      return;
    }
    const inTabs = segments[0] === "(tabs)";
    if (!inTabs) return;
    if (autoCheckedUserRef.current === user.id) return;
    autoCheckedUserRef.current = user.id;

    let cancelled = false;
    void (async () => {
      try {
        const done = await AsyncStorage.getItem(storageKeyForUser(user.id));
        if (!done && !cancelled) {
          setTimeout(() => {
            if (!cancelled) {
              startTutorial(false);
            }
          }, 700);
        }
      } catch {
        /* ignore */
      }
    })();

    return () => {
      cancelled = true;
    };
  }, [isLoading, isAuthenticated, user?.id, user?.onboardingCompleted, segments, startTutorial]);

  // Reset cleanly if user logs out
  useEffect(() => {
    if (!isAuthenticated) {
      setIsActive(false);
      setTargetRect(null);
      autoCheckedUserRef.current = null;
    }
  }, [isAuthenticated]);

  const value = useMemo<TutorialContextValue>(
    () => ({
      isActive,
      stepIndex,
      totalSteps: INTERACTIVE_TUTORIAL_STEPS.length,
      currentStep,
      phase,
      targetRect,
      subTabDirective,
      registerTarget,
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
      subTabDirective,
      registerTarget,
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
