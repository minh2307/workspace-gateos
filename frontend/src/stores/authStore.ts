import { create } from 'zustand';
import type { TokenResponse, User, UserResponse, UserRole } from '../types';
import { STORAGE_KEYS } from '../constants';
import { authService } from '../services/authService';

interface AuthState {
  user: User | null;
  accessToken: string | null;
  refreshToken: string | null;
  isAuthenticated: boolean;
  isHydrated: boolean;
  isLoading: boolean;
  login: (token: TokenResponse) => User;
  initialize: () => Promise<void>;
  logout: () => Promise<void>;
  setLoading: (value: boolean) => void;
  hasRole: (role: UserRole) => boolean;
}

export function resolveRole(response: UserResponse): UserRole {
  const codes = response.roles.map(role => role.code.toUpperCase());
  if (codes.some(code => code.includes('ADMIN'))) return 'ADMIN';
  if (codes.some(code => code.includes('STAFF') || code.includes('EMPLOYEE'))) return 'EMPLOYEE';
  return 'CUSTOMER';
}

function toUser(response: UserResponse): User {
  return { id: response.id, fullName: response.username, email: response.email, role: resolveRole(response) };
}

function clearStorage(): void {
  localStorage.removeItem(STORAGE_KEYS.ACCESS_TOKEN);
  localStorage.removeItem(STORAGE_KEYS.REFRESH_TOKEN);
  localStorage.removeItem(STORAGE_KEYS.USER);
}

const existingToken = localStorage.getItem(STORAGE_KEYS.ACCESS_TOKEN);

export const useAuthStore = create<AuthState>((set, get) => ({
  user: null,
  accessToken: existingToken,
  refreshToken: localStorage.getItem(STORAGE_KEYS.REFRESH_TOKEN),
  isAuthenticated: false,
  isHydrated: !existingToken,
  isLoading: false,
  login: token => {
    const user = toUser(token.user);
    localStorage.setItem(STORAGE_KEYS.ACCESS_TOKEN, token.accessToken);
    localStorage.setItem(STORAGE_KEYS.REFRESH_TOKEN, token.refreshToken);
    // UI summary is a cache only; role is revalidated by /auth/me on reload.
    localStorage.setItem(STORAGE_KEYS.USER, JSON.stringify(user));
    set({ user, accessToken: token.accessToken, refreshToken: token.refreshToken,
      isAuthenticated: true, isHydrated: true });
    return user;
  },
  initialize: async () => {
    if (!localStorage.getItem(STORAGE_KEYS.ACCESS_TOKEN)) {
      set({ user: null, isAuthenticated: false, isHydrated: true });
      return;
    }
    try {
      const response = await authService.getMe();
      const user = toUser(response.data);
      localStorage.setItem(STORAGE_KEYS.USER, JSON.stringify(user));
      set({ user, accessToken: localStorage.getItem(STORAGE_KEYS.ACCESS_TOKEN),
        refreshToken: localStorage.getItem(STORAGE_KEYS.REFRESH_TOKEN), isAuthenticated: true, isHydrated: true });
    } catch {
      clearStorage();
      set({ user: null, accessToken: null, refreshToken: null, isAuthenticated: false, isHydrated: true });
    }
  },
  logout: async () => {
    await authService.logout();
    clearStorage();
    set({ user: null, accessToken: null, refreshToken: null, isAuthenticated: false, isHydrated: true });
  },
  setLoading: value => set({ isLoading: value }),
  hasRole: role => get().user?.role === role,
}));
