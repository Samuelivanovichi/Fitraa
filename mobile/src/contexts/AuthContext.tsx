import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
} from "react";
import {
  GoogleSignin,
  isErrorWithCode,
  statusCodes,
} from "@react-native-google-signin/google-signin";
import {
  applySession,
  bumpSessionGeneration,
  getSessionGeneration,
  GOOGLE_WEB_CLIENT_ID,
  hydrateStoredSession,
  readRefreshToken,
  refreshSessionDetailed,
  registerSessionInvalidatedHandler,
  saveCachedUser,
  warmUpBackend,
} from "../lib/apiClient";
import { authApi, profileApi } from "../lib/endpoints";
import { scheduleBackgroundPreload } from "../lib/backgroundSync";
import { prewarmAllTabsFromDisk } from "../lib/sqliteCache";
import { prewarmTodayFromLocalDisk } from "../lib/localWorkoutStore";
import type {
  LoginRequest,
  RegisterRequest,
  UserProfile,
} from "../lib/types";

interface AuthContextValue {
  user: UserProfile | null;
  isLoading: boolean;
  isAuthenticated: boolean;
  login: (payload: LoginRequest) => Promise<UserProfile>;
  register: (payload: RegisterRequest) => Promise<UserProfile>;
  signInWithGoogleNative: (
    lgpdConsentAccepted?: boolean,
    healthDataConsentAccepted?: boolean
  ) => Promise<UserProfile>;
  logout: () => Promise<void>;
  logoutAll: () => Promise<void>;
  deleteAccount: (payload: {
    currentPassword?: string;
    confirmEmail?: string;
    confirmationPhrase?: string;
  }) => Promise<void>;
  refreshProfile: () => Promise<UserProfile | null>;
  setUser: React.Dispatch<React.SetStateAction<UserProfile | null>>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

let googleConfigured = false;
function ensureGoogleConfigured() {
  if (googleConfigured) return;
  try {
    GoogleSignin.configure({
      webClientId: GOOGLE_WEB_CLIENT_ID,
      offlineAccess: false,
      forceCodeForRefreshToken: false,
    });
    googleConfigured = true;
  } catch {
    /* ignore if native module unavailable in Expo Go */
  }
}

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUserState] = useState<UserProfile | null>(null);
  const [isLoading, setIsLoading] = useState(true);

  const setUser: React.Dispatch<React.SetStateAction<UserProfile | null>> =
    useCallback((updater) => {
      setUserState((prev) => {
        const next =
          typeof updater === "function"
            ? (updater as (p: UserProfile | null) => UserProfile | null)(prev)
            : updater;
        void saveCachedUser(next);
        return next;
      });
    }, []);

  useEffect(() => {
    ensureGoogleConfigured();
    warmUpBackend();
    registerSessionInvalidatedHandler(() => {
      setUserState(null);
    });
    return () => registerSessionInvalidatedHandler(null);
  }, []);

  useEffect(() => {
    if (user?.id) {
      scheduleBackgroundPreload(user.id);
    }
  }, [user?.id]);

  // Offline-first instant boot (< 150ms): NEVER block splash screen on Render!
  useEffect(() => {
    let active = true;
    const startGen = getSessionGeneration();

    const bootstrap = async () => {
      const hydrated = await hydrateStoredSession();
      if (!active || getSessionGeneration() !== startGen) return;

      if (hydrated) {
        // Pré-carrega o cache das 4 abas e o treino de hoje em ~15ms direto do disco antes da tela abrir!
        await Promise.all([
          prewarmAllTabsFromDisk(),
          prewarmTodayFromLocalDisk(),
        ]);
        if (!active || getSessionGeneration() !== startGen) return;

        // Entra IMEDIATAMENTE com todas as abas já abastecidas em memória síncrona (0ms!)
        setUserState(hydrated.user);
        setIsLoading(false);

        // Silently sync fresh token/profile in background — NEVER log out on timeout/offline
        void refreshSessionDetailed().then((outcome) => {
          if (!active || getSessionGeneration() !== startGen) return;
          if (outcome.status === "OK" && outcome.session.user) {
            setUserState(outcome.session.user);
          } else if (outcome.status === "REVOKED") {
            setUserState(null);
          }
        });
        return;
      }

      // Upgrade bridge: if a refresh token already exists from an older version without cachedUser
      const legacyRefresh = await readRefreshToken();
      if (legacyRefresh && active && getSessionGeneration() === startGen) {
        const outcome = await refreshSessionDetailed();
        if (active && getSessionGeneration() === startGen && outcome.status === "OK" && outcome.session.user) {
          setUserState(outcome.session.user);
        }
      }
      if (active) setIsLoading(false);
    };

    void bootstrap();
    return () => {
      active = false;
    };
  }, []);

  const login = useCallback(async (payload: LoginRequest) => {
    const session = await authApi.login(payload);
    setUserState(session.user);
    setIsLoading(false);
    return session.user;
  }, []);

  const register = useCallback(async (payload: RegisterRequest) => {
    const session = await authApi.register(payload);
    setUserState(session.user);
    setIsLoading(false);
    return session.user;
  }, []);

  const signInWithGoogleNative = useCallback(
    async (lgpdConsentAccepted = true, healthDataConsentAccepted = false) => {
      ensureGoogleConfigured();
      try {
        await GoogleSignin.hasPlayServices({
          showPlayServicesUpdateDialog: true,
        });
        try {
          await GoogleSignin.signOut();
        } catch {
          /* ensure account chooser opens cleanly */
        }
        const response = await GoogleSignin.signIn();
        if (response.type === "cancelled") {
          throw new Error("CANCELLED");
        }
        const idToken = response.data?.idToken;
        if (!idToken) {
          throw new Error(
            "Não foi possível obter o token da conta Google. Tente novamente."
          );
        }
        const session = await authApi.loginWithGoogle({
          idToken,
          lgpdConsentAccepted,
          healthDataConsentAccepted,
        });
        setUserState(session.user);
        setIsLoading(false);
        return session.user;
      } catch (err: unknown) {
        if (err instanceof Error && err.message === "CANCELLED") {
          throw err;
        }
        if (isErrorWithCode(err)) {
          if (err.code === statusCodes.SIGN_IN_CANCELLED) {
            throw new Error("CANCELLED");
          }
          if (err.code === statusCodes.IN_PROGRESS) {
            throw new Error("Login com Google já está em andamento.");
          }
          if (err.code === statusCodes.PLAY_SERVICES_NOT_AVAILABLE) {
            throw new Error(
              "Google Play Services indisponível ou desatualizado neste aparelho."
            );
          }
          if (
            String(err.code) === "10" ||
            String(err.message).includes("DEVELOPER_ERROR")
          ) {
            throw new Error(
              "Falta cadastrar a assinatura SHA-1 do APK Android no Google Cloud Console."
            );
          }
        }
        throw err;
      }
    },
    []
  );

  const logout = useCallback(async () => {
    bumpSessionGeneration();
    try {
      await authApi.logout();
    } catch {
      await applySession(null);
    } finally {
      setUserState(null);
    }
  }, []);

  const logoutAll = useCallback(async () => {
    bumpSessionGeneration();
    try {
      await authApi.logoutAll();
    } catch {
      await applySession(null);
    } finally {
      setUserState(null);
    }
  }, []);

  const deleteAccount = useCallback(
    async (payload: {
      currentPassword?: string;
      confirmEmail?: string;
      confirmationPhrase?: string;
    }) => {
      await profileApi.deleteAccount(payload);
      bumpSessionGeneration();
      setUserState(null);
    },
    []
  );

  const refreshProfile = useCallback(async () => {
    try {
      const me = await profileApi.getMe();
      setUser(me);
      return me;
    } catch {
      return null;
    }
  }, [setUser]);

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      isLoading,
      isAuthenticated: Boolean(user),
      login,
      register,
      signInWithGoogleNative,
      logout,
      logoutAll,
      deleteAccount,
      refreshProfile,
      setUser,
    }),
    [
      user,
      isLoading,
      login,
      register,
      signInWithGoogleNative,
      logout,
      logoutAll,
      deleteAccount,
      refreshProfile,
      setUser,
    ]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth deve ser usado dentro de AuthProvider");
  return ctx;
}
