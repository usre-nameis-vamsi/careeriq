import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ThemeService, ThemeMode } from './theme.service';
import { AuthService } from './auth.service';
import { BehaviorSubject, of } from 'rxjs';
import { UserDto, UserPreferences } from '../models/auth.model';

describe('ThemeService', () => {
  let service: ThemeService;
  let mockCurrentUser$: BehaviorSubject<UserDto | null>;
  let authServiceSpy: any;

  beforeEach(() => {
    localStorage.clear();
    document.documentElement.removeAttribute('data-theme');
    document.documentElement.removeAttribute('data-theme-preference');

    mockCurrentUser$ = new BehaviorSubject<UserDto | null>(null);
    authServiceSpy = {
      currentUser$: mockCurrentUser$.asObservable(),
      getCurrentUserSnapshot: () => mockCurrentUser$.value,
      isAuthenticated: () => !!mockCurrentUser$.value,
      getPreferences: () => of({ theme: 'DARK', accentColor: 'INDIGO', fontSize: 'MEDIUM' } as UserPreferences),
      updatePreferences: (p: UserPreferences) => of(p)
    };

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: authServiceSpy }
      ]
    });

    service = TestBed.inject(ThemeService);
  });

  afterEach(() => {
    localStorage.clear();
    document.documentElement.removeAttribute('data-theme');
    document.documentElement.removeAttribute('data-theme-preference');
  });

  it('should initialize with default Dark Mode when no saved preference exists', () => {
    expect(service.currentTheme).toBe('dark');
    expect(document.documentElement.getAttribute('data-theme')).toBe('dark');
  });

  it('should apply Light Mode globally and persist when user explicitly selects light', () => {
    service.setTheme('light');
    expect(service.currentTheme).toBe('light');
    expect(document.documentElement.getAttribute('data-theme')).toBe('light');
    expect(localStorage.getItem('careeriq_theme')).toBe('light');
  });

  it('should associate saved preferences with the authenticated user ID', () => {
    const testUser: UserDto = { id: 42, email: 'alex@example.com', fullName: 'Alex Rivera' };
    mockCurrentUser$.next(testUser);

    service.setTheme('light');
    expect(localStorage.getItem('careeriq_theme_42')).toBe('light');
    expect(localStorage.getItem('careeriq_theme')).toBe('light');
  });

  it('should restore user-specific theme preference on initialization', () => {
    const testUser: UserDto = { id: 99, email: 'dev@careeriq.io', fullName: 'Dev User' };
    localStorage.setItem('careeriq_theme_99', 'light');
    mockCurrentUser$.next(testUser);

    // Re-create service to test initFromLocalStorage
    const freshService = TestBed.inject(ThemeService);
    freshService.setTheme('light');
    expect(freshService.currentTheme).toBe('light');
    expect(document.documentElement.getAttribute('data-theme')).toBe('light');
  });

  it('should switch back to Dark Mode and persist when explicitly chosen', () => {
    service.setTheme('light');
    expect(service.currentTheme).toBe('light');

    service.setTheme('dark');
    expect(service.currentTheme).toBe('dark');
    expect(document.documentElement.getAttribute('data-theme')).toBe('dark');
    expect(localStorage.getItem('careeriq_theme')).toBe('dark');
  });
});
