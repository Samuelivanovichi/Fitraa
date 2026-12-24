"use client";

import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
} from "react";
import {
  bumpSessionGeneration,
  getSessionGeneration,
  registerSessionInvalidatedHandler,
  setAccessToken,
} from "@/lib/api/client";
import { authApi, profileApi } from "@/lib/api/endpoints";
import type {
  GoogleLoginRequest,
  LoginRequest,
  RegisterRequest,
  UserProfile,
} from "@/lib/api/types";

interface AuthContextValue {
  user: UserProfile | null;
  isLoading: boolean;
  isAuthenticated: boolean;
  login: (payload: LoginRequest) => Promise<UserProfile>;
  register: (payload: RegisterRequest) => Promise<UserProfile>;
  loginWithGoogle: (payload: GoogleLoginRequest) => Promise<UserProfile>;
  logout: () => Promise<void>;
  refreshProfile: () => Promise<UserProfile | null>;
  setUser: React.Dispatch<React.SetStateAction<UserProfile | null>>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    registerSessionInvalidatedHandler(() => {
      setUser(null);
    });
    return () => {
      registerSessionInvalidatedHandler(null);
    };
  }, []);

  useEffect(() => {
    let active = true;
    const startGen = getSessionGeneration();

    const bootstrap = async () => {
      try {
        const session = await authApi.refresh();
        if (!active || getSessionGeneration() !== startGen) return;
        if (session) {
          setAccessToken(session.accessToken, { bumpGeneration: false });
          setUser(session.user);
        } else {
          setAccessToken(null, { bumpGeneration: false });
          setUser(null);
        }
      } catch {
        if (!active || getSessionGeneration() !== startGen) return;
        setAccessToken(null, { bumpGeneration: false });
        setUser(null);
      } finally {
        if (active) {
          setIsLoading(false);
        }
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

  const loginWithGoogle = useCallback(async (payload: GoogleLoginRequest) => {
    const session = await authApi.loginWithGoogle(payload);
    setUser(session.user);
    setIsLoading(false);
    return session.user;
  }, []);

  const logout = useCallback(async () => {
    bumpSessionGeneration();
    try {
      await authApi.logout();
    } catch {
      /* clear local state anyway */
    } finally {
      setAccessToken(null);
      setUser(null);
    }
  }, []);

  const refreshProfile = useCallback(async () => {
    try {
      const profile = await profileApi.getMe();
      setUser(profile);
      return profile;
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
      loginWithGoogle,
      logout,
      refreshProfile,
      setUser,
    }),
    [user, isLoading, login, register, loginWithGoogle, logout, refreshProfile]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error("useAuth deve ser utilizado dentro de AuthProvider.");
  }
  return ctx;
}
