import { Injectable, inject } from '@angular/core';
import { BehaviorSubject, Observable } from 'rxjs';
import { AuthService } from './auth.service';
import { UserPreferences } from '../models/auth.model';

export type ThemeMode = 'dark' | 'light' | 'system';
export type AccentColor = 'indigo' | 'emerald' | 'violet' | 'cyan' | 'rose';
export type FontSize = 'small' | 'medium' | 'large';

export interface AccentOption {
  key: AccentColor;
  name: string;
  color: string;
  primaryLight: string;
  primaryDark: string;
  gradient: string;
  glow: string;
  focus: string;
}

export const ACCENT_PALETTES: Record<AccentColor, AccentOption> = {
  indigo: {
    key: 'indigo',
    name: 'Indigo Aura',
    color: '#6366f1',
    primaryLight: '#818cf8',
    primaryDark: '#4f46e5',
    gradient: 'linear-gradient(135deg, #6366f1 0%, #8b5cf6 50%, #06b6d4 100%)',
    glow: '0 0 24px rgba(99, 102, 241, 0.35)',
    focus: 'rgba(99, 102, 241, 0.5)'
  },
  emerald: {
    key: 'emerald',
    name: 'Emerald Focus',
    color: '#10b981',
    primaryLight: '#34d399',
    primaryDark: '#059669',
    gradient: 'linear-gradient(135deg, #10b981 0%, #059669 50%, #06b6d4 100%)',
    glow: '0 0 24px rgba(16, 185, 129, 0.35)',
    focus: 'rgba(16, 185, 129, 0.5)'
  },
  violet: {
    key: 'violet',
    name: 'Royal Violet',
    color: '#8b5cf6',
    primaryLight: '#a78bfa',
    primaryDark: '#7c3aed',
    gradient: 'linear-gradient(135deg, #8b5cf6 0%, #a855f7 50%, #ec4899 100%)',
    glow: '0 0 24px rgba(139, 92, 246, 0.35)',
    focus: 'rgba(139, 92, 246, 0.5)'
  },
  cyan: {
    key: 'cyan',
    name: 'Cyan Velocity',
    color: '#06b6d4',
    primaryLight: '#38bdf8',
    primaryDark: '#0891b2',
    gradient: 'linear-gradient(135deg, #06b6d4 0%, #3b82f6 50%, #6366f1 100%)',
    glow: '0 0 24px rgba(6, 182, 212, 0.35)',
    focus: 'rgba(6, 182, 212, 0.5)'
  },
  rose: {
    key: 'rose',
    name: 'Rose Radiance',
    color: '#f43f5e',
    primaryLight: '#fb7185',
    primaryDark: '#e11d48',
    gradient: 'linear-gradient(135deg, #f43f5e 0%, #ec4899 50%, #8b5cf6 100%)',
    glow: '0 0 24px rgba(244, 63, 94, 0.35)',
    focus: 'rgba(244, 63, 94, 0.5)'
  }
};

@Injectable({
  providedIn: 'root'
})
export class ThemeService {
  private authService = inject(AuthService);

  private readonly THEME_KEY = 'careeriq_theme';
  private readonly ACCENT_KEY = 'careeriq_accent';
  private readonly FONT_SIZE_KEY = 'careeriq_fontsize';
  private readonly SIDEBAR_KEY = 'careeriq_sidebar_collapsed';
  private readonly MOTION_KEY = 'careeriq_reduced_motion';

  private themeSubject = new BehaviorSubject<ThemeMode>('dark');
  public theme$: Observable<ThemeMode> = this.themeSubject.asObservable();

  private accentSubject = new BehaviorSubject<AccentColor>('indigo');
  public accent$: Observable<AccentColor> = this.accentSubject.asObservable();

  private fontSizeSubject = new BehaviorSubject<FontSize>('medium');
  public fontSize$: Observable<FontSize> = this.fontSizeSubject.asObservable();

  private sidebarCollapsedSubject = new BehaviorSubject<boolean>(false);
  public sidebarCollapsed$: Observable<boolean> = this.sidebarCollapsedSubject.asObservable();

  private reducedMotionSubject = new BehaviorSubject<boolean>(false);
  public reducedMotion$: Observable<boolean> = this.reducedMotionSubject.asObservable();

  private systemMediaQuery: MediaQueryList | null = null;
  private mediaQueryListener: ((e: MediaQueryListEvent) => void) | null = null;

  constructor() {
    this.initFromLocalStorage();
    this.setupSystemColorSchemeListener();
    this.syncFromBackendWhenLoggedIn();
  }

  private getUserScopedKey(baseKey: string, userIdOrEmail?: string | number | null): string {
    if (!userIdOrEmail) {
      const user = this.authService.getCurrentUserSnapshot();
      userIdOrEmail = user ? (user.id || user.email) : null;
    }
    return userIdOrEmail ? `${baseKey}_${userIdOrEmail}` : baseKey;
  }

  private initFromLocalStorage(): void {
    if (typeof window === 'undefined') return;

    try {
      const user = this.authService.getCurrentUserSnapshot();
      const userKey = this.getUserScopedKey(this.THEME_KEY, user ? (user.id || user.email) : null);

      // Check user-scoped preference first, then global fallback, defaulting strictly to 'dark'
      const storedTheme = (
        localStorage.getItem(userKey) ||
        localStorage.getItem(this.THEME_KEY) ||
        'dark'
      ).toLowerCase() as ThemeMode;

      const validTheme: ThemeMode = ['dark', 'light', 'system'].includes(storedTheme) ? storedTheme : 'dark';
      this.themeSubject.next(validTheme);

      const storedAccent = (localStorage.getItem(this.ACCENT_KEY) || 'indigo').toLowerCase() as AccentColor;
      const validAccent: AccentColor = ACCENT_PALETTES[storedAccent] ? storedAccent : 'indigo';
      this.accentSubject.next(validAccent);

      const storedFont = (localStorage.getItem(this.FONT_SIZE_KEY) || 'medium').toLowerCase() as FontSize;
      const validFont: FontSize = ['small', 'medium', 'large'].includes(storedFont) ? storedFont : 'medium';
      this.fontSizeSubject.next(validFont);

      const storedSidebar = localStorage.getItem(this.SIDEBAR_KEY) === 'true';
      this.sidebarCollapsedSubject.next(storedSidebar);

      const storedMotion = localStorage.getItem(this.MOTION_KEY) === 'true';
      this.reducedMotionSubject.next(storedMotion);

      this.applyDomProperties();
    } catch {
      this.applyDomProperties();
    }
  }

  private setupSystemColorSchemeListener(): void {
    if (typeof window === 'undefined' || !window.matchMedia) return;

    try {
      this.systemMediaQuery = window.matchMedia('(prefers-color-scheme: dark)');
      this.mediaQueryListener = (e: MediaQueryListEvent) => {
        // ONLY update if user explicitly selected 'system'
        if (this.themeSubject.value === 'system') {
          this.applyEffectiveTheme('system');
        }
      };

      if (this.systemMediaQuery.addEventListener) {
        this.systemMediaQuery.addEventListener('change', this.mediaQueryListener);
      } else if ((this.systemMediaQuery as any).addListener) {
        (this.systemMediaQuery as any).addListener(this.mediaQueryListener);
      }
    } catch (err) {
      console.warn('System color-scheme listener error:', err);
    }
  }

  private syncFromBackendWhenLoggedIn(): void {
    this.authService.currentUser$.subscribe((user) => {
      if (user) {
        const userKey = this.getUserScopedKey(this.THEME_KEY, user.id || user.email);
        const localTheme = typeof localStorage !== 'undefined' ? localStorage.getItem(userKey) as ThemeMode : null;

        if (localTheme && ['dark', 'light', 'system'].includes(localTheme)) {
          // Explicit local preference exists for this authenticated user -> enforce it
          this.setTheme(localTheme, true, false);
          // Reconcile with backend in background
          this.authService.getPreferences().subscribe({
            next: (prefs) => {
              if (prefs && prefs.theme?.toLowerCase() !== localTheme) {
                this.savePreferencesToBackend().subscribe({ error: () => {} });
              }
            },
            error: () => {}
          });
        } else {
          // No local preference recorded yet -> fetch from backend or default to dark
          this.authService.getPreferences().subscribe({
            next: (prefs) => {
              if (prefs && prefs.theme) {
                const t = prefs.theme.toLowerCase() as ThemeMode;
                if (['dark', 'light', 'system'].includes(t)) {
                  this.setTheme(t, true, false);
                } else {
                  this.setTheme('dark', true, false);
                }
              } else {
                this.setTheme('dark', true, false);
              }
              if (prefs) {
                if (prefs.accentColor) {
                  const a = prefs.accentColor.toLowerCase() as AccentColor;
                  if (ACCENT_PALETTES[a]) this.setAccent(a, false);
                }
                if (prefs.fontSize) {
                  const f = prefs.fontSize.toLowerCase() as FontSize;
                  if (['small', 'medium', 'large'].includes(f)) this.setFontSize(f, false);
                }
                if (prefs.sidebarCollapsed !== undefined) {
                  this.setSidebarCollapsed(!!prefs.sidebarCollapsed, false);
                }
                if (prefs.reducedMotion !== undefined) {
                  this.setReducedMotion(!!prefs.reducedMotion, false);
                }
              }
            },
            error: () => {
              this.setTheme('dark', true, false);
            }
          });
        }
      }
    });
  }

  public get currentTheme(): ThemeMode {
    return this.themeSubject.value;
  }

  public get currentAccent(): AccentColor {
    return this.accentSubject.value;
  }

  public get currentFontSize(): FontSize {
    return this.fontSizeSubject.value;
  }

  public get isSidebarCollapsed(): boolean {
    return this.sidebarCollapsedSubject.value;
  }

  public get isReducedMotion(): boolean {
    return this.reducedMotionSubject.value;
  }

  public setTheme(theme: ThemeMode, persistLocal: boolean = true, syncBackend: boolean = true): void {
    const validTheme: ThemeMode = ['dark', 'light', 'system'].includes(theme) ? theme : 'dark';
    this.themeSubject.next(validTheme);

    if (persistLocal && typeof localStorage !== 'undefined') {
      localStorage.setItem(this.THEME_KEY, validTheme);

      const user = this.authService.getCurrentUserSnapshot();
      if (user && (user.id || user.email)) {
        const userKey = this.getUserScopedKey(this.THEME_KEY, user.id || user.email);
        localStorage.setItem(userKey, validTheme);
      }
    }

    this.applyEffectiveTheme(validTheme);

    if (syncBackend && this.authService.isAuthenticated()) {
      this.savePreferencesToBackend().subscribe({
        error: (err) => console.warn('Could not sync theme preference to backend:', err)
      });
    }
  }

  public setAccent(accent: AccentColor, persistLocal: boolean = true): void {
    if (!ACCENT_PALETTES[accent]) accent = 'indigo';
    this.accentSubject.next(accent);
    if (persistLocal && typeof localStorage !== 'undefined') {
      localStorage.setItem(this.ACCENT_KEY, accent);
    }
    this.applyAccentVariables(accent);
  }

  public setFontSize(fontSize: FontSize, persistLocal: boolean = true): void {
    this.fontSizeSubject.next(fontSize);
    if (persistLocal && typeof localStorage !== 'undefined') {
      localStorage.setItem(this.FONT_SIZE_KEY, fontSize);
    }
    this.applyFontSize(fontSize);
  }

  public setSidebarCollapsed(collapsed: boolean, persistLocal: boolean = true): void {
    this.sidebarCollapsedSubject.next(collapsed);
    if (persistLocal && typeof localStorage !== 'undefined') {
      localStorage.setItem(this.SIDEBAR_KEY, collapsed ? 'true' : 'false');
    }
  }

  public toggleSidebar(): void {
    this.setSidebarCollapsed(!this.sidebarCollapsedSubject.value, true);
  }

  public setReducedMotion(reduced: boolean, persistLocal: boolean = true): void {
    this.reducedMotionSubject.next(reduced);
    if (persistLocal && typeof localStorage !== 'undefined') {
      localStorage.setItem(this.MOTION_KEY, reduced ? 'true' : 'false');
    }
    this.applyReducedMotion(reduced);
  }

  public applyDomProperties(): void {
    this.applyEffectiveTheme(this.themeSubject.value);
    this.applyAccentVariables(this.accentSubject.value);
    this.applyFontSize(this.fontSizeSubject.value);
    this.applyReducedMotion(this.reducedMotionSubject.value);
  }

  private applyEffectiveTheme(mode: ThemeMode): void {
    if (typeof document === 'undefined') return;

    let effectiveTheme: 'dark' | 'light' = 'dark';
    if (mode === 'system') {
      const prefersDark = window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches;
      effectiveTheme = prefersDark ? 'dark' : 'light';
    } else if (mode === 'light') {
      effectiveTheme = 'light';
    } else {
      effectiveTheme = 'dark';
    }

    const root = document.documentElement;
    root.setAttribute('data-theme', effectiveTheme);
    root.setAttribute('data-theme-preference', mode);
  }

  private applyAccentVariables(accent: AccentColor): void {
    if (typeof document === 'undefined') return;

    const palette = ACCENT_PALETTES[accent] || ACCENT_PALETTES['indigo'];
    const root = document.documentElement;

    root.setAttribute('data-accent', palette.key);
    root.style.setProperty('--primary', palette.color);
    root.style.setProperty('--primary-light', palette.primaryLight);
    root.style.setProperty('--primary-dark', palette.primaryDark);
    root.style.setProperty('--primary-gradient', palette.gradient);
    root.style.setProperty('--primary-glow', palette.glow);
    root.style.setProperty('--border-focus', palette.focus);
    root.style.setProperty('--color-accent', palette.color);
    root.style.setProperty('--primary-color', palette.color);
  }

  private applyFontSize(size: FontSize): void {
    if (typeof document === 'undefined') return;
    const root = document.documentElement;
    if (size === 'small') {
      root.style.fontSize = '14.5px';
    } else if (size === 'large') {
      root.style.fontSize = '17.5px';
    } else {
      root.style.fontSize = '16px';
    }
  }

  private applyReducedMotion(reduced: boolean): void {
    if (typeof document === 'undefined') return;
    const root = document.documentElement;
    root.setAttribute('data-reduced-motion', reduced ? 'true' : 'false');
  }

  public savePreferencesToBackend(): Observable<UserPreferences> {
    const payload: UserPreferences = {
      theme: this.themeSubject.value,
      accentColor: this.accentSubject.value,
      fontSize: this.fontSizeSubject.value,
      sidebarCollapsed: this.sidebarCollapsedSubject.value,
      reducedMotion: this.reducedMotionSubject.value
    };
    return this.authService.updatePreferences(payload);
  }
}
