import { ComponentFixture, TestBed, fakeAsync, tick } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { BehaviorSubject, Subject, TimeoutError, of, throwError } from 'rxjs';
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';

import { NavbarComponent } from './navbar.component';
import { AuthService, AuthModalState } from '../../../core/services/auth.service';
import { ApiService } from '../../../core/services/api.service';
import { UserDto } from '../../../core/models/auth.model';

describe('NavbarComponent - OTP Password Reset & Social OAuth Verification', () => {
  let component: NavbarComponent;
  let fixture: ComponentFixture<NavbarComponent>;

  let currentUserSubject: BehaviorSubject<UserDto | null>;
  let authModalStateSubject: BehaviorSubject<AuthModalState>;

  let authServiceSpy: any;
  let apiServiceSpy: any;

  beforeEach(async () => {
    currentUserSubject = new BehaviorSubject<UserDto | null>(null);
    authModalStateSubject = new BehaviorSubject<AuthModalState>({
      open: false,
      mode: 'LOGIN'
    });

    authServiceSpy = {
      currentUser$: currentUserSubject.asObservable(),
      authModalState$: authModalStateSubject.asObservable(),
      loadCurrentUser: vi.fn().mockReturnValue(of(null)),
      isAuthenticated: vi.fn().mockReturnValue(false),
      login: vi.fn().mockReturnValue(of({ token: 'test-jwt', user: { id: 1, email: 'test@example.com' } })),
      register: vi.fn().mockReturnValue(of({ token: 'test-jwt', user: { id: 2, email: 'new@example.com' } })),
      requestPasswordResetOtp: vi.fn().mockReturnValue(of({
        status: 'SENT',
        message: 'Verification code sent.',
        destination: 't***@example.com',
        cooldownSeconds: 60,
        expirationMinutes: 10
      })),
      verifyOtp: vi.fn().mockReturnValue(of({
        message: 'Code verified successfully.',
        resetToken: 'mock-verified-reset-token-xyz'
      })),
      resetPasswordWithOtp: vi.fn().mockReturnValue(of({
        message: 'Password reset successfully.'
      })),
      resetPassword: vi.fn().mockReturnValue(of({
        message: 'Password reset successfully.'
      })),
      getOAuthAuthorizationUrl: vi.fn().mockReturnValue(of({
        authorizationUrl: 'https://accounts.google.com/o/oauth2/v2/auth?test=1',
        provider: 'google',
        state: 'csrf-123'
      })),
      closeAuthModal: vi.fn(),
      logout: vi.fn()
    };

    apiServiceSpy = {
      checkHealth: vi.fn().mockReturnValue(of({ status: 'UP' })),
      waitForBackendReady$: vi.fn().mockReturnValue(of(true)),
      isOnline$: of(true)
    };

    await TestBed.configureTestingModule({
      imports: [NavbarComponent],
      providers: [
        provideRouter([{ path: '**', children: [] }]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: authServiceSpy },
        { provide: ApiService, useValue: apiServiceSpy }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(NavbarComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  afterEach(() => {
    sessionStorage.clear();
    localStorage.clear();
  });

  it('should create the component successfully', () => {
    expect(component).toBeTruthy();
    expect(component.showAuthModal).toBe(false);
  });

  describe('Step 1 — Request OTP', () => {
    beforeEach(() => {
      component.openAuthModal('FORGOT');
      fixture.detectChanges();
    });

    it('should initialize in REQUEST recovery step', () => {
      expect(component.authMode).toBe('FORGOT');
      expect(component.recoveryStep).toBe('REQUEST');
    });

    it('should submit OTP request, display masked email, and transition to VERIFY step', () => {
      component.forgotForm.patchValue({ identifier: 'test@example.com' });
      component.submitOtpRequest();

      expect(authServiceSpy.requestPasswordResetOtp).toHaveBeenCalledWith('test@example.com');
      expect(component.recoveryStep).toBe('VERIFY');
      expect(component.maskedDestination).toBe('t***@example.com');
      expect(component.resendCooldown).toBe(60);
      expect(component.otpDigits).toEqual(['', '', '', '', '', '']);
    });

    it('should mask identifier with fallback when backend destination is absent', () => {
      authServiceSpy.requestPasswordResetOtp.mockReturnValue(of({
        status: 'SENT',
        message: 'Code dispatched.'
      }));

      component.forgotForm.patchValue({ identifier: 'candidate@domain.com' });
      component.submitOtpRequest();

      expect(component.recoveryStep).toBe('VERIFY');
      expect(component.maskedDestination).toContain('***');
    });

    it('should display error banner and remain in REQUEST step when OTP delivery fails', () => {
      authServiceSpy.requestPasswordResetOtp.mockReturnValue(of({
        status: 'DELIVERY_FAILED',
        message: 'Email delivery failed. Try again later.'
      }));

      component.forgotForm.patchValue({ identifier: 'user@example.com' });
      component.submitOtpRequest();

      expect(component.recoveryStep).toBe('REQUEST');
      expect(component.authError).toBe('Email delivery failed. Try again later.');
    });

    it('should start cooldown timer when backend returns COOLDOWN status', () => {
      authServiceSpy.requestPasswordResetOtp.mockReturnValue(of({
        status: 'COOLDOWN',
        message: 'Please wait before requesting a new code.',
        cooldownSeconds: 45
      }));

      component.forgotForm.patchValue({ identifier: 'user@example.com' });
      component.submitOtpRequest();

      expect(component.recoveryStep).toBe('REQUEST');
      expect(component.resendCooldown).toBe(45);
      expect(component.authError).toContain('wait');
    });
  });

  describe('Step 2 — OTP Verification & Digit Boxes', () => {
    beforeEach(() => {
      component.openAuthModal('FORGOT');
      component.recoveryIdentifier = 'user@example.com';
      component.recoveryStep = 'VERIFY';
      fixture.detectChanges();
    });

    it('should handle single digit input and sync reactive form', () => {
      const mockEvent = {
        target: { value: '4' }
      } as unknown as Event;

      component.onOtpDigitInput(mockEvent, 0);

      expect(component.otpDigits[0]).toBe('4');
      expect(component.otpForm.value.otp).toBe('4');
    });

    it('should handle full 6-digit paste event', () => {
      const mockClipboardEvent = {
        preventDefault: vi.fn(),
        clipboardData: {
          getData: vi.fn().mockReturnValue('123456')
        }
      } as unknown as ClipboardEvent;

      component.onOtpPaste(mockClipboardEvent);

      expect(component.otpDigits).toEqual(['1', '2', '3', '4', '5', '6']);
      expect(component.otpForm.value.otp).toBe('123456');
    });

    it('should handle backspace navigation on empty box', () => {
      component.otpDigits = ['1', '', '', '', '', ''];
      const mockEvent = {
        key: 'Backspace',
        preventDefault: vi.fn()
      } as unknown as KeyboardEvent;

      component.onOtpKeyDown(mockEvent, 1);

      expect(mockEvent.preventDefault).toHaveBeenCalled();
      expect(component.otpDigits[0]).toBe('');
    });

    it('should verify valid 6-digit OTP and transition to PASSWORD step', () => {
      component.otpDigits = ['6', '5', '4', '3', '2', '1'];
      component.syncOtpForm();

      component.submitOtpVerify();

      expect(authServiceSpy.verifyOtp).toHaveBeenCalledWith({
        identifier: 'user@example.com',
        otp: '654321'
      });
      expect(component.verifiedResetToken).toBe('mock-verified-reset-token-xyz');
      expect(component.recoveryStep).toBe('PASSWORD');
    });

    it('should reject verification if OTP is incomplete or invalid', () => {
      component.otpDigits = ['1', '2', '3', '', '', ''];
      component.syncOtpForm();

      component.submitOtpVerify();

      expect(authServiceSpy.verifyOtp).not.toHaveBeenCalled();
      expect(component.authError).toContain('6-digit');
      expect(component.recoveryStep).toBe('VERIFY');
    });

    it('should handle OTP verification rejection from server', () => {
      authServiceSpy.verifyOtp.mockReturnValue(throwError(() => ({
        status: 400,
        error: { message: 'Invalid or expired OTP code.' }
      })));

      component.otpDigits = ['9', '9', '9', '9', '9', '9'];
      component.syncOtpForm();

      component.submitOtpVerify();

      expect(component.authError).toBe('Invalid or expired OTP code.');
      expect(component.recoveryStep).toBe('VERIFY');
    });

    it('should handle resend OTP and update cooldown timer', () => {
      component.resendCooldown = 0;
      component.resendOtp();

      expect(authServiceSpy.requestPasswordResetOtp).toHaveBeenCalledWith('user@example.com');
      expect(component.resendCooldown).toBe(60);
    });

    it('should block resend OTP when cooldown timer is active', () => {
      component.resendCooldown = 30;
      component.resendOtp();

      expect(authServiceSpy.requestPasswordResetOtp).not.toHaveBeenCalled();
    });
  });

  describe('Step 3 — Password Reset & Step 4 Success', () => {
    beforeEach(() => {
      component.openAuthModal('FORGOT');
      component.recoveryIdentifier = 'user@example.com';
      component.verifiedResetToken = 'valid-token-12345';
      component.recoveryStep = 'PASSWORD';
      fixture.detectChanges();
    });

    it('should prevent password reset if verifiedResetToken is absent', () => {
      component.verifiedResetToken = '';
      component.newPasswordForm.patchValue({
        newPassword: 'SecurePassword123!',
        confirmPassword: 'SecurePassword123!'
      });

      component.submitNewPasswordWithOtp();

      expect(authServiceSpy.resetPasswordWithOtp).not.toHaveBeenCalled();
      expect(component.authError).toContain('verification required');
      expect(component.recoveryStep).toBe('VERIFY');
    });

    it('should submit matching passwords and transition to SUCCESS step', () => {
      component.newPasswordForm.patchValue({
        newPassword: 'SecurePassword123!',
        confirmPassword: 'SecurePassword123!'
      });

      component.submitNewPasswordWithOtp();

      expect(authServiceSpy.resetPasswordWithOtp).toHaveBeenCalledWith({
        resetToken: 'valid-token-12345',
        newPassword: 'SecurePassword123!',
        confirmPassword: 'SecurePassword123!'
      });
      expect(component.recoveryStep).toBe('SUCCESS');
      expect(component.verifiedResetToken).toBe('');
    });

    it('should navigate to LOGIN when Return to Sign In is clicked on SUCCESS card', () => {
      component.recoveryStep = 'SUCCESS';
      component.setAuthMode('LOGIN');

      expect(component.authMode).toBe('LOGIN');
      expect(component.recoveryStep).toBe('REQUEST');
    });

    it('should not store OTP or passwords in browser storage', () => {
      component.newPasswordForm.patchValue({
        newPassword: 'SecurePassword123!',
        confirmPassword: 'SecurePassword123!'
      });
      component.submitNewPasswordWithOtp();

      expect(localStorage.getItem('careeriq_otp')).toBeNull();
      expect(sessionStorage.getItem('careeriq_otp')).toBeNull();
      expect(localStorage.getItem('careeriq_password')).toBeNull();
      expect(sessionStorage.getItem('careeriq_password')).toBeNull();
    });
  });

  describe('Create Account — Restored Social OAuth Buttons', () => {
    beforeEach(() => {
      component.openAuthModal('REGISTER');
      fixture.detectChanges();
    });

    it('should render social OAuth buttons in REGISTER mode below registration form', () => {
      const compiled = fixture.nativeElement as HTMLElement;
      const googleBtn = compiled.querySelector('#btn-register-google');
      const githubBtn = compiled.querySelector('#btn-register-github');
      const divider = compiled.querySelector('.auth-divider span');

      expect(googleBtn).toBeTruthy();
      expect(githubBtn).toBeTruthy();
      expect(divider?.textContent?.trim()).toBe('Or continue with');
    });

    it('should initiate Google OAuth on button click', () => {
      component.initiateOAuth('google');

      expect(authServiceSpy.getOAuthAuthorizationUrl).toHaveBeenCalledWith('google');
    });

    it('should initiate GitHub OAuth on button click', () => {
      component.initiateOAuth('github');

      expect(authServiceSpy.getOAuthAuthorizationUrl).toHaveBeenCalledWith('github');
    });

    it('should display server configuration notice when OAuth provider is unconfigured', () => {
      authServiceSpy.getOAuthAuthorizationUrl.mockReturnValue(throwError(() => ({
        error: { message: 'Missing CLIENT_ID' }
      })));

      component.initiateOAuth('google');

      expect(component.authError).toContain('Google OAuth is not configured on this server: Missing CLIENT_ID');
    });
  });

  describe('Auth Resilience & Contextual Error Handling', () => {
    it('should not call loadCurrentUser for logged-out visitors', () => {
      expect(authServiceSpy.loadCurrentUser).not.toHaveBeenCalled();
      const el = fixture.nativeElement as HTMLElement;
      expect(el.querySelector('#nav-signin-btn')).toBeTruthy();
      expect(el.querySelector('#nav-signup-btn')).toBeTruthy();
    });

    it('should show friendly contextual error on login during transient outage and succeed once backend recovers', () => {
      component.openAuthModal('LOGIN');
      component.loginForm.patchValue({ identifier: 'user@example.com', password: 'password123' });

      authServiceSpy.login.mockReturnValueOnce(throwError(() => ({
        status: 503,
        message: 'Http failure response for https://careeriq-backend-s16j.onrender.com/api/auth/login: 503 Service Unavailable'
      })));

      component.submitLogin();

      expect(component.isAuthSubmitting).toBe(false);
      expect(component.showAuthModal).toBe(true);
      expect(component.authError).toBe('Service is temporarily unavailable. Please try again in a moment.');
      expect(component.authError).not.toContain('onrender.com');
      expect(component.authError).not.toContain('503');

      // Backend recovers -> retry succeeds
      authServiceSpy.login.mockReturnValueOnce(of({ token: 'recovered-jwt', user: { id: 1, email: 'user@example.com' } }));
      component.submitLogin();

      expect(component.showAuthModal).toBe(false);
    });

    it('should show friendly contextual error on registration failure and succeed after recovery', () => {
      component.openAuthModal('REGISTER');
      component.registerForm.patchValue({
        fullName: 'Test User',
        email: 'new@example.com',
        password: 'password123',
        confirmPassword: 'password123',
        agreeTerms: true
      });

      authServiceSpy.register.mockReturnValueOnce(throwError(() => ({
        status: 504,
        message: 'Http failure response for https://careeriq-backend-s16j.onrender.com/api/auth/register: 504 Gateway Timeout'
      })));

      component.submitRegister();

      expect(component.showAuthModal).toBe(true);
      expect(component.authError).toBe('Service is temporarily unavailable. Please try again in a moment.');
      expect(component.authError).not.toContain('https://');

      authServiceSpy.register.mockReturnValueOnce(of({ token: 'new-jwt', user: { id: 2, email: 'new@example.com' } }));
      component.submitRegister();

      expect(component.showAuthModal).toBe(false);
    });

    it('should defer loadCurrentUser until backend becomes available when authenticated', () => {
      const readySubject = new Subject<boolean>();
      authServiceSpy.isAuthenticated.mockReturnValue(true);
      apiServiceSpy.waitForBackendReady$.mockReturnValue(readySubject.asObservable());

      const authFixture = TestBed.createComponent(NavbarComponent);
      authFixture.detectChanges();

      expect(authServiceSpy.loadCurrentUser).not.toHaveBeenCalled();

      readySubject.next(true);
      readySubject.complete();

      expect(authServiceSpy.loadCurrentUser).toHaveBeenCalledTimes(1);
    });

    it('should handle HTTP 401, 403, 500, and 502 appropriately during login without leaking technical errors', () => {
      component.openAuthModal('LOGIN');
      component.loginForm.patchValue({ identifier: 'user@example.com', password: 'password123' });

      authServiceSpy.login.mockReturnValueOnce(throwError(() => ({ status: 401, error: { message: 'Invalid credentials' } })));
      component.submitLogin();
      expect(component.authError).toBe('Invalid credentials');

      authServiceSpy.login.mockReturnValueOnce(throwError(() => ({ status: 403 })));
      component.submitLogin();
      expect(component.authError).toBe('Incorrect username/email or password. Please try again.');

      authServiceSpy.login.mockReturnValueOnce(throwError(() => ({
        status: 500,
        error: { message: 'org.springframework.jdbc.CannotGetJdbcConnectionException: failed' }
      })));
      component.submitLogin();
      expect(component.authError).toBe('Something went wrong while processing your request. Please try again in a moment.');
      expect(component.authError).not.toContain('springframework');

      authServiceSpy.login.mockReturnValueOnce(throwError(() => ({ status: 502 })));
      component.submitLogin();
      expect(component.authError).toBe('Service is temporarily unavailable. Please try again in a moment.');
    });
  });

  describe('Google & GitHub OAuth Loading State & Timeout Resilience', () => {
    it('should isolate OAuth loading state from email Sign In Authenticating state and redirect cleanly', () => {
      const oauthSubject = new Subject<any>();
      authServiceSpy.getOAuthAuthorizationUrl.mockReturnValueOnce(oauthSubject.asObservable());
      const navSpy = vi.spyOn(component as any, 'navigateExternal').mockImplementation(() => {});

      component.openAuthModal('LOGIN');
      fixture.detectChanges();

      component.initiateOAuth('google');
      fixture.detectChanges();

      // Must NOT flip the email/password Sign In button to "Authenticating..."
      expect(component.isAuthSubmitting).toBe(false);
      expect(component.oauthSubmittingProvider).toBe('google');

      const compiled = fixture.nativeElement as HTMLElement;
      const googleBtn = compiled.querySelector('#btn-login-google') as HTMLButtonElement;
      const signInBtn = compiled.querySelector('button[type="submit"]') as HTMLButtonElement;
      expect(googleBtn.disabled).toBe(true);
      expect(googleBtn.textContent).toContain('Connecting to Google...');
      expect(signInBtn.textContent).not.toContain('Authenticating...');

      // Duplicate click while in flight is ignored
      component.initiateOAuth('google');
      expect(authServiceSpy.getOAuthAuthorizationUrl).toHaveBeenCalledTimes(1);

      // Complete with valid URL -> redirects and resets loading state
      oauthSubject.next({
        configured: true,
        provider: 'google',
        authorizationUrl: 'https://accounts.google.com/o/oauth2/v2/auth?client_id=abc&state=xyz'
      });
      oauthSubject.complete();

      expect(navSpy).toHaveBeenCalledWith('https://accounts.google.com/o/oauth2/v2/auth?client_id=abc&state=xyz');
      expect(component.oauthSubmittingProvider).toBeNull();
    });

    it('should reset loading state and show friendly error on OAuth timeout or missing authorization URL', () => {
      authServiceSpy.getOAuthAuthorizationUrl.mockReturnValueOnce(throwError(() => new TimeoutError()));

      component.openAuthModal('LOGIN');
      component.initiateOAuth('google');

      expect(component.oauthSubmittingProvider).toBeNull();
      expect(component.isAuthSubmitting).toBe(false);
      expect(component.authError).toBe('The request took too long to respond. Please try again in a moment.');
      expect(component.authError).not.toContain('onrender.com');

      // Missing authorizationUrl in HTTP 200 payload
      authServiceSpy.getOAuthAuthorizationUrl.mockReturnValueOnce(of({
        configured: false,
        provider: 'google',
        authorizationUrl: null,
        message: 'Provider disabled'
      }));

      component.initiateOAuth('google');
      expect(component.oauthSubmittingProvider).toBeNull();
      expect(component.authError).toBe('Provider disabled');
    });

    it('should cancel pending OAuth request and reset state when closing modal or switching auth tab', () => {
      const oauthSubject = new Subject<any>();
      authServiceSpy.getOAuthAuthorizationUrl.mockReturnValue(oauthSubject.asObservable());
      const navSpy = vi.spyOn(component as any, 'navigateExternal').mockImplementation(() => {});

      component.openAuthModal('LOGIN');
      component.initiateOAuth('google');
      expect(component.oauthSubmittingProvider).toBe('google');

      // Switch tab cancels in-flight OAuth request
      component.setAuthMode('REGISTER');
      expect(component.oauthSubmittingProvider).toBeNull();
      expect(component.isAuthSubmitting).toBe(false);

      // Late emission after cancel must not redirect
      oauthSubject.next({ configured: true, authorizationUrl: 'https://accounts.google.com/late' });
      expect(navSpy).not.toHaveBeenCalled();

      // Closing modal also resets loading state
      const oauthSubject2 = new Subject<any>();
      authServiceSpy.getOAuthAuthorizationUrl.mockReturnValue(oauthSubject2.asObservable());
      component.initiateOAuth('github');
      expect(component.oauthSubmittingProvider).toBe('github');
      component.closeAuthModal();
      expect(component.oauthSubmittingProvider).toBeNull();
    });
  });
});
