import { Component, OnInit, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators, AbstractControl, ValidationErrors } from '@angular/forms';
import { AuthService } from '../../core/services/auth.service';
import { UserDto } from '../../core/models/auth.model';

function passwordMatchValidator(control: AbstractControl): ValidationErrors | null {
  const newPassword = control.get('newPassword')?.value;
  const confirmPassword = control.get('confirmPassword')?.value;
  if (!newPassword || !confirmPassword) return null;
  return newPassword === confirmPassword ? null : { passwordMismatch: true };
}

@Component({
  selector: 'app-settings',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  template: `
    <div class="settings-page animate-fade-in" id="settings-page-root">
      <header class="page-header">
        <div>
          <h1 class="page-title">Account Settings</h1>
          <p class="page-subtitle">Manage your authenticated candidate credentials, email profile, and security password.</p>
        </div>
      </header>

      <!-- Feedback Alerts -->
      <div *ngIf="profileSuccessMessage" class="alert-banner success animate-fade-in">
        <span>{{ profileSuccessMessage }}</span>
        <button class="btn-close" (click)="profileSuccessMessage = null">✕</button>
      </div>

      <div *ngIf="profileErrorMessage" class="alert-banner danger animate-fade-in">
        <span>{{ profileErrorMessage }}</span>
        <button class="btn-close" (click)="profileErrorMessage = null">✕</button>
      </div>

      <!-- 1. USER ACCOUNT & PROFILE MANAGEMENT CARD -->
      <div class="settings-card glass-panel" id="user-profile-settings-card">
        <div class="card-header">
          <div>
            <h2 class="card-title">Candidate Account Information</h2>
            <p class="card-desc">Your isolated account profile for personal data, resumes, and saved applications.</p>
          </div>
          <span class="badge" [ngClass]="currentUser ? 'badge-success' : 'badge-warning'">
            {{ currentUser ? 'Active Session' : 'Guest' }}
          </span>
        </div>

        <ng-container *ngIf="currentUser; else guestAccountNotice">
          <!-- Profile Information Form -->
          <form [formGroup]="profileForm" (ngSubmit)="saveProfile()" class="profile-form">
            <div class="form-grid">
              <div class="form-group">
                <label class="form-label" for="profile-name">Full Name *</label>
                <input
                  id="profile-name"
                  type="text"
                  class="form-control"
                  formControlName="fullName"
                  placeholder="e.g. Alex Morgan">
                <div *ngIf="profileForm.get('fullName')?.invalid && profileForm.get('fullName')?.touched" class="form-error">
                  Full name is required.
                </div>
              </div>

              <div class="form-group">
                <label class="form-label" for="profile-email">Email Address *</label>
                <input
                  id="profile-email"
                  type="email"
                  class="form-control"
                  formControlName="email"
                  placeholder="alex@careeriq.com">
                <div *ngIf="profileForm.get('email')?.invalid && profileForm.get('email')?.touched" class="form-error">
                  Valid email address is required.
                </div>
              </div>

              <div class="form-group">
                <label class="form-label" for="profile-mobile">Mobile Number (Optional)</label>
                <input
                  id="profile-mobile"
                  type="tel"
                  class="form-control"
                  formControlName="mobileNumber"
                  placeholder="+1 (555) 019-2834">
              </div>

              <div class="form-group">
                <label class="form-label">System Role / Scope</label>
                <input
                  type="text"
                  class="form-control font-mono"
                  [value]="currentUser.role || 'ROLE_USER'"
                  disabled>
              </div>
            </div>

            <div class="form-actions-right">
              <button
                type="submit"
                class="btn btn-primary"
                [disabled]="profileForm.invalid || isUpdatingProfile">
                <span>{{ isUpdatingProfile ? 'Saving Changes...' : 'Save Profile Details' }}</span>
              </button>
            </div>
          </form>

          <!-- Change Password Section -->
          <div class="password-change-section">
            <h3 class="section-subheading">Security &amp; Password Management</h3>
            <p class="section-subdesc">Update your login password encrypted with BCrypt (10 rounds) in PostgreSQL.</p>

            <form [formGroup]="passwordForm" (ngSubmit)="changePassword()" class="password-form">
              <div class="form-grid">
                <div class="form-group">
                  <label class="form-label" for="pwd-current">Current Password *</label>
                  <input
                    id="pwd-current"
                    type="password"
                    class="form-control"
                    formControlName="currentPassword"
                    placeholder="••••••••">
                  <div *ngIf="passwordForm.get('currentPassword')?.invalid && passwordForm.get('currentPassword')?.touched" class="form-error">
                    Current password is required.
                  </div>
                </div>

                <div class="form-group">
                  <label class="form-label" for="pwd-new">New Password *</label>
                  <input
                    id="pwd-new"
                    type="password"
                    class="form-control"
                    formControlName="newPassword"
                    placeholder="Min 6 characters">
                  <div *ngIf="passwordForm.get('newPassword')?.invalid && passwordForm.get('newPassword')?.touched" class="form-error">
                    Password must be at least 6 characters.
                  </div>
                </div>

                <div class="form-group">
                  <label class="form-label" for="pwd-confirm">Confirm New Password *</label>
                  <input
                    id="pwd-confirm"
                    type="password"
                    class="form-control"
                    formControlName="confirmPassword"
                    placeholder="Re-enter new password">
                  <div *ngIf="passwordForm.hasError('passwordMismatch') && passwordForm.get('confirmPassword')?.touched" class="form-error">
                    Passwords do not match.
                  </div>
                </div>
              </div>

              <div class="form-actions-right">
                <button
                  type="submit"
                  class="btn btn-secondary"
                  [disabled]="passwordForm.invalid || isChangingPassword">
                  <span>{{ isChangingPassword ? 'Changing Password...' : 'Update Password' }}</span>
                </button>
              </div>
            </form>
          </div>
        </ng-container>

        <ng-template #guestAccountNotice>
          <div class="guest-notice-box">
            <p>You are currently not signed in. Sign in or create an account via the top navigation bar to access per-user data isolation, resume storage, and custom settings.</p>
          </div>
        </ng-template>
      </div>

      <!-- 2. ACCOUNT STATUS OVERVIEW CARD -->
      <div class="settings-card glass-panel" *ngIf="currentUser">
        <h2 class="card-title">Session &amp; Security Overview</h2>
        <p class="card-desc">Review your current authentication security details and active access token.</p>

        <div class="account-overview-grid">
          <div class="spec-card">
            <span class="spec-label">Security Protocol</span>
            <span class="spec-value">JWT Bearer (HS256)</span>
          </div>
          <div class="spec-card">
            <span class="spec-label">Password Hashing</span>
            <span class="spec-value font-mono">BCrypt (10 rounds)</span>
          </div>
          <div class="spec-card">
            <span class="spec-label">User Isolation</span>
            <span class="spec-value font-mono">user_id scoped</span>
          </div>
          <div class="spec-card">
            <span class="spec-label">Session Status</span>
            <span class="spec-value" style="color: #34d399;">Authenticated</span>
          </div>
        </div>
      </div>

      <!-- 3. HELP & SUPPORT CONTACT CARD -->
      <div class="settings-card glass-panel" id="help-support-contact-card">
        <div class="card-header">
          <div>
            <h2 class="card-title">Help &amp; Support Contact</h2>
            <p class="card-desc">Need assistance or have technical feedback about the platform? Reach out directly to the owner.</p>
          </div>
          <span class="badge badge-primary font-mono">Developer Contact</span>
        </div>

        <div class="support-contact-box" style="margin-top: 16px; padding: 20px; border-radius: 14px; background: rgba(99, 102, 241, 0.06); border: 1px solid rgba(99, 102, 241, 0.2);">
          <h3 style="margin: 0 0 14px 0; font-size: 1.2rem; font-weight: 800; color: var(--text-primary);">Chanumolu Vamsi Mohan Krishna</h3>
          <div style="display: flex; flex-wrap: wrap; gap: 24px;">
            <!-- Email -->
            <a href="mailto:vamsichanumolu72@gmail.com" class="support-contact-link" style="display: inline-flex; align-items: center; gap: 10px; color: var(--text-primary); text-decoration: none; font-size: 0.95rem; font-weight: 600;">
              <span style="display: inline-flex; align-items: center; justify-content: center; width: 36px; height: 36px; border-radius: 10px; background: rgba(99, 102, 241, 0.2); color: var(--primary-light);">
                <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
                  <path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"></path>
                  <polyline points="22,6 12,13 2,6"></polyline>
                </svg>
              </span>
              <span>vamsichanumolu72&#64;gmail.com</span>
            </a>
            <!-- Phone -->
            <a href="tel:6300565465" class="support-contact-link" style="display: inline-flex; align-items: center; gap: 10px; color: var(--text-primary); text-decoration: none; font-size: 0.95rem; font-weight: 600;">
              <span style="display: inline-flex; align-items: center; justify-content: center; width: 36px; height: 36px; border-radius: 10px; background: rgba(16, 185, 129, 0.2); color: #34d399;">
                <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
                  <path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72 12.84 12.84 0 0 0 .7 2.81 2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45 12.84 12.84 0 0 0 2.81.7A2 2 0 0 1 22 16.92z"></path>
                </svg>
              </span>
              <span>6300565465</span>
            </a>
          </div>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .settings-page {
      display: flex;
      flex-direction: column;
      gap: 24px;
    }

    .page-title {
      font-size: 2rem;
      font-weight: 800;
      margin: 0;
      background: linear-gradient(135deg, #ffffff 0%, #cbd5e1 100%);
      -webkit-background-clip: text;
      -webkit-text-fill-color: transparent;
    }

    .page-subtitle {
      font-size: 0.95rem;
      color: var(--color-text-secondary, #94a3b8);
      margin-top: 6px;
    }

    .alert-banner {
      display: flex;
      align-items: center;
      justify-content: space-between;
      padding: 12px 18px;
      border-radius: 10px;
      font-size: 0.9rem;

      &.success {
        background: rgba(16, 185, 129, 0.15);
        border: 1px solid rgba(16, 185, 129, 0.35);
        color: #34d399;
      }

      &.danger {
        background: rgba(239, 68, 68, 0.15);
        border: 1px solid rgba(239, 68, 68, 0.35);
        color: #f87171;
      }

      .btn-close {
        background: none;
        border: none;
        color: currentColor;
        cursor: pointer;
      }
    }

    .settings-card {
      padding: 28px;
      border-radius: 18px;
    }

    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      margin-bottom: 20px;
    }

    .card-title {
      font-size: 1.25rem;
      font-weight: 700;
      margin: 0 0 4px 0;
      color: #f8fafc;
    }

    .card-desc {
      font-size: 0.875rem;
      color: var(--color-text-secondary, #94a3b8);
      margin: 0;
    }

    .badge-success {
      background: rgba(16, 185, 129, 0.15);
      border: 1px solid rgba(16, 185, 129, 0.35);
      color: #34d399;
      padding: 4px 10px;
      border-radius: 9999px;
      font-size: 0.75rem;
      font-weight: 700;
    }

    .badge-warning {
      background: rgba(245, 158, 11, 0.15);
      border: 1px solid rgba(245, 158, 11, 0.35);
      color: #fbbf24;
      padding: 4px 10px;
      border-radius: 9999px;
      font-size: 0.75rem;
      font-weight: 700;
    }

    .form-grid {
      display: grid;
      grid-template-columns: repeat(2, 1fr);
      gap: 18px;
      margin-bottom: 16px;
    }

    .form-group {
      display: flex;
      flex-direction: column;
      gap: 6px;
    }

    .form-label {
      font-size: 0.825rem;
      font-weight: 600;
      color: #cbd5e1;
    }

    .form-control {
      background: rgba(255, 255, 255, 0.04);
      border: 1px solid rgba(255, 255, 255, 0.1);
      border-radius: 8px;
      padding: 10px 14px;
      color: #f8fafc;
      font-size: 0.9rem;
      outline: none;
      transition: border-color 0.2s ease;

      &:focus {
        border-color: #6366f1;
      }

      &:disabled {
        opacity: 0.6;
        cursor: not-allowed;
      }
    }

    .form-error {
      font-size: 0.75rem;
      color: #f87171;
    }

    .form-actions-right {
      display: flex;
      justify-content: flex-end;
      margin-top: 14px;
    }

    .password-change-section {
      margin-top: 32px;
      padding-top: 24px;
      border-top: 1px solid rgba(255, 255, 255, 0.08);
    }

    .section-subheading {
      font-size: 1.1rem;
      font-weight: 700;
      color: #f8fafc;
      margin: 0 0 4px 0;
    }

    .section-subdesc {
      font-size: 0.85rem;
      color: var(--color-text-secondary, #94a3b8);
      margin: 0 0 18px 0;
    }

    .account-overview-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
      gap: 14px;
      margin-top: 18px;
    }

    .spec-card {
      padding: 14px 18px;
      border-radius: 12px;
      background: rgba(255, 255, 255, 0.02);
      border: 1px solid rgba(255, 255, 255, 0.06);
      display: flex;
      flex-direction: column;
      gap: 4px;

      .spec-label {
        font-size: 0.75rem;
        color: var(--color-text-secondary, #94a3b8);
        text-transform: uppercase;
        letter-spacing: 0.05em;
      }

      .spec-value {
        font-size: 0.95rem;
        font-weight: 700;
        color: #f8fafc;
      }
    }

    .guest-notice-box {
      padding: 24px;
      text-align: center;
      color: var(--color-text-secondary, #94a3b8);
      font-size: 0.9rem;
    }

    @media (max-width: 640px) {
      .form-grid {
        grid-template-columns: 1fr;
      }
    }
  `]
})
export class SettingsComponent implements OnInit {
  public authService = inject(AuthService);
  private fb = inject(FormBuilder);
  private cdr = inject(ChangeDetectorRef);

  currentUser: UserDto | null = null;
  profileSuccessMessage: string | null = null;
  profileErrorMessage: string | null = null;
  isUpdatingProfile = false;
  isChangingPassword = false;

  profileForm: FormGroup = this.fb.group({
    fullName: ['', Validators.required],
    email: ['', [Validators.required, Validators.email]],
    mobileNumber: ['']
  });

  passwordForm: FormGroup = this.fb.group({
    currentPassword: ['', Validators.required],
    newPassword: ['', [Validators.required, Validators.minLength(6)]],
    confirmPassword: ['', Validators.required]
  }, { validators: passwordMatchValidator });

  ngOnInit(): void {
    this.authService.currentUser$.subscribe((u) => {
      this.currentUser = u;
      if (u) {
        this.profileForm.patchValue({
          fullName: u.fullName || '',
          email: u.email || '',
          mobileNumber: u.mobileNumber || ''
        });
      }
      this.cdr.markForCheck();
    });
  }

  saveProfile(): void {
    if (this.profileForm.invalid) {
      this.profileForm.markAllAsTouched();
      return;
    }

    this.isUpdatingProfile = true;
    this.clearAlerts();

    const val = this.profileForm.value;
    this.authService.updateProfile({
      fullName: val.fullName.trim(),
      email: val.email.trim(),
      mobileNumber: val.mobileNumber ? val.mobileNumber.trim() : undefined
    }).subscribe({
      next: (user) => {
        this.currentUser = user;
        this.isUpdatingProfile = false;
        this.profileSuccessMessage = 'Profile information saved successfully.';
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isUpdatingProfile = false;
        this.profileErrorMessage = 'Failed to update profile: ' + (err.error?.message || err.message);
        this.cdr.markForCheck();
      }
    });
  }

  changePassword(): void {
    if (this.passwordForm.invalid) {
      this.passwordForm.markAllAsTouched();
      return;
    }

    this.isChangingPassword = true;
    this.clearAlerts();

    const val = this.passwordForm.value;
    this.authService.changePassword({
      currentPassword: val.currentPassword,
      newPassword: val.newPassword,
      confirmPassword: val.confirmPassword
    }).subscribe({
      next: (res) => {
        this.isChangingPassword = false;
        this.profileSuccessMessage = res.message || 'Password updated successfully.';
        this.passwordForm.reset();
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isChangingPassword = false;
        this.profileErrorMessage = 'Failed to change password: ' + (err.error?.message || err.message);
        this.cdr.markForCheck();
      }
    });
  }

  private clearAlerts(): void {
    this.profileSuccessMessage = null;
    this.profileErrorMessage = null;
  }
}
