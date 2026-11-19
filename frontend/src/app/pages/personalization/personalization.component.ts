import { Component, OnInit, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../core/services/auth.service';
import { ThemeService, ThemeMode, AccentColor, FontSize } from '../../core/services/theme.service';
import { UserPreferences } from '../../core/models/auth.model';
import { LoadingStateComponent } from '../../shared/components/loading-state/loading-state.component';

@Component({
  selector: 'app-personalization',
  standalone: true,
  imports: [CommonModule, FormsModule, LoadingStateComponent],
  template: `
    <div class="personalization-page animate-fade-in" id="personalization-page-root">
      <!-- Page Header -->
      <header class="page-header">
        <div>
          <h1 class="page-title">Personalization &amp; Workspace Themes</h1>
          <p class="page-subtitle">Customize your visual interface, accent accents, font scaling, and accessibility preferences.</p>
        </div>
      </header>

      <!-- Feedback Alerts -->
      <div *ngIf="successMessage" class="alert-banner success animate-fade-in">
        <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"></path>
          <polyline points="22 4 12 14.01 9 11.01"></polyline>
        </svg>
        <span>{{ successMessage }}</span>
        <button class="btn-close" (click)="successMessage = null">✕</button>
      </div>

      <div *ngIf="errorMessage" class="alert-banner danger animate-fade-in">
        <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
          <circle cx="12" cy="12" r="10"></circle>
          <line x1="12" y1="8" x2="12" y2="12"></line>
          <line x1="12" y1="16" x2="12.01" y2="16"></line>
        </svg>
        <span>{{ errorMessage }}</span>
        <button class="btn-close" (click)="errorMessage = null">✕</button>
      </div>

      <app-loading-state *ngIf="isLoading" message="Loading your preferences from PostgreSQL..."></app-loading-state>

      <div *ngIf="!isLoading" class="personalization-layout">
        <!-- 1. Theme Mode Selection Card -->
        <section class="pref-card glass-panel">
          <div class="card-header">
            <div>
              <h2 class="card-title">Color Theme</h2>
              <p class="card-desc">Select your preferred color scheme for optimal day and night focus.</p>
            </div>
            <span class="badge badge-active font-mono">{{ selectedTheme }} Mode</span>
          </div>

          <div class="themes-grid">
            <!-- Dark Theme (Default) -->
            <button
              type="button"
              class="theme-card"
              [class.active]="selectedTheme === 'dark'"
              (click)="onSelectTheme('dark')">
              <div class="theme-preview dark-preview">
                <div class="preview-header"></div>
                <div class="preview-sidebar"></div>
                <div class="preview-content">
                  <div class="preview-box"></div>
                </div>
              </div>
              <div class="theme-label-row">
                <span class="theme-name">Dark Mode</span>
                <span class="default-tag">Default</span>
              </div>
              <span class="theme-desc">Signature CareerIQ high-contrast dark space</span>
            </button>

            <!-- Light Theme -->
            <button
              type="button"
              class="theme-card"
              [class.active]="selectedTheme === 'light'"
              (click)="onSelectTheme('light')">
              <div class="theme-preview light-preview">
                <div class="preview-header"></div>
                <div class="preview-sidebar"></div>
                <div class="preview-content">
                  <div class="preview-box"></div>
                </div>
              </div>
              <div class="theme-label-row">
                <span class="theme-name">Light Mode</span>
              </div>
              <span class="theme-desc">Clean bright aesthetic with crisp text</span>
            </button>

            <!-- System Theme -->
            <button
              type="button"
              class="theme-card"
              [class.active]="selectedTheme === 'system'"
              (click)="onSelectTheme('system')">
              <div class="theme-preview system-preview">
                <div class="preview-header"></div>
                <div class="preview-sidebar"></div>
                <div class="preview-content">
                  <div class="preview-box"></div>
                </div>
              </div>
              <div class="theme-label-row">
                <span class="theme-name">System Match</span>
              </div>
              <span class="theme-desc">Automatically synchronizes with your OS appearance</span>
            </button>
          </div>
        </section>

        <!-- 2. Accent Color Selection -->
        <section class="pref-card glass-panel">
          <div class="card-header">
            <div>
              <h2 class="card-title">Brand &amp; Accent Highlights</h2>
              <p class="card-desc">Choose the primary visual accent color for buttons, tags, and progress indicators.</p>
            </div>
          </div>

          <div class="accents-grid">
            <button
              *ngFor="let acc of accentOptions"
              type="button"
              class="accent-pill"
              [class.active]="selectedAccent === acc.key"
              (click)="onSelectAccent(acc.key)">
              <span class="accent-color-circle" [style.background]="acc.color"></span>
              <span class="accent-name">{{ acc.name }}</span>
            </button>
          </div>
        </section>

        <!-- 3. Typography & Layout -->
        <section class="pref-card glass-panel">
          <div class="card-header">
            <div>
              <h2 class="card-title">Typography &amp; Layout Scaling</h2>
              <p class="card-desc">Adjust UI density, text sizing, and motion settings.</p>
            </div>
          </div>

          <div class="settings-list">
            <!-- Font Sizing -->
            <div class="setting-row">
              <div>
                <span class="setting-title">Interface Font Scaling</span>
                <p class="setting-hint">Adjust reading comfort across analysis reports and interview curricula.</p>
              </div>

              <div class="font-size-toggle">
                <button
                  *ngFor="let fs of fontSizeOptions"
                  type="button"
                  class="size-btn"
                  [class.active]="selectedFontSize === fs.key"
                  (click)="onSelectFontSize(fs.key)">
                  {{ fs.label }}
                </button>
              </div>
            </div>

            <!-- Compact Sidebar Toggle -->
            <div class="setting-row">
              <div>
                <span class="setting-title">Compact Sidebar</span>
                <p class="setting-hint">Maximize workspace canvas by collapsing navigation labels into an icon-first bar.</p>
              </div>

              <label class="switch-toggle">
                <input type="checkbox" [ngModel]="sidebarCollapsed" (ngModelChange)="onSidebarToggle($event)">
                <span class="slider round"></span>
              </label>
            </div>

            <!-- Reduced Motion -->
            <div class="setting-row">
              <div>
                <span class="setting-title">Reduce Interface Animations</span>
                <p class="setting-hint">Minimize decorative transitions and slide-in motion effects for sensitivity.</p>
              </div>

              <label class="switch-toggle">
                <input type="checkbox" [ngModel]="reducedMotion" (ngModelChange)="onReducedMotionToggle($event)">
                <span class="slider round"></span>
              </label>
            </div>
          </div>
        </section>

        <!-- Save Button Footer -->
        <div class="save-bar glass-panel">
          <div class="save-bar-info">
            <span class="save-state-text">Changes preview instantly in this session. Save to persist across logins.</span>
          </div>

          <div class="save-actions">
            <button type="button" class="btn btn-secondary" (click)="resetDefaults()">
              Reset Defaults
            </button>
            <button type="button" class="btn btn-primary" (click)="savePreferences()" [disabled]="isSaving">
              <span *ngIf="!isSaving">Save Personalization Settings</span>
              <span *ngIf="isSaving">Saving to Database...</span>
            </button>
          </div>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .personalization-page {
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
      gap: 12px;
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
        margin-left: auto;
        background: none;
        border: none;
        color: currentColor;
        cursor: pointer;
      }
    }

    .personalization-layout {
      display: flex;
      flex-direction: column;
      gap: 24px;
    }

    .pref-card {
      padding: 24px 28px;
      border-radius: 18px;
    }

    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      margin-bottom: 20px;
      gap: 12px;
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

    .badge-active {
      padding: 4px 12px;
      border-radius: 9999px;
      background: rgba(99, 102, 241, 0.15);
      border: 1px solid rgba(99, 102, 241, 0.35);
      color: #a5b4fc;
      font-size: 0.8rem;
      font-weight: 700;
      text-transform: capitalize;
    }

    /* Themes Grid */
    .themes-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
      gap: 18px;
    }

    .theme-card {
      display: flex;
      flex-direction: column;
      padding: 16px;
      border-radius: 14px;
      background: rgba(255, 255, 255, 0.02);
      border: 2px solid rgba(255, 255, 255, 0.08);
      cursor: pointer;
      text-align: left;
      transition: all 0.2s ease;

      &:hover {
        background: rgba(255, 255, 255, 0.05);
        border-color: rgba(99, 102, 241, 0.4);
      }

      &.active {
        background: rgba(99, 102, 241, 0.08);
        border-color: #6366f1;
        box-shadow: 0 0 0 1px #6366f1, 0 8px 20px -4px rgba(99, 102, 241, 0.3);
      }
    }

    .theme-preview {
      height: 110px;
      border-radius: 10px;
      margin-bottom: 14px;
      display: flex;
      position: relative;
      overflow: hidden;
      border: 1px solid rgba(255, 255, 255, 0.1);

      .preview-header {
        position: absolute;
        top: 0;
        left: 0;
        right: 0;
        height: 18px;
      }

      .preview-sidebar {
        width: 32px;
        position: absolute;
        top: 18px;
        bottom: 0;
        left: 0;
      }

      .preview-content {
        position: absolute;
        top: 18px;
        left: 32px;
        right: 0;
        bottom: 0;
        padding: 8px;
        display: flex;
        align-items: center;
        justify-content: center;
      }

      .preview-box {
        width: 70%;
        height: 60%;
        border-radius: 6px;
      }

      &.dark-preview {
        background: #090d16;
        .preview-header { background: #0f172a; }
        .preview-sidebar { background: #0b1120; }
        .preview-box { background: rgba(99, 102, 241, 0.25); border: 1px solid rgba(99, 102, 241, 0.4); }
      }

      &.light-preview {
        background: #f8fafc;
        .preview-header { background: #ffffff; border-bottom: 1px solid #e2e8f0; }
        .preview-sidebar { background: #f1f5f9; }
        .preview-box { background: #e0e7ff; border: 1px solid #6366f1; }
      }

      &.system-preview {
        background: linear-gradient(135deg, #090d16 50%, #f8fafc 50%);
        .preview-header { background: rgba(255, 255, 255, 0.2); }
        .preview-box { background: rgba(99, 102, 241, 0.35); }
      }
    }

    .theme-label-row {
      display: flex;
      align-items: center;
      gap: 8px;
      margin-bottom: 4px;
    }

    .theme-name {
      font-size: 1rem;
      font-weight: 700;
      color: #f8fafc;
    }

    .default-tag {
      font-size: 0.7rem;
      padding: 1px 6px;
      background: rgba(99, 102, 241, 0.2);
      border-radius: 4px;
      color: #a5b4fc;
      font-weight: 600;
    }

    .theme-desc {
      font-size: 0.8rem;
      color: var(--color-text-secondary, #94a3b8);
      line-height: 1.4;
    }

    /* Accents Grid */
    .accents-grid {
      display: flex;
      flex-wrap: wrap;
      gap: 12px;
    }

    .accent-pill {
      display: inline-flex;
      align-items: center;
      gap: 10px;
      padding: 10px 18px;
      border-radius: 9999px;
      background: rgba(255, 255, 255, 0.03);
      border: 1px solid rgba(255, 255, 255, 0.08);
      color: #e2e8f0;
      font-size: 0.875rem;
      font-weight: 600;
      cursor: pointer;
      transition: all 0.2s ease;

      &:hover {
        background: rgba(255, 255, 255, 0.07);
      }

      &.active {
        background: rgba(255, 255, 255, 0.1);
        border-color: #f8fafc;
        box-shadow: 0 0 10px rgba(255, 255, 255, 0.15);
      }
    }

    .accent-color-circle {
      width: 14px;
      height: 14px;
      border-radius: 50%;
    }

    /* Settings List */
    .settings-list {
      display: flex;
      flex-direction: column;
      gap: 20px;
    }

    .setting-row {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 12px 0;
      border-bottom: 1px solid rgba(255, 255, 255, 0.05);

      &:last-child {
        border-bottom: none;
      }
    }

    .setting-title {
      font-size: 0.95rem;
      font-weight: 600;
      color: #f8fafc;
      display: block;
      margin-bottom: 2px;
    }

    .setting-hint {
      font-size: 0.8rem;
      color: var(--color-text-secondary, #94a3b8);
      margin: 0;
    }

    .font-size-toggle {
      display: flex;
      gap: 4px;
      background: rgba(255, 255, 255, 0.04);
      padding: 3px;
      border-radius: 8px;
    }

    .size-btn {
      padding: 6px 14px;
      border-radius: 6px;
      background: transparent;
      border: none;
      color: #94a3b8;
      font-size: 0.8rem;
      font-weight: 600;
      cursor: pointer;

      &:hover {
        color: #ffffff;
      }

      &.active {
        background: #6366f1;
        color: #ffffff;
      }
    }

    /* Switch Toggle */
    .switch-toggle {
      position: relative;
      display: inline-block;
      width: 44px;
      height: 24px;

      input {
        opacity: 0;
        width: 0;
        height: 0;
      }
    }

    .slider {
      position: absolute;
      cursor: pointer;
      inset: 0;
      background-color: rgba(255, 255, 255, 0.15);
      transition: 0.3s;
      border-radius: 24px;

      &::before {
        position: absolute;
        content: "";
        height: 18px;
        width: 18px;
        left: 3px;
        bottom: 3px;
        background-color: white;
        transition: 0.3s;
        border-radius: 50%;
      }
    }

    input:checked + .slider {
      background-color: #6366f1;
    }

    input:checked + .slider:before {
      transform: translateX(20px);
    }

    /* Save Bar */
    .save-bar {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 18px 24px;
      border-radius: 14px;
      flex-wrap: wrap;
      gap: 16px;
    }

    .save-state-text {
      font-size: 0.85rem;
      color: var(--color-text-secondary, #94a3b8);
    }

    .save-actions {
      display: flex;
      gap: 12px;
    }
  `]
})
export class PersonalizationComponent implements OnInit {
  private authService = inject(AuthService);
  public themeService = inject(ThemeService);
  private cdr = inject(ChangeDetectorRef);

  isLoading = false;
  isSaving = false;
  successMessage: string | null = null;
  errorMessage: string | null = null;

  selectedTheme: string = 'dark';
  selectedAccent: string = 'indigo';
  selectedFontSize: string = 'medium';
  sidebarCollapsed: boolean = false;
  reducedMotion: boolean = false;

  accentOptions = [
    { key: 'indigo', name: 'Indigo Aura', color: '#6366f1' },
    { key: 'emerald', name: 'Emerald Focus', color: '#10b981' },
    { key: 'violet', name: 'Royal Violet', color: '#8b5cf6' },
    { key: 'cyan', name: 'Cyan Velocity', color: '#06b6d4' },
    { key: 'rose', name: 'Rose Radiance', color: '#f43f5e' }
  ];

  fontSizeOptions = [
    { key: 'small', label: 'Small (90%)' },
    { key: 'medium', label: 'Medium (100%)' },
    { key: 'large', label: 'Large (110%)' }
  ];

  ngOnInit(): void {
    this.selectedTheme = this.themeService.currentTheme;
    this.selectedAccent = this.themeService.currentAccent;
    this.selectedFontSize = this.themeService.currentFontSize;
    this.sidebarCollapsed = this.themeService.isSidebarCollapsed;
    this.reducedMotion = this.themeService.isReducedMotion;

    // Listen to themeService changes
    this.themeService.theme$.subscribe((t) => {
      this.selectedTheme = t;
      this.cdr.markForCheck();
    });
    this.themeService.accent$.subscribe((a) => {
      this.selectedAccent = a;
      this.cdr.markForCheck();
    });
    this.themeService.sidebarCollapsed$.subscribe((sc) => {
      this.sidebarCollapsed = sc;
      this.cdr.markForCheck();
    });
    this.themeService.reducedMotion$.subscribe((rm) => {
      this.reducedMotion = rm;
      this.cdr.markForCheck();
    });
  }

  onSelectTheme(theme: string): void {
    this.selectedTheme = theme;
    this.themeService.setTheme(theme as ThemeMode, true);
    this.cdr.markForCheck();
  }

  onSelectAccent(accent: string): void {
    this.selectedAccent = accent;
    this.themeService.setAccent(accent as AccentColor, true);
    this.cdr.markForCheck();
  }

  onSelectFontSize(size: string): void {
    this.selectedFontSize = size;
    this.themeService.setFontSize(size as FontSize, true);
    this.cdr.markForCheck();
  }

  onSidebarToggle(collapsed: boolean): void {
    this.sidebarCollapsed = collapsed;
    this.themeService.setSidebarCollapsed(collapsed, true);
    this.cdr.markForCheck();
  }

  onReducedMotionToggle(reduced: boolean): void {
    this.reducedMotion = reduced;
    this.themeService.setReducedMotion(reduced, true);
    this.cdr.markForCheck();
  }

  resetDefaults(): void {
    this.selectedTheme = 'dark';
    this.selectedAccent = 'indigo';
    this.selectedFontSize = 'medium';
    this.sidebarCollapsed = false;
    this.reducedMotion = false;

    this.themeService.setTheme('dark', true);
    this.themeService.setAccent('indigo', true);
    this.themeService.setFontSize('medium', true);
    this.themeService.setSidebarCollapsed(false, true);
    this.themeService.setReducedMotion(false, true);

    this.showSuccess('Reset to system defaults. Click Save to persist.');
    this.cdr.markForCheck();
  }

  savePreferences(): void {
    this.isSaving = true;
    this.clearAlerts();

    this.themeService.savePreferencesToBackend().subscribe({
      next: () => {
        this.isSaving = false;
        this.showSuccess('Personalization preferences saved to database successfully.');
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isSaving = false;
        this.showError('Failed to save preferences: ' + (err.error?.message || err.message));
        this.cdr.markForCheck();
      }
    });
  }

  private showSuccess(msg: string): void {
    this.successMessage = msg;
    this.errorMessage = null;
    this.cdr.markForCheck();
    setTimeout(() => {
      this.successMessage = null;
      this.cdr.markForCheck();
    }, 4000);
  }

  private showError(msg: string): void {
    this.errorMessage = msg;
    this.successMessage = null;
    this.cdr.markForCheck();
  }

  private clearAlerts(): void {
    this.successMessage = null;
    this.errorMessage = null;
  }
}
