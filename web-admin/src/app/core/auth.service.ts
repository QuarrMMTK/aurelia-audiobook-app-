import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { environment } from '../../environments/environment';
import { ApiResponse, AuthResponse, UserProfile, UserRole } from './models';

const TOKEN_KEY = 'audiobook_admin_token';
const USER_KEY = 'audiobook_admin_user';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  readonly token = signal<string | null>(localStorage.getItem(TOKEN_KEY));
  readonly user = signal<UserProfile | null>(this.readStoredUser());
  readonly isAuthenticated = computed(() => Boolean(this.token() && this.user()));
  readonly role = computed<UserRole | null>(() => this.user()?.role ?? null);

  async login(email: string, password: string): Promise<UserProfile> {
    const res = await firstValueFrom(
      this.http.post<ApiResponse<AuthResponse>>(`${environment.apiBaseUrl}/auth/login`, {
        email,
        password
      })
    );
    const { accessToken, user } = res.data;
    if (user.role === 'USER' || user.role === 'PREMIUM_USER') {
      throw new Error('Listener accounts must use the mobile app. Sign in with Uploader, Moderator, or Super Admin.');
    }
    this.token.set(accessToken);
    this.user.set(user);
    localStorage.setItem(TOKEN_KEY, accessToken);
    localStorage.setItem(USER_KEY, JSON.stringify(user));
    return user;
  }

  async refreshMe(): Promise<UserProfile | null> {
    if (!this.token()) {
      return null;
    }
    try {
      const res = await firstValueFrom(
        this.http.get<ApiResponse<UserProfile>>(`${environment.apiBaseUrl}/auth/me`)
      );
      this.user.set(res.data);
      localStorage.setItem(USER_KEY, JSON.stringify(res.data));
      return res.data;
    } catch {
      this.logout();
      return null;
    }
  }

  logout(): void {
    this.token.set(null);
    this.user.set(null);
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
    void this.router.navigate(['/login']);
  }

  hasAnyRole(roles: UserRole[]): boolean {
    const current = this.role();
    return current !== null && roles.includes(current);
  }

  defaultRouteForRole(role: UserRole | null): string {
    switch (role) {
      case 'SUPER_ADMIN':
        return '/owner';
      case 'MODERATOR':
        return '/moderation';
      case 'UPLOADER':
      default:
        return '/studio';
    }
  }

  private readStoredUser(): UserProfile | null {
    const raw = localStorage.getItem(USER_KEY);
    if (!raw) {
      return null;
    }
    try {
      return JSON.parse(raw) as UserProfile;
    } catch {
      return null;
    }
  }
}
