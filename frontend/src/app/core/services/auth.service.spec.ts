import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthService } from './auth.service';
import { authInterceptor } from './auth.interceptor';
import { UserDto } from '../models/auth.model';

describe('AuthService & authInterceptor - Session Resilience', () => {
  let authService: AuthService;
  let httpTestingController: HttpTestingController;
  let router: Router;

  const mockUser: UserDto = {
    id: 10,
    email: 'candidate@careeriq.dev',
    fullName: 'Alex Candidate',
    role: 'USER'
  };

  function createValidJwt(): string {
    const header = btoa(JSON.stringify({ alg: 'HS256', typ: 'JWT' }));
    const payload = btoa(JSON.stringify({ sub: '10', exp: Math.floor(Date.now() / 1000) + 3600 }));
    return `${header}.${payload}.signature`;
  }

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();

    TestBed.configureTestingModule({
      providers: [
        AuthService,
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting()
      ]
    });

    authService = TestBed.inject(AuthService);
    httpTestingController = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
  });

  afterEach(() => {
    httpTestingController.verify();
    localStorage.clear();
    sessionStorage.clear();
  });

  it('should not issue /auth/me request when visitor is logged out', () => {
    let result: UserDto | null | undefined;
    authService.loadCurrentUser().subscribe((u) => {
      result = u;
    });

    expect(result).toBeNull();
    httpTestingController.expectNone((req) => req.url.includes('/auth/me'));
  });

  it('should preserve authenticated user session during transient 500, 502, 503, 504, and 0 network errors', () => {
    const token = createValidJwt();
    authService.handleAuthSuccess({ token, user: mockUser });

    for (const status of [0, 500, 502, 503, 504]) {
      let returnedUser: UserDto | null | undefined;
      authService.loadCurrentUser().subscribe((u) => {
        returnedUser = u;
      });

      const req = httpTestingController.expectOne((r) => r.url.endsWith('/auth/me'));
      req.flush({}, { status, statusText: 'Transient Error' });

      expect(authService.getToken()).toBe(token);
      expect(authService.isAuthenticated()).toBe(true);
      expect(returnedUser?.email).toBe(mockUser.email);
    }
  });

  it('should log out authenticated user on genuine 401 or 403 responses from /auth/me', () => {
    const openLoginSpy = vi.spyOn(authService, 'openLoginModal');
    const navigateSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);

    const token = createValidJwt();
    authService.handleAuthSuccess({ token, user: mockUser });

    // Genuine 401 triggers interceptor + logout
    authService.loadCurrentUser().subscribe();
    const req401 = httpTestingController.expectOne((r) => r.url.endsWith('/auth/me'));
    req401.flush({ message: 'Unauthorized' }, { status: 401, statusText: 'Unauthorized' });

    expect(authService.getToken()).toBeNull();
    expect(authService.isAuthenticated()).toBe(false);
    expect(openLoginSpy).toHaveBeenCalled();
    expect(navigateSpy).toHaveBeenCalled();

    // Re-authenticate and test genuine 403
    authService.handleAuthSuccess({ token, user: mockUser });
    let result403: UserDto | null | undefined;
    authService.loadCurrentUser().subscribe((u) => {
      result403 = u;
    });
    const req403 = httpTestingController.expectOne((r) => r.url.endsWith('/auth/me'));
    req403.flush({ message: 'Forbidden' }, { status: 403, statusText: 'Forbidden' });

    expect(result403).toBeNull();
    expect(authService.getToken()).toBeNull();
    expect(authService.isAuthenticated()).toBe(false);
  });
});
