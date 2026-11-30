import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';

import { OAuthCallbackComponent } from './oauth-callback.component';
import { AuthService } from '../../../core/services/auth.service';

describe('OAuthCallbackComponent', () => {
  let component: OAuthCallbackComponent;
  let fixture: ComponentFixture<OAuthCallbackComponent>;
  let authServiceSpy: any;
  let routerSpy: any;
  let mockQueryParams: { [key: string]: string } = {};

  const activatedRouteMock = {
    snapshot: {
      queryParamMap: {
        get: (key: string) => mockQueryParams[key] || null
      }
    }
  };

  beforeEach(async () => {
    mockQueryParams = {};

    authServiceSpy = {
      exchangeOAuthCode: vi.fn().mockReturnValue(of({
        token: 'mock-jwt-token',
        user: { id: 1, email: 'oauth@example.com', fullName: 'OAuth User' }
      })),
      openLoginModal: vi.fn()
    };

    routerSpy = {
      navigateByUrl: vi.fn().mockResolvedValue(true),
      navigate: vi.fn().mockResolvedValue(true)
    };

    await TestBed.configureTestingModule({
      imports: [OAuthCallbackComponent],
      providers: [
        { provide: AuthService, useValue: authServiceSpy },
        { provide: ActivatedRoute, useValue: activatedRouteMock },
        { provide: Router, useValue: routerSpy }
      ]
    }).compileComponents();
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('should create component', () => {
    fixture = TestBed.createComponent(OAuthCallbackComponent);
    component = fixture.componentInstance;
    expect(component).toBeTruthy();
  });

  it('should show error when error parameter is present in query params', () => {
    mockQueryParams = { error: 'access_denied', error_description: 'User cancelled authorization' };

    fixture = TestBed.createComponent(OAuthCallbackComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();

    expect(component.status).toBe('error');
    expect(component.errorMessage).toBe('access_denied');
    expect(authServiceSpy.exchangeOAuthCode).not.toHaveBeenCalled();
  });

  it('should show error when code or state is missing', () => {
    mockQueryParams = { code: 'some-code' }; // missing state

    fixture = TestBed.createComponent(OAuthCallbackComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();

    expect(component.status).toBe('error');
    expect(component.errorMessage).toContain('Missing authorization code or state');
    expect(authServiceSpy.exchangeOAuthCode).not.toHaveBeenCalled();
  });

  it('should successfully exchange authorization code and navigate to /dashboard', () => {
    vi.useFakeTimers();

    mockQueryParams = {
      code: 'valid-auth-code-123',
      state: 'valid-state-abc',
      provider: 'github'
    };

    fixture = TestBed.createComponent(OAuthCallbackComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();

    expect(authServiceSpy.exchangeOAuthCode).toHaveBeenCalledWith('github', {
      code: 'valid-auth-code-123',
      state: 'valid-state-abc',
      provider: 'github'
    });

    expect(component.status).toBe('success');
    expect(component.providerName).toBe('GitHub');

    vi.advanceTimersByTime(1000);
    expect(routerSpy.navigateByUrl).toHaveBeenCalledWith('/dashboard');
  });

  it('should display error message when backend exchange fails', () => {
    mockQueryParams = {
      code: 'invalid-code',
      state: 'expired-state',
      provider: 'google'
    };

    authServiceSpy.exchangeOAuthCode.mockReturnValue(
      throwError(() => ({
        error: { message: 'Invalid or expired OAuth session. Please try signing in again.' }
      }))
    );

    fixture = TestBed.createComponent(OAuthCallbackComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();

    expect(component.status).toBe('error');
    expect(component.errorMessage).toContain('Invalid or expired OAuth session');
    expect(routerSpy.navigateByUrl).not.toHaveBeenCalled();
  });

  it('should open login modal when retryOrLogin is clicked', async () => {
    fixture = TestBed.createComponent(OAuthCallbackComponent);
    component = fixture.componentInstance;

    component.retryOrLogin();
    expect(routerSpy.navigate).toHaveBeenCalledWith(['/']);
  });
});
