import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, Observable, TimeoutError, catchError, of, retry, tap, throwError, timeout, timer } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  AuthResponse,
  LoginRequest,
  RegisterRequest,
  UserDto,
  ProfileUpdateRequest,
  UserProfileFull,
  UserProfileFullUpdateRequest,
  UserPreferences,
  ChangePasswordRequest,
  ForgotPasswordRequest,
  ResetPasswordRequest,
  OtpVerificationRequest,
  OtpRequestResponse,
  OtpResetPasswordRequest,
  OAuthStatusResponse,
  OAuthUrlResponse,
  OAuthExchangeRequest
} from '../models/auth.model';

export type AuthModalMode = 'LOGIN' | 'REGISTER' | 'FORGOT' | 'RESET';

export interface AuthModalState {
  open: boolean;
  mode: AuthModalMode;
  returnUrl?: string;
  resetToken?: string;
}

@Injectable({
  providedIn: 'root'
})
export class AuthService {
  private http = inject(HttpClient);
  private tokenKey = 'careeriq_jwt_token';
  private userKey = 'careeriq_current_user';

  private baseUrl = environment.apiBaseUrl;

  private currentUserSubject = new BehaviorSubject<UserDto | null>(this.getStoredUser());
  public currentUser$ = this.currentUserSubject.asObservable();

  private isAuthenticatedSubject = new BehaviorSubject<boolean>(!!this.getToken());
  public isAuthenticated$ = this.isAuthenticatedSubject.asObservable();

  private authModalStateSubject = new BehaviorSubject<AuthModalState>({
    open: false,
    mode: 'LOGIN'
  });
  public authModalState$ = this.authModalStateSubject.asObservable();

  private getStoredUser(): UserDto | null {
    const raw = localStorage.getItem(this.userKey);
    if (!raw) return null;
    try {
      return JSON.parse(raw);
    } catch {
      return null;
    }
  }

  public getToken(): string | null {
    return localStorage.getItem(this.tokenKey);
  }

  public getCurrentUserSnapshot(): UserDto | null {
    return this.currentUserSubject.value;
  }

  public isAuthenticated(): boolean {
    const token = this.getToken();
    if (!token) return false;
    try {
      const parts = token.split('.');
      if (parts.length === 3) {
        const payload = JSON.parse(atob(parts[1]));
        if (payload.exp && Date.now() >= payload.exp * 1000) {
          this.logout();
          return false;
        }
      }
    } catch {
      // If parsing fails, fall back to checking presence of token
    }
    return true;
  }

  public openAuthModal(mode: AuthModalMode = 'LOGIN', returnUrl?: string, resetToken?: string): void {
    this.authModalStateSubject.next({
      open: true,
      mode,
      returnUrl,
      resetToken
    });
  }

  public openLoginModal(returnUrl?: string): void {
    this.openAuthModal('LOGIN', returnUrl);
  }

  public openRegisterModal(returnUrl?: string): void {
    this.openAuthModal('REGISTER', returnUrl);
  }

  public closeAuthModal(): void {
    const current = this.authModalStateSubject.value;
    this.authModalStateSubject.next({
      ...current,
      open: false
    });
  }

  public register(req: RegisterRequest): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.baseUrl}/auth/register`, req).pipe(
      tap((res) => this.handleAuthSuccess(res))
    );
  }

  public login(req: LoginRequest): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.baseUrl}/auth/login`, req).pipe(
      tap((res) => this.handleAuthSuccess(res))
    );
  }

  public logout(): void {
    localStorage.removeItem(this.tokenKey);
    localStorage.removeItem(this.userKey);
    this.currentUserSubject.next(null);
    this.isAuthenticatedSubject.next(false);
  }

  public loadCurrentUser(): Observable<UserDto | null> {
    const token = this.getToken();
    if (!token) {
      return of(null);
    }
    if (!this.isAuthenticated()) {
      return of(null);
    }
    return this.http.get<UserDto>(`${this.baseUrl}/auth/me`).pipe(
      tap((user) => {
        localStorage.setItem(this.userKey, JSON.stringify(user));
        this.currentUserSubject.next(user);
        this.isAuthenticatedSubject.next(true);
      }),
      catchError((error) => {
        if (error?.status === 401 || error?.status === 403) {
          this.logout();
          return of(null);
        }
        return of(this.getStoredUser());
      })
    );
  }

  public updateProfile(req: ProfileUpdateRequest): Observable<UserDto> {
    return this.http.put<UserDto>(`${this.baseUrl}/auth/profile`, req).pipe(
      tap((user) => {
        localStorage.setItem(this.userKey, JSON.stringify(user));
        this.currentUserSubject.next(user);
      })
    );
  }

  public getFullProfile(): Observable<UserProfileFull> {
    return this.http.get<UserProfileFull>(`${this.baseUrl}/auth/profile-full`);
  }

  public updateFullProfile(req: UserProfileFullUpdateRequest): Observable<UserProfileFull> {
    return this.http.put<UserProfileFull>(`${this.baseUrl}/auth/profile-full`, req).pipe(
      tap((profile) => {
        const current = this.currentUserSubject.value;
        if (current) {
          const updated: UserDto = {
            ...current,
            fullName: profile.fullName,
            mobileNumber: profile.mobileNumber
          };
          localStorage.setItem(this.userKey, JSON.stringify(updated));
          this.currentUserSubject.next(updated);
        }
      })
    );
  }

  public getPreferences(): Observable<UserPreferences> {
    return this.http.get<UserPreferences>(`${this.baseUrl}/auth/preferences`);
  }

  public updatePreferences(req: UserPreferences): Observable<UserPreferences> {
    return this.http.put<UserPreferences>(`${this.baseUrl}/auth/preferences`, req);
  }

  public changePassword(req: ChangePasswordRequest): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(`${this.baseUrl}/auth/change-password`, req);
  }

  public forgotPassword(req: ForgotPasswordRequest): Observable<{ message: string; resetToken?: string; cooldownSeconds?: number }> {
    return this.http.post<{ message: string; resetToken?: string; cooldownSeconds?: number }>(`${this.baseUrl}/auth/forgot-password`, req);
  }

  public requestPasswordResetOtp(identifier: string): Observable<OtpRequestResponse> {
    return this.http.post<OtpRequestResponse>(`${this.baseUrl}/auth/forgot-password`, { identifier });
  }

  public verifyOtp(req: OtpVerificationRequest): Observable<{ message: string; resetToken: string }> {
    return this.http.post<{ message: string; resetToken: string }>(`${this.baseUrl}/auth/verify-otp`, req);
  }

  public resetPassword(req: ResetPasswordRequest): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(`${this.baseUrl}/auth/reset-password`, req);
  }

  public resetPasswordWithOtp(req: OtpResetPasswordRequest): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(`${this.baseUrl}/auth/reset-password`, req);
  }

  public readonly OAUTH_REQUEST_TIMEOUT_MS = 25_000;
  public readonly OAUTH_RETRY_DELAY_MS = 4_000;
  public readonly OAUTH_MAX_RETRIES = 2;

  private isRetryableOAuthError(error: unknown): boolean {
    if (error instanceof TimeoutError || (error as { name?: string })?.name === 'TimeoutError') {
      return true;
    }
    const status = (error as { status?: unknown })?.status;
    return status === 0 || status === 502 || status === 503 || status === 504;
  }

  public getOAuthStatus(): Observable<OAuthStatusResponse> {
    return this.http.get<OAuthStatusResponse>(`${this.baseUrl}/auth/oauth2/status`);
  }

  public getOAuthAuthorizationUrl(provider: 'google' | 'github'): Observable<OAuthUrlResponse> {
    return this.http.get<OAuthUrlResponse>(`${this.baseUrl}/auth/oauth2/authorize/${provider}`).pipe(
      timeout(this.OAUTH_REQUEST_TIMEOUT_MS),
      retry({
        count: this.OAUTH_MAX_RETRIES,
        delay: (error) => {
          if (!this.isRetryableOAuthError(error)) {
            return throwError(() => error);
          }
          return timer(this.OAUTH_RETRY_DELAY_MS);
        }
      })
    );
  }

  public exchangeOAuthCode(provider: string, req: OAuthExchangeRequest): Observable<AuthResponse> {
    const normProvider = provider ? provider.trim().toLowerCase() : 'google';
    return this.http.post<AuthResponse>(`${this.baseUrl}/auth/oauth2/exchange/${normProvider}`, req).pipe(
      timeout(this.OAUTH_REQUEST_TIMEOUT_MS),
      tap((res) => this.handleAuthSuccess(res))
    );
  }

  public exchangeOAuthCodeGeneric(req: OAuthExchangeRequest): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.baseUrl}/auth/oauth2/exchange`, req).pipe(
      timeout(this.OAUTH_REQUEST_TIMEOUT_MS),
      tap((res) => this.handleAuthSuccess(res))
    );
  }

  public handleAuthSuccess(res: AuthResponse): void {
    localStorage.setItem(this.tokenKey, res.token);
    const user: UserDto = res.user ? res.user : {
      id: 0,
      email: res.email || '',
      fullName: res.fullName || res.username || '',
      username: res.username
    };
    localStorage.setItem(this.userKey, JSON.stringify(user));
    this.currentUserSubject.next(user);
    this.isAuthenticatedSubject.next(true);
  }
}
