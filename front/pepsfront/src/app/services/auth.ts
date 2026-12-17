/**
 * AuthService
 * Authentication against the Spring backend (HttpOnly JWT cookie).
 *
 * Access model:
 * - ROLE_ADMIN: full access, receives every species in supervisedSpecies
 * - ROLE_SOIGNEUR: read/write on their supervised species
 * - ROLE_CHERCHEUR: read-only on their supervised species
 * The session snapshot is kept in sessionStorage so the UI survives a refresh,
 * then confirmed against GET /auth/me.
 *
 * @author Anas EL HOUDI, María Paz MUÑOZ ESPEJO
 */
import { Injectable, signal, inject, computed, PLATFORM_ID } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { environment } from '../../environments/environment';
import { AuthResponse, Species } from '../models/interfaces';

const SESSION_KEY = 'peps_auth_session';

interface StoredSession {
  userId: number;
  login: string;
  role: string;
  supervisedSpecies: Species[];
}

@Injectable({
  providedIn: 'root',
})
export class AuthService {
  private http = inject(HttpClient);
  private platformId = inject(PLATFORM_ID);
  private readonly baseUrl = (environment as any).apiUrl;

  private readonly isLoggedIn = signal(false);
  private readonly userId = signal<number | null>(null);
  private readonly userLogin = signal<string>('');
  private readonly userRole = signal<string>('');
  private readonly species = signal<Species[]>([]);
  /** True once the session check against the backend is complete (prevents a login flash). */
  private readonly initialized = signal(false);

  isAuthenticated = this.isLoggedIn.asReadonly();
  currentUserId = this.userId.asReadonly();
  currentLogin = this.userLogin.asReadonly();
  currentRole = this.userRole.asReadonly();
  /** Species the user may see (all species for admins). */
  supervisedSpecies = this.species.asReadonly();
  isInitialized = this.initialized.asReadonly();

  isAdmin = computed(() => this.userRole() === 'ROLE_ADMIN');

  /** Admins and caretakers can modify data; researchers are read-only. */
  canEdit = computed(() => this.userRole() === 'ROLE_ADMIN' || this.userRole() === 'ROLE_SOIGNEUR');

  constructor() {
    this.restoreFromStorage();

    if (this.isBrowser()) {
      this.verifySession();
    } else {
      this.initialized.set(true);
    }
  }

  private isBrowser(): boolean {
    return isPlatformBrowser(this.platformId);
  }

  /** Fast synchronous restore so the UI can render immediately after a refresh. */
  private restoreFromStorage(): void {
    if (!this.isBrowser()) return;
    try {
      const stored = sessionStorage.getItem(SESSION_KEY);
      if (stored) {
        this.applySession(JSON.parse(stored));
      }
    } catch {
      this.clearSession();
    }
  }

  /** Ground truth: asks the backend whether the jwt cookie is still valid. */
  private async verifySession(): Promise<void> {
    try {
      const response = await firstValueFrom(
        this.http.get<AuthResponse>(`${this.baseUrl}/auth/me`, { withCredentials: true }),
      );
      this.storeSession(response);
    } catch {
      if (this.isLoggedIn()) {
        console.warn('[AuthService] Session invalidated by server.');
        this.logoutLocally();
      }
    } finally {
      this.initialized.set(true);
    }
  }

  private applySession(session: StoredSession): void {
    this.userId.set(session.userId);
    this.userLogin.set(session.login);
    this.userRole.set(session.role);
    this.species.set(session.supervisedSpecies ?? []);
    this.isLoggedIn.set(true);
  }

  private storeSession(response: AuthResponse): void {
    const session: StoredSession = {
      userId: response.userId,
      login: response.login,
      role: response.role,
      supervisedSpecies: response.supervisedSpecies ?? [],
    };
    this.applySession(session);
    if (this.isBrowser()) {
      sessionStorage.setItem(SESSION_KEY, JSON.stringify(session));
    }
  }

  private clearSession(): void {
    if (!this.isBrowser()) return;
    sessionStorage.removeItem(SESSION_KEY);
  }

  async login(login: string, password: string): Promise<{ success: boolean; error?: string }> {
    if (!login || !password) {
      return { success: false, error: 'Login et mot de passe requis.' };
    }

    try {
      const response = await firstValueFrom(
        this.http.post<AuthResponse>(
          `${this.baseUrl}/auth/login`,
          { login, password },
          { withCredentials: true },
        ),
      );
      this.storeSession(response);
      return { success: true };
    } catch {
      return { success: false, error: 'Login ou mot de passe incorrect' };
    }
  }

  logout(): void {
    this.http
      .post(`${this.baseUrl}/auth/logout`, {}, { withCredentials: true })
      .subscribe({ error: () => { /* ignore */ } });
    this.logoutLocally();
  }

  /** Called when the backend rejects the jwt cookie (401): clears the local session only. */
  expireSession(): void {
    this.logoutLocally();
  }

  private logoutLocally(): void {
    this.isLoggedIn.set(false);
    this.userId.set(null);
    this.userLogin.set('');
    this.userRole.set('');
    this.species.set([]);
    this.clearSession();
  }
}
