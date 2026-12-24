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
  registerSessionInvalidatedHandler,
  warmUpBackend,
} from "../lib/apiClient";
import { authApi, profileApi } from "../lib/endpoints";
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
  signInWithGoogleNative: (lgpdConsentAccepted?: boolean) => Promise<UserProfile>;
  logout: () => Promise<void>;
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
  const [user, setUser] = useState<UserProfile | null>(null);
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    ensureGoogleConfigured();
    warmUpBackend();
    registerSessionInvalidatedHandler(() => {
      setUser(null);
    });
    return () => registerSessionInvalidatedHandler(null);
  }, []);

  useEffect(() => {
    let active = true;
    const startGen = getSessionGeneration();

    const bootstrap = async () => {
      try {
        const session = await authApi.refresh();
        if (!active || getSessionGeneration() !== startGen) return;
        if (session?.user) {
          setUser(session.user);
        } else {
          setUser(null);
        }
      } catch {
        if (!active || getSessionGeneration() !== startGen) return;
        setUser(null);
      } finally {
        if (active) setIsLoading(false);
      }
    };

    void bootstrap();
    return () => {
      active = false;
    };
  }, []);

  const login = useCallback(async (payload: LoginRequest) => {
    const session = await authApi.login(payload);
    setUser(session.user);
    setIsLoading(false);
    return session.user;
  }, []);

  const register = useCallback(async (payload: RegisterRequest) => {
    const session = await authApi.register(payload);
    setUser(session.user);
    setIsLoading(false);
    return session.user;
  }, []);

  const signInWithGoogleNative = useCallback(
    async (lgpdConsentAccepted = true) => {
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
            "Nao foi possivel obter o token da conta Google. Tente novamente."
          );
        }
        const session = await authApi.loginWithGoogle({
          idToken,
          lgpdConsentAccepted,
        });
        setUser(session.user);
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
            throw new Error("Login com Google ja esta em andamento.");
          }
          if (err.code === statusCodes.PLAY_SERVICES_NOT_AVAILABLE) {
            throw new Error(
              "Google Play Services indisponivel ou desatualizado neste aparelho."
            );
          }
          if (String(err.code) === "10" || String(err.message).includes("DEVELOPER_ERROR")) {
            throw new Error(
              "Falta cadastrar a assinatura SHA-1 do APK Android no Google Cloud Console (Cliente OAuth Android)."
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
      setUser(null);
    }
  }, []);

  const refreshProfile = useCallback(async () => {
    try {
      const me = await profileApi.getMe();
      setUser(me);
      return me;
    } catch {
      return null;
    }
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      isLoading,
      isAuthenticated: Boolean(user),
      login,
      register,
      signInWithGoogleNative,
      logout,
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
      refreshProfile,
    ]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth deve ser usado dentro de AuthProvider");
  return ctx;
}
