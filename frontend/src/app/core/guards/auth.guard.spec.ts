import { TestBed } from '@angular/core/testing';
import { Router, ActivatedRouteSnapshot, RouterStateSnapshot, UrlTree } from '@angular/router';
import { authGuard } from './auth.guard';
import { AuthService } from '../services/auth.service';
import { describe, it, expect, beforeEach, vi } from 'vitest';

describe('authGuard', () => {
  let authServiceMock: {
    isAuthenticated: ReturnType<typeof vi.fn>;
    openLoginModal: ReturnType<typeof vi.fn>;
  };
  let routerMock: {
    createUrlTree: ReturnType<typeof vi.fn>;
  };

  beforeEach(() => {
    authServiceMock = {
      isAuthenticated: vi.fn(),
      openLoginModal: vi.fn()
    };
    routerMock = {
      createUrlTree: vi.fn().mockImplementation((commands, extras) => ({ commands, extras } as unknown as UrlTree))
    };

    TestBed.configureTestingModule({
      providers: [
        { provide: AuthService, useValue: authServiceMock },
        { provide: Router, useValue: routerMock }
      ]
    });
  });

  it('should allow access when user is authenticated', () => {
    authServiceMock.isAuthenticated.mockReturnValue(true);

    const dummyRoute = {} as ActivatedRouteSnapshot;
    const dummyState = { url: '/dashboard' } as RouterStateSnapshot;

    const result = TestBed.runInInjectionContext(() => authGuard(dummyRoute, dummyState));

    expect(result).toBe(true);
    expect(authServiceMock.openLoginModal).not.toHaveBeenCalled();
  });

  it('should deny access and open login modal with returnUrl when unauthenticated', () => {
    authServiceMock.isAuthenticated.mockReturnValue(false);

    const dummyRoute = {} as ActivatedRouteSnapshot;
    const dummyState = { url: '/applications' } as RouterStateSnapshot;

    const result = TestBed.runInInjectionContext(() => authGuard(dummyRoute, dummyState));

    expect(authServiceMock.openLoginModal).toHaveBeenCalledWith('/applications');
    expect(routerMock.createUrlTree).toHaveBeenCalledWith(['/'], {
      queryParams: { returnUrl: '/applications', auth: 'login' }
    });
    expect(result).toBeTruthy();
  });
});
