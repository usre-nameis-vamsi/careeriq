import { Component, OnInit, OnDestroy, HostListener, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, ActivatedRoute, RouterLink, RouterLinkActive } from '@angular/router';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators, AbstractControl, ValidationErrors } from '@angular/forms';
import { Subscription, filter, finalize, of, switchMap } from 'rxjs';
import { ApiService } from '../../../core/services/api.service';
import { AuthService } from '../../../core/services/auth.service';
import { UserDto } from '../../../core/models/auth.model';
import { formatFriendlyError, getCleanServerMessage } from '../../../core/utils/error-utils';

function passwordMatchValidator(control: AbstractControl): ValidationErrors | null {
  const password = control.get('password')?.value;
  const confirmPassword = control.get('confirmPassword')?.value;
  if (!password || !confirmPassword) return null;
  return password === confirmPassword ? null : { passwordMismatch: true };
}

function resetPasswordMatchValidator(control: AbstractControl): ValidationErrors | null {
  const newPassword = control.get('newPassword')?.value;
  const confirmPassword = control.get('confirmPassword')?.value;
  if (!newPassword || !confirmPassword) return null;
  return newPassword === confirmPassword ? null : { passwordMismatch: true };
}

@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [CommonModule, RouterLink, RouterLinkActive, ReactiveFormsModule],
  template: `
    <header class="navbar-wrapper glass-panel">
      <div class="navbar-container">
        <!-- 1. CareerIQ Logo and Branding & 2. Home Link -->
        <div class="navbar-brand-group">
          <a routerLink="/" class="navbar-brand" id="nav-brand-logo" title="CareerIQ Home">
            <div class="brand-icon">
              <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2.5">
                <path d="M12 2L2 7l10 5 10-5-10-5z"></path>
                <path d="M2 17l10 5 10-5"></path>
                <path d="M2 12l10 5 10-5"></path>
              </svg>
            </div>
            <span class="brand-name">Career<span class="brand-accent">IQ</span></span>
          </a>

          <nav class="navbar-nav">
            <a routerLink="/"
               routerLinkActive="active"
               [routerLinkActiveOptions]="{ exact: true }"
               class="nav-link-home"
               id="nav-home-link">
              <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" class="home-icon">
                <path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"></path>
                <polyline points="9 22 9 12 15 12 15 22"></polyline>
              </svg>
              <span>Home</span>
            </a>
          </nav>
        </div>

        <!-- 3. Auth & User Navigation -->
        <div class="nav-actions">
          <!-- Auth Status & Controls -->
          <ng-container *ngIf="currentUser; else guestActions">
            <div class="user-menu-wrapper" (click)="$event.stopPropagation()">
              <button class="user-profile-badge" (click)="toggleUserDropdown()" aria-label="User Account Menu" id="nav-user-dropdown-btn">
                <div class="user-avatar">{{ getInitials(currentUser.fullName || currentUser.email) }}</div>
                <span class="user-name" title="{{ currentUser.email }}">{{ currentUser.fullName || currentUser.email }}</span>
                <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" class="dropdown-chevron" [class.rotated]="isUserDropdownOpen">
                  <polyline points="6 9 12 15 18 9"></polyline>
                </svg>
              </button>

              <!-- Sleek User Dropdown Menu -->
              <div *ngIf="isUserDropdownOpen" class="user-dropdown-menu glass-panel animate-scale-up" id="nav-user-dropdown-menu">
                <div class="dropdown-header">
                  <div class="dropdown-avatar">{{ getInitials(currentUser.fullName || currentUser.email) }}</div>
                  <div class="dropdown-user-info">
                    <strong class="user-full-name">{{ currentUser.fullName || 'Candidate' }}</strong>
                    <span class="user-email-text">{{ currentUser.email }}</span>
                  </div>
                </div>

                <div class="dropdown-divider"></div>

                <nav class="dropdown-nav">
                  <a routerLink="/profile" (click)="closeUserDropdown()" class="dropdown-item" id="nav-dropdown-profile">
                    <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
                      <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"></path>
                      <circle cx="12" cy="7" r="4"></circle>
                    </svg>
                    <span>Profile</span>
                  </a>

                  <a routerLink="/personalization" (click)="closeUserDropdown()" class="dropdown-item" id="nav-dropdown-personalization">
                    <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
                      <circle cx="12" cy="12" r="3"></circle>
                      <path d="M12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41M2 12h2M20 12h2M6.34 17.66l-1.41 1.41M19.07 4.93l-1.41 1.41"></path>
                    </svg>
                    <span>Personalization</span>
                  </a>

                  <a routerLink="/settings" (click)="closeUserDropdown()" class="dropdown-item" id="nav-dropdown-settings">
                    <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
                      <circle cx="12" cy="12" r="3"></circle>
                      <path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"></path>
                    </svg>
                    <span>Settings</span>
                  </a>

                  <button (click)="openHelpModal(); closeUserDropdown()" class="dropdown-item" id="nav-dropdown-help">
                    <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
                      <circle cx="12" cy="12" r="10"></circle>
                      <path d="M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3"></path>
                      <line x1="12" y1="17" x2="12.01" y2="17"></line>
                    </svg>
                    <span>Help &amp; Support</span>
                  </button>
                </nav>

                <div class="dropdown-divider"></div>

                <div class="dropdown-footer">
                  <button class="dropdown-item text-danger" (click)="logout(); closeUserDropdown()" id="nav-dropdown-logout">
                    <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
                      <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"></path>
                      <polyline points="16 17 21 12 16 7"></polyline>
                      <line x1="21" y1="12" x2="9" y2="12"></line>
                    </svg>
                    <span>Log Out</span>
                  </button>
                </div>
              </div>
            </div>
          </ng-container>
          <ng-template #guestActions>
            <button class="btn btn-ghost btn-sm" (click)="openAuthModal('LOGIN', '/dashboard')" id="nav-signin-btn">
              Sign In
            </button>
            <button class="btn btn-primary btn-sm" (click)="openAuthModal('REGISTER', '/dashboard')" id="nav-signup-btn">
              Get Started
            </button>
          </ng-template>
        </div>
      </div>
    </header>

    <!-- Auth Modal: Rendered outside header to prevent backdrop-filter clipping -->
    <div *ngIf="showAuthModal" class="modal-backdrop animate-fade-in" (click)="closeAuthModal()">
      <div class="modal-card" (click)="$event.stopPropagation()">
        <div class="modal-header">
          <div class="tab-toggles" *ngIf="authMode === 'LOGIN' || authMode === 'REGISTER'">
            <button
              class="tab-toggle-btn"
              [class.active]="authMode === 'LOGIN'"
              (click)="setAuthMode('LOGIN')">
              Sign In
            </button>
            <button
              class="tab-toggle-btn"
              [class.active]="authMode === 'REGISTER'"
              (click)="setAuthMode('REGISTER')">
              Create Account
            </button>
          </div>
          <div *ngIf="authMode === 'FORGOT' || authMode === 'RESET'">
            <h3 class="modal-title">
              {{ authMode === 'FORGOT' ? (recoveryStep === 'SUCCESS' ? 'Password Reset' : (recoveryStep === 'PASSWORD' ? 'Set New Password' : (recoveryStep === 'VERIFY' ? 'Verify Code' : 'Account Recovery'))) : 'Reset Password' }}
            </h3>
          </div>
          <button class="btn-close" (click)="closeAuthModal()" title="Close dialog">✕</button>
        </div>

        <!-- Error / Info Feedback in Auth Modal -->
        <div *ngIf="authError" class="auth-error-banner animate-fade-in">
          {{ authError }}
        </div>
        <div *ngIf="authNotice" class="auth-notice-banner animate-fade-in">
          {{ authNotice }}
        </div>

        <div class="modal-body">
          <!-- 1. LOGIN FORM -->
          <div *ngIf="authMode === 'LOGIN'">
            <div class="social-auth-group">
              <button type="button" class="btn-social" id="btn-login-google" [disabled]="!!oauthSubmittingProvider" (click)="initiateOAuth('google')">
                <svg viewBox="0 0 24 24" width="18" height="18">
                  <path fill="#4285F4" d="M23.745 12.27c0-.7-.06-1.4-.19-2.07H12v4.51h6.6c-.29 1.52-1.14 2.82-2.4 3.68v3.05h3.88c2.27-2.09 3.66-5.17 3.66-9.17z"/>
                  <path fill="#34A853" d="M12 24c3.24 0 5.95-1.08 7.93-2.91l-3.88-3.05c-1.08.72-2.45 1.16-4.05 1.16-3.12 0-5.77-2.1-6.72-4.93H1.25v3.15C3.26 21.36 7.33 24 12 24z"/>
                  <path fill="#FBBC05" d="M5.28 14.27c-.25-.72-.38-1.49-.38-2.27s.13-1.55.38-2.27V6.58H1.25C.45 8.18 0 9.99 0 12s.45 3.82 1.25 5.42l4.03-3.15z"/>
                  <path fill="#EA4335" d="M12 4.75c1.77 0 3.35.61 4.6 1.8l3.42-3.42C17.95 1.19 15.24 0 12 0 7.33 0 3.26 2.64 1.25 6.58l4.03 3.15c.95-2.83 3.6-4.98 6.72-4.98z"/>
                </svg>
                <span>{{ oauthSubmittingProvider === 'google' ? 'Connecting to Google...' : 'Continue with Google' }}</span>
              </button>
              <button type="button" class="btn-social" id="btn-login-github" [disabled]="!!oauthSubmittingProvider" (click)="initiateOAuth('github')">
                <svg viewBox="0 0 24 24" width="18" height="18" fill="currentColor">
                  <path d="M12 0C5.37 0 0 5.37 0 12c0 5.31 3.435 9.795 8.205 11.385.6.105.825-.255.825-.57 0-.285-.015-1.23-.015-2.235-3.015.555-3.795-.735-4.035-1.41-.135-.345-.72-1.41-1.23-1.695-.42-.225-1.02-.78-.015-.795.945-.015 1.62.87 1.845 1.23 1.08 1.815 2.805 1.305 3.495.99.105-.78.42-1.305.765-1.605-2.67-.3-5.46-1.335-5.46-5.925 0-1.305.465-2.385 1.23-3.225-.12-.3-.54-1.53.12-3.18 0 0 1.005-.315 3.3 1.23.96-.27 1.98-.405 3-.405s2.04.135 3 .405c2.295-1.56 3.3-1.23 3.3-1.23.66 1.65.24 2.88.12 3.18.765.84 1.23 1.905 1.23 3.225 0 4.605-2.805 5.625-5.475 5.925.435.375.81 1.095.81 2.22 0 1.605-.015 2.895-.015 3.3 0 .315.225.69.825.57A12.02 12.02 0 0024 12c0-6.63-5.37-12-12-12z"/>
                </svg>
                <span>{{ oauthSubmittingProvider === 'github' ? 'Connecting to GitHub...' : 'Continue with GitHub' }}</span>
              </button>
            </div>
            <div class="auth-divider">
              <span>OR</span>
            </div>

            <form [formGroup]="loginForm" (ngSubmit)="submitLogin()">
              <div class="form-group">
                <label class="form-label" for="login-identifier">Email or Mobile Number *</label>
                <input
                  id="login-identifier"
                  type="text"
                  class="form-control"
                  formControlName="identifier"
                  placeholder="name@careeriq.com or +1 555-0199">
                <div *ngIf="loginForm.get('identifier')?.invalid && loginForm.get('identifier')?.touched" class="form-error">
                  Email or registered mobile number is required.
                </div>
              </div>

              <div class="form-group" style="margin-top: 14px;">
                <div class="label-with-action">
                  <label class="form-label" for="login-password">Password *</label>
                  <button type="button" class="btn-link-action" (click)="showPassword = !showPassword">
                    {{ showPassword ? 'Hide' : 'Show' }}
                  </button>
                </div>
                <input
                  id="login-password"
                  [type]="showPassword ? 'text' : 'password'"
                  class="form-control"
                  formControlName="password"
                  placeholder="••••••••">
                <div *ngIf="loginForm.get('password')?.invalid && loginForm.get('password')?.touched" class="form-error">
                  Password is required.
                </div>
              </div>

              <div class="form-row-between" style="margin-top: 12px;">
                <label class="checkbox-label font-sm">
                  <input type="checkbox" formControlName="rememberMe">
                  <span>Remember me</span>
                </label>
                <a href="javascript:void(0)" class="link-muted font-sm" (click)="setAuthMode('FORGOT')">
                  Forgot password?
                </a>
              </div>

              <div class="modal-actions" style="margin-top: 22px;">
                <button type="button" class="btn btn-secondary" (click)="closeAuthModal()">Cancel</button>
                <button type="submit" class="btn btn-primary" [disabled]="loginForm.invalid || isAuthSubmitting">
                  <span>{{ isAuthSubmitting ? 'Authenticating...' : 'Sign In' }}</span>
                </button>
              </div>
            </form>
          </div>

          <!-- 2. REGISTER FORM -->
          <div *ngIf="authMode === 'REGISTER'">
            <form [formGroup]="registerForm" (ngSubmit)="submitRegister()">
              <div class="form-group">
                <label class="form-label" for="reg-fullname">Full Name *</label>
                <input
                  id="reg-fullname"
                  type="text"
                  class="form-control"
                  formControlName="fullName"
                  placeholder="e.g. Alex Morgan">
                <div *ngIf="registerForm.get('fullName')?.invalid && registerForm.get('fullName')?.touched" class="form-error">
                  Full name is required.
                </div>
              </div>

              <div class="form-row" style="margin-top: 12px;">
                <div class="form-group flex-1">
                  <label class="form-label" for="reg-email">Email Address *</label>
                  <input
                    id="reg-email"
                    type="email"
                    class="form-control"
                    formControlName="email"
                    placeholder="alex@careeriq.com">
                  <div *ngIf="registerForm.get('email')?.invalid && registerForm.get('email')?.touched" class="form-error">
                    Valid email address is required.
                  </div>
                </div>

                <div class="form-group flex-1">
                  <label class="form-label" for="reg-mobile">Mobile Number (Optional)</label>
                  <input
                    id="reg-mobile"
                    type="tel"
                    class="form-control"
                    formControlName="mobileNumber"
                    placeholder="+1 (555) 019-2834">
                </div>
              </div>

              <div class="form-row" style="margin-top: 12px;">
                <div class="form-group flex-1">
                  <div class="label-with-action">
                    <label class="form-label" for="reg-password">Password *</label>
                    <button type="button" class="btn-link-action" (click)="showRegPassword = !showRegPassword">
                      {{ showRegPassword ? 'Hide' : 'Show' }}
                    </button>
                  </div>
                  <input
                    id="reg-password"
                    [type]="showRegPassword ? 'text' : 'password'"
                    class="form-control"
                    formControlName="password"
                    placeholder="Min 6 characters">
                  <div *ngIf="registerForm.get('password')?.invalid && registerForm.get('password')?.touched" class="form-error">
                    Password must be at least 6 characters.
                  </div>
                </div>

                <div class="form-group flex-1">
                  <label class="form-label" for="reg-confirm-password">Confirm Password *</label>
                  <input
                    id="reg-confirm-password"
                    [type]="showRegPassword ? 'text' : 'password'"
                    class="form-control"
                    formControlName="confirmPassword"
                    placeholder="Re-enter password">
                  <div *ngIf="registerForm.hasError('passwordMismatch') && registerForm.get('confirmPassword')?.touched" class="form-error">
                    Passwords do not match.
                  </div>
                </div>
              </div>

              <div class="form-group" style="margin-top: 14px;">
                <label class="checkbox-label font-sm">
                  <input type="checkbox" formControlName="agreeTerms">
                  <span>I agree to the CareerIQ terms of service & data isolation policies</span>
                </label>
                <div *ngIf="registerForm.get('agreeTerms')?.invalid && registerForm.get('agreeTerms')?.touched" class="form-error">
                  You must accept the terms to create an account.
                </div>
              </div>

              <div class="modal-actions" style="margin-top: 20px;">
                <button type="button" class="btn btn-secondary" (click)="closeAuthModal()">Cancel</button>
                <button type="submit" class="btn btn-primary" [disabled]="registerForm.invalid || isAuthSubmitting" id="btn-submit-register">
                  <span>{{ isAuthSubmitting ? 'Creating Account...' : 'Create Account' }}</span>
                </button>
              </div>
            </form>

            <div class="auth-divider">
              <span>Or continue with</span>
            </div>

            <div class="social-auth-group">
              <button type="button" class="btn-social" (click)="initiateOAuth('google')" [disabled]="!!oauthSubmittingProvider" id="btn-register-google">
                <svg viewBox="0 0 24 24" width="18" height="18">
                  <path fill="#4285F4" d="M23.745 12.27c0-.7-.06-1.4-.19-2.07H12v4.51h6.6c-.29 1.52-1.14 2.82-2.4 3.68v3.05h3.88c2.27-2.09 3.66-5.17 3.66-9.17z"/>
                  <path fill="#34A853" d="M12 24c3.24 0 5.95-1.08 7.93-2.91l-3.88-3.05c-1.08.72-2.45 1.16-4.05 1.16-3.12 0-5.77-2.1-6.72-4.93H1.25v3.15C3.26 21.36 7.33 24 12 24z"/>
                  <path fill="#FBBC05" d="M5.28 14.27c-.25-.72-.38-1.49-.38-2.27s.13-1.55.38-2.27V6.58H1.25C.45 8.18 0 9.99 0 12s.45 3.82 1.25 5.42l4.03-3.15z"/>
                  <path fill="#EA4335" d="M12 4.75c1.77 0 3.35.61 4.6 1.8l3.42-3.42C17.95 1.19 15.24 0 12 0 7.33 0 3.26 2.64 1.25 6.58l4.03 3.15c.95-2.83 3.6-4.98 6.72-4.98z"/>
                </svg>
                <span>{{ oauthSubmittingProvider === 'google' ? 'Connecting to Google...' : 'Continue with Google' }}</span>
              </button>
              <button type="button" class="btn-social" (click)="initiateOAuth('github')" [disabled]="!!oauthSubmittingProvider" id="btn-register-github">
                <svg viewBox="0 0 24 24" width="18" height="18" fill="currentColor">
                  <path d="M12 0C5.37 0 0 5.37 0 12c0 5.31 3.435 9.795 8.205 11.385.6.105.825-.255.825-.57 0-.285-.015-1.23-.015-2.235-3.015.555-3.795-.735-4.035-1.41-.135-.345-.72-1.41-1.23-1.695-.42-.225-1.02-.78-.015-.795.945-.015 1.62.87 1.845 1.23 1.08 1.815 2.805 1.305 3.495.99.105-.78.42-1.305.765-1.605-2.67-.3-5.46-1.335-5.46-5.925 0-1.305.465-2.385 1.23-3.225-.12-.3-.54-1.53.12-3.18 0 0 1.005-.315 3.3 1.23.96-.27 1.98-.405 3-.405s2.04.135 3 .405c2.295-1.56 3.3-1.23 3.3-1.23.66 1.65.24 2.88.12 3.18.765.84 1.23 1.905 1.23 3.225 0 4.605-2.805 5.625-5.475 5.925.435.375.81 1.095.81 2.22 0 1.605-.015 2.895-.015 3.3 0 .315.225.69.825.57A12.02 12.02 0 0024 12c0-6.63-5.37-12-12-12z"/>
                </svg>
                <span>{{ oauthSubmittingProvider === 'github' ? 'Connecting to GitHub...' : 'Continue with GitHub' }}</span>
              </button>
            </div>
          </div>

          <!-- 3. FORGOT PASSWORD — OTP-BASED VERIFICATION FLOW -->
          <div *ngIf="authMode === 'FORGOT'">
            <!-- Step 1: Request OTP -->
            <form *ngIf="recoveryStep === 'REQUEST'" [formGroup]="forgotForm" (ngSubmit)="submitOtpRequest()">
              <p class="modal-desc">
                Enter your registered email address or mobile number to receive a secure, time-limited 6-digit verification code.
              </p>
              <div class="form-group" style="margin-top: 14px;">
                <label class="form-label" for="forgot-identifier">Registered Email or Mobile Number *</label>
                <input
                  id="forgot-identifier"
                  type="text"
                  class="form-control"
                  formControlName="identifier"
                  placeholder="name@careeriq.com or +1 555-0199">
                <div *ngIf="forgotForm.get('identifier')?.invalid && forgotForm.get('identifier')?.touched" class="form-error">
                  Please enter your registered email address or mobile number.
                </div>
              </div>

              <div class="modal-actions" style="margin-top: 22px;">
                <button type="button" class="btn btn-secondary" (click)="setAuthMode('LOGIN')">Back to Sign In</button>
                <button type="submit" class="btn btn-primary" [disabled]="forgotForm.invalid || isAuthSubmitting" id="btn-send-otp">
                  <span>{{ isAuthSubmitting ? 'Sending Code...' : 'Send Verification Code' }}</span>
                </button>
              </div>
            </form>

            <!-- Step 2: Verify 6-digit OTP -->
            <form *ngIf="recoveryStep === 'VERIFY'" [formGroup]="otpForm" (ngSubmit)="submitOtpVerify()">
              <p class="modal-desc">
                We've sent a 6-digit verification code to:
                <strong class="text-accent">{{ maskedDestination || recoveryIdentifier }}</strong>
              </p>
              <div *ngIf="isMobileNumber(recoveryIdentifier)" class="alert-banner info" style="margin: 12px 0; font-size: 0.8rem; padding: 8px 12px; background: rgba(59, 130, 246, 0.12); border: 1px solid rgba(59, 130, 246, 0.3); border-radius: 6px; color: #93c5fd;">
                SMS gateway is unconfigured; the verification OTP has been securely routed to your registered account email.
              </div>

              <div class="form-group" style="margin-top: 14px;">
                <label class="form-label" style="text-align: center; margin-bottom: 6px;">Enter 6-Digit Code *</label>
                <div class="otp-boxes-group" (paste)="onOtpPaste($event)">
                  <input
                    *ngFor="let digit of otpDigits; let i = index"
                    [id]="'otp-digit-' + i"
                    type="text"
                    inputmode="numeric"
                    pattern="[0-9]*"
                    maxlength="1"
                    class="otp-digit-box"
                    [value]="otpDigits[i]"
                    (input)="onOtpDigitInput($event, i)"
                    (keydown)="onOtpKeyDown($event, i)"
                    autocomplete="one-time-code"
                    [attr.aria-label]="'Verification code digit ' + (i + 1)">
                </div>
                <input type="hidden" formControlName="otp">
                <div *ngIf="otpForm.get('otp')?.invalid && otpForm.get('otp')?.touched" class="form-error" style="text-align: center;">
                  Please enter all 6 digits of the verification code.
                </div>
              </div>

              <div class="resend-row">
                <span>Didn't receive the code?</span>
                <button
                  type="button"
                  class="btn-link-action"
                  [disabled]="resendCooldown > 0 || isAuthSubmitting"
                  (click)="resendOtp()"
                  id="btn-resend-otp">
                  {{ resendCooldown > 0 ? ('Resend in ' + resendCooldown + 's') : 'Resend Code' }}
                </button>
              </div>

              <div class="modal-actions" style="margin-top: 22px;">
                <button type="button" class="btn btn-secondary" (click)="recoveryStep = 'REQUEST'">Back</button>
                <button type="submit" class="btn btn-primary" [disabled]="otpForm.invalid || isAuthSubmitting" id="btn-verify-otp">
                  <span>{{ isAuthSubmitting ? 'Verifying...' : 'Verify Code' }}</span>
                </button>
              </div>
            </form>

            <!-- Step 3: Set New Password -->
            <form *ngIf="recoveryStep === 'PASSWORD'" [formGroup]="newPasswordForm" (ngSubmit)="submitNewPasswordWithOtp()">
              <p class="modal-desc">
                Code verified! Enter your new password below.
              </p>
              <div class="form-group" style="margin-top: 14px;">
                <div class="label-with-action">
                  <label class="form-label" for="otp-new-password">New Password *</label>
                  <button type="button" class="btn-link-action" (click)="showOtpNewPassword = !showOtpNewPassword">
                    {{ showOtpNewPassword ? 'Hide' : 'Show' }}
                  </button>
                </div>
                <input
                  id="otp-new-password"
                  [type]="showOtpNewPassword ? 'text' : 'password'"
                  class="form-control"
                  formControlName="newPassword"
                  placeholder="Min 6 characters">
                <div *ngIf="newPasswordForm.get('newPassword')?.invalid && newPasswordForm.get('newPassword')?.touched" class="form-error">
                  Password must be at least 6 characters.
                </div>
                <span class="password-hint">Use 8+ characters with uppercase, lowercase, numbers, and symbols for best security.</span>
              </div>

              <div class="form-group" style="margin-top: 14px;">
                <div class="label-with-action">
                  <label class="form-label" for="otp-confirm-password">Confirm New Password *</label>
                  <button type="button" class="btn-link-action" (click)="showOtpConfirmPassword = !showOtpConfirmPassword">
                    {{ showOtpConfirmPassword ? 'Hide' : 'Show' }}
                  </button>
                </div>
                <input
                  id="otp-confirm-password"
                  [type]="showOtpConfirmPassword ? 'text' : 'password'"
                  class="form-control"
                  formControlName="confirmPassword"
                  placeholder="Re-enter new password">
                <div *ngIf="newPasswordForm.hasError('passwordMismatch') && newPasswordForm.get('confirmPassword')?.touched" class="form-error">
                  Passwords do not match.
                </div>
              </div>

              <div class="modal-actions" style="margin-top: 22px;">
                <button type="button" class="btn btn-secondary" (click)="setAuthMode('LOGIN')">Cancel</button>
                <button type="submit" class="btn btn-primary" [disabled]="newPasswordForm.invalid || isAuthSubmitting" id="btn-update-password">
                  <span>{{ isAuthSubmitting ? 'Updating...' : 'Reset Password' }}</span>
                </button>
              </div>
            </form>

            <!-- Step 4: Success View -->
            <div *ngIf="recoveryStep === 'SUCCESS'" class="reset-success-card animate-fade-in" style="text-align: center; padding: 16px 8px;">
              <div class="success-icon-badge" style="width: 56px; height: 56px; border-radius: 50%; background: rgba(16, 185, 129, 0.15); border: 1px solid rgba(16, 185, 129, 0.4); color: #34d399; display: flex; align-items: center; justify-content: center; margin: 0 auto 16px auto;">
                <svg viewBox="0 0 24 24" width="28" height="28" fill="none" stroke="currentColor" stroke-width="2.5">
                  <polyline points="20 6 9 17 4 12"></polyline>
                </svg>
              </div>
              <h4 style="font-size: 1.15rem; font-weight: 700; color: var(--text-primary); margin-bottom: 8px;">
                Password Reset Complete
              </h4>
              <p class="modal-desc" style="margin-bottom: 24px;">
                Your password has been successfully updated. You can now sign in to your CareerIQ account using your new credentials.
              </p>
              <button
                type="button"
                class="btn btn-primary"
                style="width: 100%;"
                (click)="setAuthMode('LOGIN')"
                id="btn-return-signin">
                Return to Sign In
              </button>
            </div>
          </div>

          <!-- 4. RESET PASSWORD FORM -->
          <form *ngIf="authMode === 'RESET'" [formGroup]="resetForm" (ngSubmit)="submitResetPassword()">
            <div class="form-group">
              <label class="form-label" for="reset-token">Password Reset Token *</label>
              <input
                id="reset-token"
                type="text"
                class="form-control font-mono"
                formControlName="token"
                placeholder="Enter 32-character token">
            </div>

            <div class="form-group" style="margin-top: 12px;">
              <label class="form-label" for="reset-new-password">New Password *</label>
              <input
                id="reset-new-password"
                type="password"
                class="form-control"
                formControlName="newPassword"
                placeholder="Min 6 characters">
            </div>

            <div class="form-group" style="margin-top: 12px;">
              <label class="form-label" for="reset-confirm-password">Confirm New Password *</label>
              <input
                id="reset-confirm-password"
                type="password"
                class="form-control"
                formControlName="confirmPassword"
                placeholder="Re-enter new password">
              <div *ngIf="resetForm.hasError('passwordMismatch') && resetForm.get('confirmPassword')?.touched" class="form-error">
                Passwords do not match.
              </div>
            </div>

            <div class="modal-actions" style="margin-top: 20px;">
              <button type="button" class="btn btn-secondary" (click)="setAuthMode('LOGIN')">Cancel</button>
              <button type="submit" class="btn btn-primary" [disabled]="resetForm.invalid || isAuthSubmitting">
                <span>{{ isAuthSubmitting ? 'Updating...' : 'Set New Password' }}</span>
              </button>
            </div>
          </form>
        </div>
      </div>
    </div>

    <!-- Help & Support Modal -->
    <div *ngIf="showHelpModal" class="modal-backdrop animate-fade-in" (click)="closeHelpModal()">
      <div class="modal-card" (click)="$event.stopPropagation()" style="max-width: 580px;">
        <div class="modal-header">
          <h2 class="modal-title">CareerIQ Help &amp; Support</h2>
          <button class="btn-close" (click)="closeHelpModal()">✕</button>
        </div>
        <div class="modal-body" style="display: flex; flex-direction: column; gap: 16px; font-size: 0.9rem; color: #cbd5e1; line-height: 1.5;">
          <!-- Support Contact Section -->
          <div class="glass-panel support-contact-card" style="padding: 16px 20px; border-radius: 12px; border-left: 4px solid var(--primary); background: rgba(99, 102, 241, 0.08);">
            <div style="display: flex; align-items: center; justify-content: space-between; margin-bottom: 10px; flex-wrap: wrap; gap: 8px;">
              <span style="font-size: 0.8rem; font-weight: 700; text-transform: uppercase; letter-spacing: 0.06em; color: var(--primary-light);">Platform Support &amp; Contact</span>
              <span class="badge badge-primary font-mono" style="font-size: 0.725rem;">Developer Contact</span>
            </div>
            <h3 style="margin: 0 0 12px 0; font-size: 1.15rem; font-weight: 800; color: var(--text-primary);">Chanumolu Vamsi Mohan Krishna</h3>
            <div style="display: flex; flex-direction: column; gap: 10px;">
              <!-- Email link -->
              <a href="mailto:vamsichanumolu72@gmail.com" class="support-contact-link" style="display: inline-flex; align-items: center; gap: 10px; color: var(--text-primary); text-decoration: none; font-size: 0.925rem; font-weight: 600;">
                <span class="support-icon-wrap" style="display: inline-flex; align-items: center; justify-content: center; width: 32px; height: 32px; border-radius: 8px; background: rgba(99, 102, 241, 0.2); color: var(--primary-light);">
                  <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
                    <path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"></path>
                    <polyline points="22,6 12,13 2,6"></polyline>
                  </svg>
                </span>
                <span>vamsichanumolu72&#64;gmail.com</span>
              </a>
              <!-- Phone link -->
              <a href="tel:6300565465" class="support-contact-link" style="display: inline-flex; align-items: center; gap: 10px; color: var(--text-primary); text-decoration: none; font-size: 0.925rem; font-weight: 600;">
                <span class="support-icon-wrap" style="display: inline-flex; align-items: center; justify-content: center; width: 32px; height: 32px; border-radius: 8px; background: rgba(16, 185, 129, 0.2); color: #34d399;">
                  <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
                    <path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72 12.84 12.84 0 0 0 .7 2.81 2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45 12.84 12.84 0 0 0 2.81.7A2 2 0 0 1 22 16.92z"></path>
                  </svg>
                </span>
                <span>6300565465</span>
              </a>
            </div>
          </div>
          <div class="glass-panel" style="padding: 14px 18px; border-radius: 10px;">
            <h4 style="margin: 0 0 6px 0; color: #818cf8;">Live Job Discovery &amp; Smart Matching</h4>
            <p style="margin: 0;">Aggregate active vacancies from Remotive and your local PostgreSQL repository. Match any live opening directly against your uploaded resume to calculate dimensional fit, requirement gaps, and evidence verification.</p>
          </div>
          <div class="glass-panel" style="padding: 14px 18px; border-radius: 10px;">
            <h4 style="margin: 0 0 6px 0; color: #34d399;">Technical Interview Preparation</h4>
            <p style="margin: 0;">Access 149 comprehensive engineering subsections across 7 core disciplines. Study the architectural lessons, then take timed 10-question evaluation quizzes (60% passing threshold, up to 4 attempts) to achieve verified subsection mastery.</p>
          </div>
          <div class="glass-panel" style="padding: 14px 18px; border-radius: 10px;">
            <h4 style="margin: 0 0 6px 0; color: #38bdf8;">Profile &amp; Personalization</h4>
            <p style="margin: 0;">Manage your bio, LinkedIn, GitHub, and portfolio links in your Profile. Tailor themes (Dark/Light/System) and interface preferences in Personalization.</p>
          </div>
        </div>
        <div class="modal-actions" style="margin-top: 18px;">
          <button class="btn btn-secondary" (click)="closeHelpModal()">Close</button>
        </div>
      </div>
    </div>
  `,
  styles: [`
    :host {
      display: block;
    }

    .navbar-wrapper {
      position: sticky;
      top: 12px;
      z-index: 1000;
      margin: 12px 24px;
      padding: 10px 20px;
      border-radius: var(--radius-lg);
    }

    .navbar-container {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 20px;
      flex-wrap: wrap;
    }

    .navbar-brand-group {
      display: flex;
      align-items: center;
      gap: 20px;
    }

    .navbar-brand {
      display: flex;
      align-items: center;
      gap: 10px;
      text-decoration: none;
      color: var(--text-primary);
      transition: opacity var(--transition-fast);
    }

    .navbar-brand:hover {
      opacity: 0.92;
    }

    .brand-icon {
      width: 38px;
      height: 38px;
      border-radius: var(--radius-md);
      background: var(--primary-gradient);
      display: flex;
      align-items: center;
      justify-content: center;
      color: #ffffff;
      box-shadow: 0 0 15px rgba(99, 102, 241, 0.4);
    }

    .brand-name {
      font-size: 1.35rem;
      font-weight: 800;
      letter-spacing: -0.02em;
    }

    .brand-accent {
      background: linear-gradient(135deg, #818cf8 0%, #38bdf8 100%);
      -webkit-background-clip: text;
      -webkit-text-fill-color: transparent;
    }

    .navbar-nav {
      display: flex;
      align-items: center;
    }

    .nav-link-home {
      display: flex;
      align-items: center;
      gap: 6px;
      padding: 8px 14px;
      border-radius: var(--radius-md);
      font-size: 0.9rem;
      font-weight: 600;
      color: var(--text-secondary);
      text-decoration: none;
      transition: all var(--transition-fast);
      background: rgba(255, 255, 255, 0.03);
      border: 1px solid transparent;
    }

    .nav-link-home:hover {
      color: #ffffff;
      background: rgba(255, 255, 255, 0.07);
    }

    .nav-link-home.active {
      color: #ffffff;
      background: rgba(99, 102, 241, 0.15);
      border-color: rgba(99, 102, 241, 0.35);
    }

    .home-icon {
      stroke-width: 2.2;
    }

    .nav-actions {
      display: flex;
      align-items: center;
      gap: 12px;
    }

    .user-menu-wrapper {
      position: relative;
    }

    .user-profile-badge {
      display: flex;
      align-items: center;
      gap: 10px;
      padding: 5px 12px;
      background: rgba(255, 255, 255, 0.05);
      border: 1px solid var(--border-subtle);
      border-radius: var(--radius-full);
      cursor: pointer;
      transition: all var(--transition-fast);
      color: inherit;
      outline: none;
    }

    .user-profile-badge:hover {
      background: rgba(255, 255, 255, 0.09);
      border-color: rgba(99, 102, 241, 0.4);
    }

    .dropdown-chevron {
      color: var(--text-muted);
      transition: transform 0.2s ease;
    }

    .dropdown-chevron.rotated {
      transform: rotate(180deg);
    }

    .user-dropdown-menu {
      position: absolute;
      top: calc(100% + 8px);
      right: 0;
      width: 250px;
      background: #0f172a;
      border: 1px solid var(--border-medium);
      border-radius: var(--radius-lg);
      box-shadow: 0 20px 25px -5px rgba(0, 0, 0, 0.6), 0 8px 10px -6px rgba(0, 0, 0, 0.5);
      z-index: 1000;
      padding: 8px 0;
    }

    .dropdown-header {
      display: flex;
      align-items: center;
      gap: 10px;
      padding: 10px 16px;
    }

    .dropdown-avatar {
      width: 34px;
      height: 34px;
      border-radius: 50%;
      background: var(--primary-gradient);
      color: #fff;
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 0.85rem;
      font-weight: 700;
      flex-shrink: 0;
    }

    .dropdown-user-info {
      display: flex;
      flex-direction: column;
      overflow: hidden;
    }

    .user-full-name {
      font-size: 0.9rem;
      color: #f8fafc;
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }

    .user-email-text {
      font-size: 0.75rem;
      color: var(--text-secondary);
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }

    .dropdown-divider {
      height: 1px;
      background: var(--border-subtle);
      margin: 6px 0;
    }

    .dropdown-nav, .dropdown-footer {
      display: flex;
      flex-direction: column;
    }

    .dropdown-item {
      display: flex;
      align-items: center;
      gap: 10px;
      padding: 9px 16px;
      color: var(--text-secondary);
      text-decoration: none;
      font-size: 0.875rem;
      font-weight: 500;
      background: transparent;
      border: none;
      width: 100%;
      text-align: left;
      cursor: pointer;
      transition: all var(--transition-fast);
      box-sizing: border-box;
    }

    .dropdown-item:hover {
      color: #ffffff;
      background: rgba(255, 255, 255, 0.05);
    }

    .dropdown-item svg {
      color: var(--text-muted);
      flex-shrink: 0;
    }

    .dropdown-item:hover svg {
      color: #818cf8;
    }

    .dropdown-item.text-danger:hover svg {
      color: #fb7185;
    }

    .user-avatar {
      width: 28px;
      height: 28px;
      border-radius: 50%;
      background: var(--primary-gradient);
      color: #ffffff;
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 0.75rem;
      font-weight: 700;
    }

    .user-name {
      font-size: 0.85rem;
      color: var(--text-primary);
      max-width: 140px;
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }

    .text-danger {
      color: #fb7185 !important;
    }

    /* Modal Backdrop: Full-viewport fixed overlay outside sticky navbar */
    .modal-backdrop {
      position: fixed;
      inset: 0;
      width: 100vw;
      height: 100dvh;
      background: rgba(10, 15, 29, 0.88);
      backdrop-filter: blur(12px);
      -webkit-backdrop-filter: blur(12px);
      z-index: 999999;
      display: flex;
      align-items: flex-start;
      justify-content: center;
      padding: 32px 16px;
      overflow-y: auto;
      overflow-x: hidden;
      box-sizing: border-box;
    }

    .modal-card {
      width: 100%;
      max-width: 480px;
      margin: auto;
      max-height: calc(100dvh - 48px);
      display: flex;
      flex-direction: column;
      padding: 28px;
      border-radius: var(--radius-xl);
      background: #0f172a;
      border: 1px solid var(--border-medium);
      box-shadow: 0 25px 50px -12px rgba(0, 0, 0, 0.85);
      box-sizing: border-box;
    }

    .modal-header {
      display: flex;
      align-items: center;
      justify-content: space-between;
      margin-bottom: 20px;
      flex-shrink: 0;
    }

    .modal-body {
      overflow-y: auto;
      overflow-x: hidden;
      max-height: calc(100dvh - 160px);
      padding-right: 4px;
    }

    .modal-title {
      font-size: 1.2rem;
      font-weight: 700;
      color: var(--text-primary);
    }

    .modal-desc {
      font-size: 0.875rem;
      color: var(--text-secondary);
      line-height: 1.5;
    }

    .text-accent {
      color: #818cf8;
      font-weight: 600;
      word-break: break-all;
    }

    .tab-toggles {
      display: flex;
      gap: 16px;
    }

    .tab-toggle-btn {
      background: none;
      border: none;
      color: var(--text-secondary);
      font-size: 1rem;
      font-weight: 700;
      cursor: pointer;
      padding-bottom: 4px;
      border-bottom: 2px solid transparent;
      transition: all var(--transition-fast);
    }

    .tab-toggle-btn.active {
      color: #ffffff;
      border-bottom-color: #6366f1;
    }

    .btn-close {
      background: none;
      border: none;
      color: var(--text-muted);
      font-size: 1.2rem;
      cursor: pointer;
    }

    .auth-error-banner {
      padding: 10px 14px;
      border-radius: var(--radius-md);
      background: rgba(244, 63, 94, 0.15);
      border: 1px solid rgba(244, 63, 94, 0.35);
      color: #fb7185;
      font-size: 0.85rem;
      margin-bottom: 16px;
      flex-shrink: 0;
    }

    .auth-notice-banner {
      padding: 10px 14px;
      border-radius: var(--radius-md);
      background: rgba(99, 102, 241, 0.15);
      border: 1px solid rgba(99, 102, 241, 0.35);
      color: #818cf8;
      font-size: 0.85rem;
      margin-bottom: 16px;
      flex-shrink: 0;
    }

    .form-group {
      display: flex;
      flex-direction: column;
      gap: 6px;
    }

    .form-row {
      display: flex;
      gap: 12px;
    }

    .flex-1 {
      flex: 1;
    }

    .form-row-between {
      display: flex;
      align-items: center;
      justify-content: space-between;
    }

    .label-with-action {
      display: flex;
      align-items: center;
      justify-content: space-between;
    }

    .btn-link-action {
      background: none;
      border: none;
      color: var(--primary-light);
      font-size: 0.775rem;
      cursor: pointer;
      text-decoration: underline;
    }

    .link-muted {
      color: var(--text-secondary);
      text-decoration: none;
      cursor: pointer;
    }

    .link-muted:hover {
      color: var(--text-primary);
      text-decoration: underline;
    }

    .font-sm {
      font-size: 0.825rem;
    }

    .checkbox-label {
      display: inline-flex;
      align-items: center;
      gap: 8px;
      cursor: pointer;
      color: var(--text-secondary);
      user-select: none;
    }

    .form-error {
      color: #fb7185;
      font-size: 0.775rem;
      margin-top: 2px;
    }

    .modal-actions {
      display: flex;
      justify-content: flex-end;
      gap: 12px;
    }

    /* Social OAuth Buttons */
    .social-auth-group {
      display: flex;
      flex-direction: column;
      gap: 10px;
      margin-bottom: 16px;
    }

    .btn-social {
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 10px;
      width: 100%;
      padding: 10px 16px;
      border-radius: var(--radius-md);
      background: rgba(255, 255, 255, 0.05);
      border: 1px solid var(--border-medium);
      color: var(--text-primary);
      font-size: 0.9rem;
      font-weight: 600;
      cursor: pointer;
      transition: all var(--transition-fast);
    }

    .btn-social:hover:not(:disabled) {
      background: rgba(255, 255, 255, 0.1);
      border-color: rgba(255, 255, 255, 0.25);
      transform: translateY(-1px);
    }

    .btn-social:disabled {
      opacity: 0.65;
      cursor: not-allowed;
      transform: none;
    }

    .auth-divider {
      display: flex;
      align-items: center;
      text-align: center;
      margin: 16px 0;
      color: var(--text-muted);
      font-size: 0.775rem;
      text-transform: uppercase;
      letter-spacing: 0.05em;
    }

    .auth-divider::before,
    .auth-divider::after {
      content: '';
      flex: 1;
      border-bottom: 1px solid var(--border-medium);
    }

    .auth-divider span {
      padding: 0 10px;
    }

    /* 6-Digit OTP Boxes & Group */
    .otp-boxes-group {
      display: flex;
      justify-content: center;
      gap: 10px;
      margin: 10px 0;
    }

    .otp-digit-box {
      width: 48px;
      height: 54px;
      font-size: 1.5rem;
      font-weight: 700;
      text-align: center;
      font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
      color: var(--text-primary);
      background: rgba(15, 23, 42, 0.6);
      border: 1.5px solid var(--border-medium);
      border-radius: var(--radius-md);
      transition: all var(--transition-fast);
      outline: none;
      box-sizing: border-box;
    }

    .otp-digit-box:focus {
      border-color: #6366f1;
      box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.25);
      background: rgba(15, 23, 42, 0.9);
      transform: translateY(-1px);
    }

    .otp-input-field {
      font-size: 1.5rem !important;
      letter-spacing: 0.4em !important;
      text-align: center !important;
      font-family: monospace !important;
      font-weight: 700 !important;
      padding: 12px !important;
    }

    .resend-row {
      display: flex;
      align-items: center;
      justify-content: space-between;
      margin-top: 10px;
      font-size: 0.825rem;
      color: var(--text-secondary);
    }

    .password-hint {
      font-size: 0.75rem;
      color: var(--text-muted);
      margin-top: 4px;
    }

    @media (max-width: 480px) {
      .otp-digit-box {
        width: 40px;
        height: 48px;
        font-size: 1.25rem;
        gap: 6px;
      }
    }

    @media (max-width: 640px) {
      .navbar-wrapper {
        margin: 8px 12px;
        padding: 8px 14px;
      }
      .brand-name {
        font-size: 1.15rem;
      }
      .form-row {
        flex-direction: column;
      }
    }
  `]
})
export class NavbarComponent implements OnInit, OnDestroy {
  public apiService = inject(ApiService);
  public authService = inject(AuthService);
  private fb = inject(FormBuilder);
  private cdr = inject(ChangeDetectorRef);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  currentUser: UserDto | null = null;
  isUserDropdownOpen = false;
  showHelpModal = false;
  showAuthModal = false;
  authMode: 'LOGIN' | 'REGISTER' | 'FORGOT' | 'RESET' = 'LOGIN';
  recoveryStep: 'REQUEST' | 'VERIFY' | 'PASSWORD' | 'SUCCESS' = 'REQUEST';
  recoveryIdentifier = '';
  maskedDestination = '';
  otpDigits: string[] = ['', '', '', '', '', ''];
  resendCooldown = 0;
  private cooldownInterval: any = null;
  verifiedResetToken = '';
  returnUrl = '/dashboard';
  authError: string | null = null;
  authNotice: string | null = null;
  isAuthSubmitting = false;
  oauthSubmittingProvider: 'google' | 'github' | null = null;
  private oauthRequestSub: Subscription | null = null;
  private oauthNoticeTimeout: any = null;

  showPassword = false;
  showRegPassword = false;
  showOtpNewPassword = false;
  showOtpConfirmPassword = false;

  loginForm: FormGroup = this.fb.group({
    identifier: ['', Validators.required],
    password: ['', Validators.required],
    rememberMe: [false]
  });

  registerForm: FormGroup = this.fb.group({
    fullName: ['', Validators.required],
    email: ['', [Validators.required, Validators.email]],
    mobileNumber: [''],
    password: ['', [Validators.required, Validators.minLength(6)]],
    confirmPassword: ['', Validators.required],
    agreeTerms: [false, Validators.requiredTrue]
  }, { validators: passwordMatchValidator });

  forgotForm: FormGroup = this.fb.group({
    identifier: ['', Validators.required]
  });

  otpForm: FormGroup = this.fb.group({
    otp: ['', [Validators.required, Validators.pattern('^[0-9]{6}$')]]
  });

  newPasswordForm: FormGroup = this.fb.group({
    newPassword: ['', [Validators.required, Validators.minLength(6)]],
    confirmPassword: ['', Validators.required]
  }, { validators: resetPasswordMatchValidator });

  resetForm: FormGroup = this.fb.group({
    token: ['', Validators.required],
    newPassword: ['', [Validators.required, Validators.minLength(6)]],
    confirmPassword: ['', Validators.required]
  }, { validators: resetPasswordMatchValidator });

  ngOnInit(): void {
    this.loginForm.valueChanges.subscribe(() => {
      if (this.authError) {
        this.authError = null;
        this.cdr.markForCheck();
      }
    });

    this.authService.currentUser$.subscribe((u) => {
      this.currentUser = u;
      this.cdr.markForCheck();
    });

    if (this.authService.isAuthenticated()) {
      const ready$ = this.apiService.waitForBackendReady$
        ? this.apiService.waitForBackendReady$()
        : of(true);
      ready$.pipe(
        filter((ready) => ready),
        switchMap(() => this.authService.loadCurrentUser())
      ).subscribe({
        next: () => this.cdr.markForCheck(),
        error: () => this.cdr.markForCheck()
      });
    }

    this.authService.authModalState$.subscribe((state) => {
      if (state.open) {
        this.authMode = state.mode;
        this.returnUrl = state.returnUrl || this.returnUrl || '/dashboard';
        if (state.resetToken) {
          this.resetForm.patchValue({ token: state.resetToken });
        }
        this.authError = null;
        this.authNotice = null;
        this.showAuthModal = true;
        this.lockBodyScroll(true);
      } else {
        this.showAuthModal = false;
        this.lockBodyScroll(false);
      }
      this.cdr.markForCheck();
    });

    this.route.queryParams.subscribe((params) => {
      if (params['oauthToken']) {
        this.authService.handleAuthSuccess({ token: params['oauthToken'] });
        const ret = params['returnUrl'] || '/dashboard';
        this.closeAuthModal();
        this.router.navigateByUrl(ret);
      } else if (params['oauthError']) {
        this.openAuthModal('LOGIN');
        this.authError = decodeURIComponent(params['oauthError']);
      } else if (params['auth'] === 'login' || params['auth'] === 'register' || params['auth'] === 'reset') {
        const mode = params['auth'] === 'register' ? 'REGISTER' : (params['auth'] === 'reset' ? 'RESET' : 'LOGIN');
        const ret = params['returnUrl'] || '/dashboard';
        this.openAuthModal(mode, ret);
      }
    });
  }

  ngOnDestroy(): void {
    this.cancelPendingOAuth();
    this.lockBodyScroll(false);
    if (this.cooldownInterval) {
      clearInterval(this.cooldownInterval);
      this.cooldownInterval = null;
    }
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.showAuthModal) {
      this.closeAuthModal();
    }
    if (this.showHelpModal) {
      this.closeHelpModal();
    }
    this.closeUserDropdown();
  }

  @HostListener('document:click')
  onDocumentClick(): void {
    this.isUserDropdownOpen = false;
  }

  toggleUserDropdown(): void {
    this.isUserDropdownOpen = !this.isUserDropdownOpen;
  }

  closeUserDropdown(): void {
    this.isUserDropdownOpen = false;
  }

  openHelpModal(): void {
    this.showHelpModal = true;
    this.lockBodyScroll(true);
    this.cdr.markForCheck();
  }

  closeHelpModal(): void {
    this.showHelpModal = false;
    this.lockBodyScroll(false);
    this.cdr.markForCheck();
  }

  private lockBodyScroll(lock: boolean): void {
    if (typeof document !== 'undefined' && document.body) {
      document.body.style.overflow = lock ? 'hidden' : '';
    }
  }

  onLaunchApp(targetUrl: string = '/dashboard'): void {
    if (this.authService.isAuthenticated()) {
      this.router.navigateByUrl(targetUrl);
    } else {
      this.openAuthModal('LOGIN', targetUrl);
    }
  }

  openAuthModal(mode: 'LOGIN' | 'REGISTER' | 'FORGOT' | 'RESET' = 'LOGIN', returnUrl: string = '/dashboard'): void {
    this.authMode = mode;
    this.returnUrl = returnUrl;
    this.authError = null;
    this.authNotice = null;
    this.showAuthModal = true;
    this.lockBodyScroll(true);
    this.cdr.markForCheck();
  }

  closeAuthModal(): void {
    this.cancelPendingOAuth();
    this.showAuthModal = false;
    this.authError = null;
    this.authNotice = null;
    this.isAuthSubmitting = false;
    this.lockBodyScroll(false);
    this.authService.closeAuthModal();
    this.cdr.markForCheck();
  }

  setAuthMode(mode: 'LOGIN' | 'REGISTER' | 'FORGOT' | 'RESET'): void {
    this.cancelPendingOAuth();
    this.authMode = mode;
    this.recoveryStep = 'REQUEST';
    this.authError = null;
    this.authNotice = null;
    this.isAuthSubmitting = false;
    this.maskedDestination = '';
    this.otpDigits = ['', '', '', '', '', ''];
    this.showOtpNewPassword = false;
    this.showOtpConfirmPassword = false;
    this.otpForm.reset();
    this.cdr.markForCheck();
  }

  isMobileNumber(value?: string): boolean {
    if (!value) return false;
    const clean = value.replace(/[\s\-\(\)\+]/g, '');
    return /^\d{7,15}$/.test(clean);
  }

  maskIdentifier(id: string): string {
    if (!id) return '';
    if (id.includes('@')) {
      const [local, domain] = id.split('@');
      if (local.length <= 2) {
        return `${local[0] || ''}***@${domain}`;
      }
      return `${local[0]}***${local[local.length - 1]}@${domain}`;
    }
    const clean = id.replace(/\s+/g, '');
    if (clean.length > 4) {
      return `***-***-${clean.slice(-4)}`;
    }
    return '***';
  }

  onOtpDigitInput(event: Event, index: number): void {
    const input = event.target as HTMLInputElement;
    let val = input.value || '';
    val = val.replace(/\D/g, '');
    if (val.length > 1) {
      val = val.slice(-1);
    }
    this.otpDigits[index] = val;
    input.value = val;
    this.syncOtpForm();

    if (val && index < 5) {
      this.focusOtpBox(index + 1);
    }
  }

  onOtpKeyDown(event: KeyboardEvent, index: number): void {
    if (event.key === 'Backspace') {
      if (!this.otpDigits[index] && index > 0) {
        event.preventDefault();
        this.otpDigits[index - 1] = '';
        this.focusOtpBox(index - 1);
        this.syncOtpForm();
      } else {
        this.otpDigits[index] = '';
        this.syncOtpForm();
      }
    } else if (event.key === 'ArrowLeft' && index > 0) {
      event.preventDefault();
      this.focusOtpBox(index - 1);
    } else if (event.key === 'ArrowRight' && index < 5) {
      event.preventDefault();
      this.focusOtpBox(index + 1);
    }
  }

  onOtpPaste(event: ClipboardEvent): void {
    event.preventDefault();
    const pasted = event.clipboardData?.getData('text') || '';
    const digitsOnly = pasted.replace(/\D/g, '').slice(0, 6);
    if (!digitsOnly) return;

    for (let i = 0; i < 6; i++) {
      this.otpDigits[i] = digitsOnly[i] || '';
      const el = document.getElementById(`otp-digit-${i}`) as HTMLInputElement;
      if (el) {
        el.value = this.otpDigits[i];
      }
    }
    this.syncOtpForm();

    const nextIndex = Math.min(digitsOnly.length, 5);
    this.focusOtpBox(nextIndex);
  }

  focusOtpBox(index: number): void {
    setTimeout(() => {
      const el = document.getElementById(`otp-digit-${index}`) as HTMLInputElement;
      if (el) {
        el.focus();
        el.select();
      }
    }, 10);
  }

  syncOtpForm(): void {
    const fullCode = this.otpDigits.join('');
    this.otpForm.patchValue({ otp: fullCode });
    this.otpForm.get('otp')?.markAsTouched();
    this.cdr.markForCheck();
  }

  startCooldownTimer(seconds: number = 60): void {
    if (this.cooldownInterval) {
      clearInterval(this.cooldownInterval);
    }
    this.resendCooldown = seconds;
    this.cooldownInterval = setInterval(() => {
      this.resendCooldown--;
      if (this.resendCooldown <= 0) {
        clearInterval(this.cooldownInterval);
        this.cooldownInterval = null;
      }
      this.cdr.markForCheck();
    }, 1000);
  }

  private cancelPendingOAuth(): void {
    if (this.oauthRequestSub) {
      this.oauthRequestSub.unsubscribe();
      this.oauthRequestSub = null;
    }
    if (this.oauthNoticeTimeout) {
      clearTimeout(this.oauthNoticeTimeout);
      this.oauthNoticeTimeout = null;
    }
    this.oauthSubmittingProvider = null;
  }

  protected navigateExternal(url: string): void {
    window.location.href = url;
  }

  initiateOAuth(provider: 'google' | 'github'): void {
    if (this.oauthSubmittingProvider) {
      return;
    }

    this.cancelPendingOAuth();
    this.oauthSubmittingProvider = provider;
    this.authError = null;
    this.authNotice = null;
    this.cdr.markForCheck();

    const providerLabel = provider === 'google' ? 'Google' : 'GitHub';
    this.oauthNoticeTimeout = setTimeout(() => {
      if (this.oauthSubmittingProvider === provider) {
        this.authNotice = `Connecting to ${providerLabel} sign-in. This may take a moment if the server is waking up...`;
        this.cdr.markForCheck();
      }
    }, 3500);

    try {
      sessionStorage.setItem('careeriq_oauth_provider', provider);
    } catch {
      // Ignore if sessionStorage is unavailable
    }

    this.oauthRequestSub = this.authService.getOAuthAuthorizationUrl(provider).pipe(
      finalize(() => {
        if (this.oauthNoticeTimeout) {
          clearTimeout(this.oauthNoticeTimeout);
          this.oauthNoticeTimeout = null;
        }
        this.oauthSubmittingProvider = null;
        this.oauthRequestSub = null;
        this.cdr.markForCheck();
      })
    ).subscribe({
      next: (res) => {
        const url = res?.authorizationUrl?.trim();
        if (res?.configured === false || !url || !/^https?:\/\//i.test(url)) {
          this.authNotice = null;
          this.authError = getCleanServerMessage({ error: { message: res?.message } }) ||
            `${providerLabel} sign-in is currently unavailable. Please try again in a moment.`;
          this.cdr.markForCheck();
          return;
        }
        this.authNotice = null;
        this.navigateExternal(url);
      },
      error: (err) => {
        this.authNotice = null;
        if (err?.status === 0 || err?.status === 500 || err?.status === 502 || err?.status === 503 || err?.status === 504 || err?.name === 'TimeoutError') {
          this.authError = formatFriendlyError(err, `${providerLabel} sign-in is temporarily unavailable. Please try again in a moment.`);
        } else {
          const msg = getCleanServerMessage(err) || err.error?.message || 'Social sign-in is not configured on this server.';
          this.authError = `${providerLabel} OAuth is not configured on this server: ${msg}`;
        }
        this.cdr.markForCheck();
      }
    });
  }

  submitLogin(): void {
    if (this.loginForm.invalid) {
      this.loginForm.markAllAsTouched();
      return;
    }

    this.cancelPendingOAuth();
    this.isAuthSubmitting = true;
    this.authError = null;
    this.authNotice = null;
    this.cdr.markForCheck();

    const val = this.loginForm.value;
    this.authService.login({
      identifier: val.identifier.trim(),
      password: val.password,
      rememberMe: val.rememberMe
    }).subscribe({
      next: () => {
        this.isAuthSubmitting = false;
        const target = this.returnUrl || '/dashboard';
        this.closeAuthModal();
        this.router.navigateByUrl(target);
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isAuthSubmitting = false;
        if (err?.status === 401 || err?.status === 403) {
          this.authError = getCleanServerMessage(err) || 'Incorrect username/email or password. Please try again.';
        } else {
          this.authError = formatFriendlyError(err, 'Unable to sign in right now. Please try again in a moment.');
        }
        this.cdr.markForCheck();
      }
    });
  }

  submitRegister(): void {
    if (this.registerForm.invalid) {
      this.registerForm.markAllAsTouched();
      return;
    }

    this.cancelPendingOAuth();
    this.isAuthSubmitting = true;
    this.authError = null;
    this.authNotice = null;
    this.cdr.markForCheck();

    const val = this.registerForm.value;
    this.authService.register({
      fullName: val.fullName.trim(),
      email: val.email.trim(),
      mobileNumber: val.mobileNumber ? val.mobileNumber.trim() : undefined,
      password: val.password,
      confirmPassword: val.confirmPassword
    }).subscribe({
      next: () => {
        this.isAuthSubmitting = false;
        const target = this.returnUrl || '/dashboard';
        this.closeAuthModal();
        this.router.navigateByUrl(target);
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isAuthSubmitting = false;
        this.authError = formatFriendlyError(err, 'Registration failed. Please try again.');
        this.cdr.markForCheck();
      }
    });
  }

  submitOtpRequest(): void {
    if (this.forgotForm.invalid) {
      this.forgotForm.markAllAsTouched();
      return;
    }

    this.isAuthSubmitting = true;
    this.authError = null;
    this.authNotice = null;
    this.recoveryIdentifier = this.forgotForm.value.identifier.trim();

    this.authService.requestPasswordResetOtp(this.recoveryIdentifier).subscribe({
      next: (res) => {
        this.isAuthSubmitting = false;
        if (res.status === 'DELIVERY_FAILED' || res.status === 'UNSUPPORTED') {
          this.authError = res.message;
          this.cdr.markForCheck();
          return;
        }
        if (res.status === 'COOLDOWN') {
          this.authError = res.message;
          this.startCooldownTimer(res.cooldownSeconds || 60);
          this.cdr.markForCheck();
          return;
        }
        this.authNotice = res.message;
        this.maskedDestination = res.destination || this.maskIdentifier(this.recoveryIdentifier);
        this.recoveryStep = 'VERIFY';
        this.otpDigits = ['', '', '', '', '', ''];
        this.otpForm.reset();
        this.startCooldownTimer(res.cooldownSeconds || 60);
        this.focusOtpBox(0);
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isAuthSubmitting = false;
        this.authError = formatFriendlyError(err, 'Failed to request reset OTP. Please check identifier.');
        this.cdr.markForCheck();
      }
    });
  }

  submitOtpVerify(): void {
    const otp = this.otpDigits.join('').trim() || this.otpForm.value.otp?.trim() || '';
    if (otp.length !== 6 || !/^\d{6}$/.test(otp)) {
      this.otpForm.get('otp')?.markAsTouched();
      this.authError = 'Please enter a valid 6-digit numeric verification code.';
      this.cdr.markForCheck();
      return;
    }

    this.isAuthSubmitting = true;
    this.authError = null;

    this.authService.verifyOtp({ identifier: this.recoveryIdentifier, otp }).subscribe({
      next: (res) => {
        this.isAuthSubmitting = false;
        this.verifiedResetToken = res.resetToken;
        this.authNotice = res.message;
        this.recoveryStep = 'PASSWORD';
        this.newPasswordForm.reset();
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isAuthSubmitting = false;
        this.authError = formatFriendlyError(err, 'Invalid or expired OTP. Please try again.');
        this.cdr.markForCheck();
      }
    });
  }

  resendOtp(): void {
    if (this.resendCooldown > 0 || !this.recoveryIdentifier) return;

    this.isAuthSubmitting = true;
    this.authError = null;
    this.authService.requestPasswordResetOtp(this.recoveryIdentifier).subscribe({
      next: (res) => {
        this.isAuthSubmitting = false;
        if (res.status === 'DELIVERY_FAILED' || res.status === 'UNSUPPORTED') {
          this.authError = res.message;
          this.cdr.markForCheck();
          return;
        }
        this.authNotice = res.message;
        if (res.destination) {
          this.maskedDestination = res.destination;
        }
        this.startCooldownTimer(res.cooldownSeconds || 60);
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isAuthSubmitting = false;
        this.authError = formatFriendlyError(err, 'Failed to resend OTP. Please try again.');
        this.cdr.markForCheck();
      }
    });
  }

  submitNewPasswordWithOtp(): void {
    if (this.newPasswordForm.invalid) {
      this.newPasswordForm.markAllAsTouched();
      return;
    }

    if (!this.verifiedResetToken) {
      this.authError = 'OTP verification required before resetting password.';
      this.recoveryStep = 'VERIFY';
      this.cdr.markForCheck();
      return;
    }

    this.isAuthSubmitting = true;
    this.authError = null;
    const val = this.newPasswordForm.value;

    this.authService.resetPasswordWithOtp({
      resetToken: this.verifiedResetToken,
      newPassword: val.newPassword,
      confirmPassword: val.confirmPassword
    }).subscribe({
      next: (res) => {
        this.isAuthSubmitting = false;
        this.recoveryStep = 'SUCCESS';
        this.verifiedResetToken = '';
        this.otpDigits = ['', '', '', '', '', ''];
        this.forgotForm.reset();
        this.otpForm.reset();
        this.newPasswordForm.reset();
        this.authNotice = null;
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isAuthSubmitting = false;
        this.authError = formatFriendlyError(err, 'Failed to update password. Please try again.');
        this.cdr.markForCheck();
      }
    });
  }

  submitForgotPassword(): void {
    this.submitOtpRequest();
  }

  submitResetPassword(): void {
    if (this.resetForm.invalid) {
      this.resetForm.markAllAsTouched();
      return;
    }

    this.isAuthSubmitting = true;
    this.authError = null;
    this.cdr.markForCheck();

    const val = this.resetForm.value;
    this.authService.resetPassword({
      token: val.token.trim(),
      newPassword: val.newPassword,
      confirmPassword: val.confirmPassword
    }).subscribe({
      next: (res) => {
        this.isAuthSubmitting = false;
        this.authMode = 'LOGIN';
        this.authNotice = res.message || 'Password reset successfully! Please sign in.';
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isAuthSubmitting = false;
        this.authError = formatFriendlyError(err, 'Failed to reset password.');
        this.cdr.markForCheck();
      }
    });
  }

  logout(): void {
    this.authService.logout();
    this.router.navigate(['/']);
    this.cdr.markForCheck();
  }

  getInitials(name: string): string {
    if (!name) return 'U';
    return name
      .split(' ')
      .map((part) => part[0])
      .join('')
      .toUpperCase()
      .substring(0, 2);
  }
}
