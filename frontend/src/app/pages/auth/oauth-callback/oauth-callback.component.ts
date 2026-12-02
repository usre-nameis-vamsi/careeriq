import { Component, OnInit, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';
import { formatFriendlyError } from '../../../core/utils/error-utils';

@Component({
  selector: 'app-oauth-callback',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="callback-container">
      <div class="callback-card glass-panel animate-fade-in">
        <!-- Logo Header -->
        <div class="brand-header">
          <div class="brand-icon">
            <svg viewBox="0 0 24 24" width="28" height="28" fill="none" stroke="currentColor" stroke-width="2.5">
              <path d="M12 2L2 7l10 5 10-5-10-5z"></path>
              <path d="M2 17l10 5 10-5"></path>
              <path d="M2 12l10 5 10-5"></path>
            </svg>
          </div>
          <span class="brand-name">Career<span class="brand-accent">IQ</span></span>
        </div>

        <!-- 1. Loading State -->
        <div *ngIf="status === 'loading'" class="status-content">
          <div class="spinner-wrapper">
            <div class="pulse-ring"></div>
            <div class="loading-spinner"></div>
          </div>
          <h2 class="status-title">Authenticating Securely</h2>
          <p class="status-description">
            Verifying your single-use authorization code with {{ providerName }} and establishing your session...
          </p>
          <div class="security-badge">
            <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2">
              <rect x="3" y="11" width="18" height="11" rx="2" ry="2"></rect>
              <path d="M7 11V7a5 5 0 0 1 10 0v4"></path>
            </svg>
            <span>TLS-Encrypted Backend Verification</span>
          </div>
        </div>

        <!-- 2. Success State -->
        <div *ngIf="status === 'success'" class="status-content">
          <div class="success-icon-wrapper">
            <svg viewBox="0 0 24 24" width="40" height="40" fill="none" stroke="#10b981" stroke-width="2.5">
              <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"></path>
              <polyline points="22 4 12 14.01 9 11.01"></polyline>
            </svg>
          </div>
          <h2 class="status-title success-text">Authentication Successful</h2>
          <p class="status-description">
            Welcome back! Redirecting you to your CareerIQ Executive Dashboard...
          </p>
        </div>

        <!-- 3. Error State -->
        <div *ngIf="status === 'error'" class="status-content">
          <div class="error-icon-wrapper">
            <svg viewBox="0 0 24 24" width="40" height="40" fill="none" stroke="#ef4444" stroke-width="2.5">
              <circle cx="12" cy="12" r="10"></circle>
              <line x1="12" y1="8" x2="12" y2="12"></line>
              <line x1="12" y1="16" x2="12.01" y2="16"></line>
            </svg>
          </div>
          <h2 class="status-title error-text">Authentication Failed</h2>
          <p class="status-description error-desc">
            {{ errorMessage }}
          </p>
          <div class="action-buttons">
            <button type="button" class="btn-primary" (click)="retryOrLogin()" id="btn-callback-retry">
              <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4"></path>
                <polyline points="10 17 15 12 10 7"></polyline>
                <line x1="15" y1="12" x2="3" y2="12"></line>
              </svg>
              <span>Return to Sign In</span>
            </button>
            <a routerLink="/" class="btn-secondary" id="btn-callback-home">
              <span>Go to Home</span>
            </a>
          </div>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .callback-container {
      min-height: 80vh;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 40px 20px;
      position: relative;
    }

    .callback-card {
      max-width: 480px;
      width: 100%;
      background: rgba(18, 19, 30, 0.85);
      border: 1px solid rgba(255, 255, 255, 0.08);
      border-radius: 16px;
      padding: 36px 32px;
      box-shadow: 0 20px 40px rgba(0, 0, 0, 0.4), 0 0 60px rgba(124, 58, 237, 0.08);
      backdrop-filter: blur(16px);
      text-align: center;
    }

    .brand-header {
      display: inline-flex;
      align-items: center;
      gap: 10px;
      margin-bottom: 28px;
    }

    .brand-icon {
      width: 42px;
      height: 42px;
      border-radius: 10px;
      background: linear-gradient(135deg, #7c3aed 0%, #6366f1 100%);
      color: #ffffff;
      display: flex;
      align-items: center;
      justify-content: center;
      box-shadow: 0 4px 14px rgba(124, 58, 237, 0.4);
    }

    .brand-name {
      font-size: 1.5rem;
      font-weight: 700;
      letter-spacing: -0.02em;
      color: #ffffff;
    }

    .brand-accent {
      color: #a78bfa;
    }

    .status-content {
      display: flex;
      flex-direction: column;
      align-items: center;
    }

    .spinner-wrapper {
      position: relative;
      width: 72px;
      height: 72px;
      margin: 12px 0 24px;
      display: flex;
      align-items: center;
      justify-content: center;
    }

    .pulse-ring {
      position: absolute;
      width: 100%;
      height: 100%;
      border-radius: 50%;
      background: rgba(124, 58, 237, 0.15);
      animation: pulse 2s cubic-bezier(0.4, 0, 0.6, 1) infinite;
    }

    .loading-spinner {
      width: 48px;
      height: 48px;
      border: 3px solid rgba(255, 255, 255, 0.1);
      border-top-color: #8b5cf6;
      border-right-color: #6366f1;
      border-radius: 50%;
      animation: spin 0.8s linear infinite;
    }

    .success-icon-wrapper, .error-icon-wrapper {
      width: 64px;
      height: 64px;
      border-radius: 50%;
      display: flex;
      align-items: center;
      justify-content: center;
      margin-bottom: 20px;
    }

    .success-icon-wrapper {
      background: rgba(16, 185, 129, 0.1);
      border: 1px solid rgba(16, 185, 129, 0.2);
    }

    .error-icon-wrapper {
      background: rgba(239, 68, 68, 0.1);
      border: 1px solid rgba(239, 68, 68, 0.2);
    }

    .status-title {
      font-size: 1.35rem;
      font-weight: 600;
      color: #f3f4f6;
      margin: 0 0 10px;
    }

    .status-title.success-text {
      color: #34d399;
    }

    .status-title.error-text {
      color: #f87171;
    }

    .status-description {
      font-size: 0.925rem;
      color: #9ca3af;
      line-height: 1.5;
      margin: 0 0 24px;
      max-width: 380px;
    }

    .status-description.error-desc {
      color: #d1d5db;
      background: rgba(239, 68, 68, 0.08);
      border: 1px solid rgba(239, 68, 68, 0.15);
      border-radius: 8px;
      padding: 12px 16px;
      word-break: break-word;
    }

    .security-badge {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      background: rgba(255, 255, 255, 0.04);
      border: 1px solid rgba(255, 255, 255, 0.08);
      border-radius: 20px;
      padding: 6px 14px;
      font-size: 0.775rem;
      color: #a78bfa;
    }

    .action-buttons {
      display: flex;
      flex-direction: column;
      gap: 10px;
      width: 100%;
      margin-top: 8px;
    }

    .btn-primary {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      gap: 8px;
      background: linear-gradient(135deg, #7c3aed 0%, #6366f1 100%);
      color: #ffffff;
      border: none;
      border-radius: 8px;
      padding: 12px 20px;
      font-size: 0.95rem;
      font-weight: 600;
      cursor: pointer;
      transition: all 0.2s ease;
      text-decoration: none;
      box-shadow: 0 4px 12px rgba(124, 58, 237, 0.3);
    }

    .btn-primary:hover {
      transform: translateY(-1px);
      box-shadow: 0 6px 18px rgba(124, 58, 237, 0.45);
    }

    .btn-secondary {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      background: transparent;
      color: #9ca3af;
      border: 1px solid rgba(255, 255, 255, 0.1);
      border-radius: 8px;
      padding: 10px 18px;
      font-size: 0.9rem;
      text-decoration: none;
      transition: all 0.2s ease;
    }

    .btn-secondary:hover {
      color: #ffffff;
      background: rgba(255, 255, 255, 0.05);
      border-color: rgba(255, 255, 255, 0.2);
    }

    @keyframes spin {
      to { transform: rotate(360deg); }
    }

    @keyframes pulse {
      0%, 100% { transform: scale(1); opacity: 0.6; }
      50% { transform: scale(1.15); opacity: 0.1; }
    }
  `]
})
export class OAuthCallbackComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private authService = inject(AuthService);
  private cdr = inject(ChangeDetectorRef);

  status: 'loading' | 'success' | 'error' = 'loading';
  errorMessage = '';
  providerName = 'OAuth Provider';

  ngOnInit(): void {
    const params = this.route.snapshot.queryParamMap;
    const error = params.get('error') || params.get('error_description') || params.get('oauthError');
    const code = params.get('code');
    const state = params.get('state');
    const providerParam = params.get('provider');

    let storedProvider: string | null = null;
    try {
      storedProvider = sessionStorage.getItem('careeriq_oauth_provider');
    } catch {
      // Ignore
    }

    const provider = providerParam || storedProvider || 'google';
    this.providerName = provider.toLowerCase() === 'github' ? 'GitHub' : 'Google';

    if (error) {
      this.status = 'error';
      this.errorMessage = decodeURIComponent(error);
      this.cdr.markForCheck();
      return;
    }

    if (!code || !state) {
      this.status = 'error';
      this.errorMessage = 'Missing authorization code or state parameter. Authentication could not be completed.';
      this.cdr.markForCheck();
      return;
    }

    this.status = 'loading';
    this.cdr.markForCheck();

    this.authService.exchangeOAuthCode(provider, {
      code,
      state,
      provider
    }).subscribe({
      next: () => {
        try {
          sessionStorage.removeItem('careeriq_oauth_provider');
        } catch {
          // Ignore
        }
        this.status = 'success';
        this.cdr.markForCheck();

        setTimeout(() => {
          this.router.navigateByUrl('/dashboard');
        }, 600);
      },
      error: (err) => {
        try {
          sessionStorage.removeItem('careeriq_oauth_provider');
        } catch {
          // Ignore
        }
        this.status = 'error';
        this.errorMessage = formatFriendlyError(err, 'OAuth verification failed. Please try again.');
        this.cdr.markForCheck();
      }
    });
  }

  retryOrLogin(): void {
    this.router.navigate(['/']).then(() => {
      this.authService.openLoginModal();
    });
  }
}
