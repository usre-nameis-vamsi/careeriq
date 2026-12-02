import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router } from '@angular/router';
import { ApiService } from '../../core/services/api.service';
import { AuthService } from '../../core/services/auth.service';

@Component({
  selector: 'app-landing',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="landing-page animate-fade-in" id="landing-page-root">
      <!-- Hero Section -->
      <section class="hero-section">
        <div class="hero-badge badge badge-primary">
          <span class="status-dot up"></span>
          <span>Next-Gen AI Career Engineering Platform</span>
        </div>

        <h1 class="hero-title">
          Your Career. <span class="gradient-text">Your Intelligence.</span> Your Next Opportunity.
        </h1>

        <p class="hero-subtitle">
          CareerIQ is an AI-powered precision career intelligence platform built for modern tech professionals. Benchmark your qualifications, optimize resumes with deterministic ATS parsing, curate target opportunities, manage your full application pipeline, and master high-stakes technical interviews.
        </p>

        <div class="hero-cta-group">
          <button (click)="navigateToRoute('/dashboard')" class="btn btn-primary btn-lg" id="hero-launch-careeriq-btn">
            <span>Launch CareerIQ</span>
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
              <line x1="5" y1="12" x2="19" y2="12"></line>
              <polyline points="12 5 19 12 12 19"></polyline>
            </svg>
          </button>
          <button (click)="navigateToRoute('/resumes')" class="btn btn-secondary btn-lg" id="hero-resumes-btn">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
              <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
              <polyline points="14 2 14 8 20 8"></polyline>
            </svg>
            <span>Resume Intelligence</span>
          </button>
        </div>

        <!-- Live Architecture Indicator -->
        <div class="live-status-card glass-panel" *ngIf="apiService.connectionState$ | async as state">
          <div class="status-header">
            <div class="status-left">
              <span class="status-dot" [ngClass]="state.status === 'CONNECTED' ? 'up' : ((state.status === 'CONNECTING' || state.status === 'WAKING_UP') ? 'checking' : 'down')"></span>
              <span class="status-label">Spring Boot REST API</span>
            </div>
            <span class="status-value badge" [ngClass]="state.status === 'CONNECTED' ? 'badge-success' : ((state.status === 'CONNECTING' || state.status === 'WAKING_UP') ? 'badge-warning' : 'badge-danger')">
              {{ state.statusLabel || (state.status === 'CONNECTING' ? 'Connecting' : (state.status === 'WAKING_UP' ? 'Waking up backend' : state.status)) }}
            </span>
          </div>

          <div *ngIf="state.status === 'WAKING_UP'" class="status-waking-notice">
            <p>{{ state.statusDetail || 'Waking up backend server from sleep. This may take up to 1–2 minutes...' }}</p>
          </div>

          <div *ngIf="state.status === 'DISCONNECTED'" class="status-offline-alert">
            <p>{{ state.errorMessage }}</p>
            <button type="button" class="btn btn-outline-primary btn-sm" (click)="retryApiCheck()" id="btn-retry-connection">Retry Connection</button>
          </div>
        </div>
      </section>

      <!-- Feature Capabilities Section -->
      <section class="features-section">
        <div class="section-header">
          <h2 class="section-title">Engineered For High-Impact Job Search</h2>
          <p class="section-desc">An end-to-end intelligence suite designed to position your technical experience for maximum recruiter shortlist rates.</p>
        </div>

        <div class="features-grid">
          <div class="feature-card glass-panel" *ngFor="let feat of features">
            <div class="feature-icon-box" [ngSwitch]="feat.icon">
              <!-- Resume Intelligence -->
              <svg *ngSwitchCase="'resume'" viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
                <polyline points="14 2 14 8 20 8"></polyline>
                <line x1="16" y1="13" x2="8" y2="13"></line>
                <line x1="16" y1="17" x2="8" y2="17"></line>
              </svg>
              <!-- AI Match Analysis -->
              <svg *ngSwitchCase="'match'" viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="2">
                <polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"></polygon>
              </svg>
              <!-- Job Tracking -->
              <svg *ngSwitchCase="'jobs'" viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="2">
                <rect x="2" y="7" width="20" height="14" rx="2" ry="2"></rect><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"></path>
              </svg>
              <!-- Application Pipeline -->
              <svg *ngSwitchCase="'pipeline'" viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"></path>
                <polyline points="22 4 12 14.01 9 11.01"></polyline>
              </svg>
              <!-- Interview Prep -->
              <svg *ngSwitchCase="'interview'" viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"></path>
              </svg>
            </div>
            <h3 class="feature-heading">{{ feat.title }}</h3>
            <p class="feature-text">{{ feat.description }}</p>
            <a href="javascript:void(0)" (click)="navigateToRoute(feat.link)" class="feature-link">
              <span>Launch Module</span>
              <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2">
                <polyline points="9 18 15 12 9 6"></polyline>
              </svg>
            </a>
          </div>
        </div>
      </section>

      <!-- Architecture Stack Banner -->
      <section class="stack-section glass-panel">
        <h3 class="stack-title">Production Full-Stack Architecture</h3>
        <p class="stack-desc">Engineered with enterprise-grade standards, resilient data validation, and modern reactive patterns.</p>
        <div class="stack-tags">
          <span class="stack-tag">Java 21 LTS</span>
          <span class="stack-tag">Spring Boot 3.3.5</span>
          <span class="stack-tag">Spring Data JPA</span>
          <span class="stack-tag">Hibernate ddl-auto=validate</span>
          <span class="stack-tag">PostgreSQL 16</span>
          <span class="stack-tag">Flyway Database Migrations</span>
          <span class="stack-tag">Apache PDFBox & POI</span>
          <span class="stack-tag">Angular 21 + TypeScript</span>
          <span class="stack-tag">Zoneless Change Detection</span>
          <span class="stack-tag">Reactive Forms</span>
        </div>
      </section>

      <!-- Final Call To Action -->
      <section class="final-cta-section glass-panel">
        <div class="cta-content">
          <h2 class="cta-title">Ready to Elevate Your Tech Career?</h2>
          <p class="cta-text">Access your executive dashboard now to manage resumes, benchmark job descriptions, and streamline interview preparation.</p>
        </div>
        <button (click)="navigateToRoute('/dashboard')" class="btn btn-primary btn-lg" id="bottom-launch-careeriq-btn">
          <span>Launch CareerIQ Dashboard</span>
          <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
            <line x1="5" y1="12" x2="19" y2="12"></line>
            <polyline points="12 5 19 12 12 19"></polyline>
          </svg>
        </button>
      </section>
    </div>
  `,
  styles: [`
    .landing-page {
      max-width: 1200px;
      margin: 0 auto;
      padding: 40px 24px 80px;
    }

    .hero-section {
      display: flex;
      flex-direction: column;
      align-items: center;
      text-align: center;
      padding: 40px 0 40px;
    }

    .hero-badge {
      margin-bottom: 24px;
      padding: 6px 16px;
      font-size: 0.85rem;
    }

    .hero-title {
      font-size: 3.2rem;
      font-weight: 800;
      line-height: 1.18;
      letter-spacing: -0.03em;
      max-width: 920px;
      margin-bottom: 20px;
    }

    .gradient-text {
      background: var(--primary-gradient);
      -webkit-background-clip: text;
      -webkit-text-fill-color: transparent;
    }

    .hero-subtitle {
      font-size: 1.125rem;
      color: var(--text-secondary);
      max-width: 720px;
      margin-bottom: 36px;
      line-height: 1.7;
    }

    .hero-cta-group {
      display: flex;
      gap: 16px;
      flex-wrap: wrap;
      justify-content: center;
      margin-bottom: 48px;
    }

    .live-status-card {
      width: 100%;
      max-width: 520px;
      padding: 16px 20px;
      border-radius: var(--radius-xl);
      text-align: left;
    }

    .status-header {
      display: flex;
      align-items: center;
      justify-content: space-between;
      margin: 0;
      padding: 0;
    }

    .status-left {
      display: flex;
      align-items: center;
      gap: 12px;
    }

    .status-label {
      font-weight: 700;
      font-size: 0.95rem;
      letter-spacing: -0.01em;
    }

    .status-waking-notice {
      margin-top: 14px;
      padding: 10px 14px;
      border-radius: var(--radius-md);
      background: rgba(245, 158, 11, 0.1);
      border: 1px solid rgba(245, 158, 11, 0.25);
    }

    .status-waking-notice p {
      font-size: 0.85rem;
      color: #fbbf24;
      margin: 0;
    }

    .status-offline-alert {
      margin-top: 16px;
      padding: 12px 16px;
      border-radius: var(--radius-md);
      background: rgba(244, 63, 94, 0.1);
      border: 1px solid rgba(244, 63, 94, 0.25);
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 16px;
      flex-wrap: wrap;
    }

    .status-offline-alert p {
      font-size: 0.85rem;
      color: #fb7185;
      margin: 0;
      flex: 1 1 240px;
    }

    .features-section {
      padding: 60px 0 40px;
    }

    .section-header {
      text-align: center;
      margin-bottom: 48px;
    }

    .section-title {
      font-size: 2.2rem;
      font-weight: 800;
      letter-spacing: -0.02em;
      margin-bottom: 12px;
    }

    .section-desc {
      font-size: 1.05rem;
      color: var(--text-secondary);
      max-width: 620px;
      margin: 0 auto;
    }

    .features-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));
      gap: 24px;
    }

    .feature-card {
      padding: 32px 24px;
      display: flex;
      flex-direction: column;
      border-radius: var(--radius-xl);
    }

    .feature-card:hover {
      transform: translateY(-4px);
    }

    .feature-icon-box {
      width: 52px;
      height: 52px;
      border-radius: var(--radius-lg);
      background: rgba(99, 102, 241, 0.12);
      border: 1px solid rgba(99, 102, 241, 0.25);
      display: flex;
      align-items: center;
      justify-content: center;
      color: var(--primary-light);
      margin-bottom: 20px;
    }

    .feature-heading {
      font-size: 1.25rem;
      font-weight: 700;
      margin-bottom: 10px;
    }

    .feature-text {
      font-size: 0.925rem;
      color: var(--text-secondary);
      line-height: 1.6;
      margin-bottom: 24px;
      flex: 1;
    }

    .feature-link {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      color: var(--primary-light);
      text-decoration: none;
      font-weight: 600;
      font-size: 0.875rem;
      transition: gap var(--transition-fast);
    }

    .feature-link:hover {
      gap: 10px;
      color: #ffffff;
    }

    .stack-section {
      text-align: center;
      padding: 40px 24px;
      border-radius: var(--radius-xl);
      margin-top: 40px;
    }

    .stack-title {
      font-size: 1.15rem;
      font-weight: 700;
      color: var(--text-primary);
      margin-bottom: 8px;
      text-transform: uppercase;
      letter-spacing: 0.06em;
    }

    .stack-desc {
      font-size: 0.925rem;
      color: var(--text-secondary);
      margin-bottom: 20px;
    }

    .stack-tags {
      display: flex;
      flex-wrap: wrap;
      gap: 10px;
      justify-content: center;
    }

    .stack-tag {
      padding: 6px 14px;
      border-radius: var(--radius-pill);
      background: rgba(255, 255, 255, 0.05);
      border: 1px solid var(--border-medium);
      font-size: 0.825rem;
      font-family: var(--font-mono);
      color: var(--text-primary);
    }

    .final-cta-section {
      margin-top: 48px;
      padding: 48px 36px;
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 28px;
      flex-wrap: wrap;
      border-radius: var(--radius-xl);
      background: linear-gradient(135deg, rgba(99, 102, 241, 0.12) 0%, rgba(139, 92, 246, 0.08) 50%, rgba(6, 182, 212, 0.1) 100%);
    }

    .cta-title {
      font-size: 1.85rem;
      font-weight: 800;
      letter-spacing: -0.02em;
      margin-bottom: 8px;
    }

    .cta-text {
      font-size: 0.975rem;
      color: var(--text-secondary);
      max-width: 600px;
    }

    @media (max-width: 768px) {
      .hero-title {
        font-size: 2.2rem;
      }
      .hero-subtitle {
        font-size: 1rem;
      }
      .final-cta-section {
        flex-direction: column;
        text-align: center;
      }
    }
  `]
})
export class LandingPageComponent {
  public apiService = inject(ApiService);
  public authService = inject(AuthService);
  private router = inject(Router);

  public navigateToRoute(targetUrl: string): void {
    if (this.authService.isAuthenticated()) {
      this.router.navigateByUrl(targetUrl);
    } else {
      this.authService.openLoginModal(targetUrl);
    }
  }

  features = [
    {
      title: 'Resume Intelligence',
      description: 'Upload, parse, and analyze PDF/DOCX resumes with Apache PDFBox & POI text extraction, structured skills discovery, and experience mapping.',
      link: '/resumes',
      icon: 'resume'
    },
    {
      title: 'AI-Powered ATS Match Analysis',
      description: 'Perform side-by-side semantic gap analysis between target job descriptions and your resume to uncover missing keywords and boost ATS scores.',
      link: '/match-analysis',
      icon: 'match'
    },
    {
      title: 'Job Opportunity Tracking',
      description: 'Curate, benchmark, and organize high-match software engineering and architectural positions across remote, hybrid, and onsite teams.',
      link: '/jobs',
      icon: 'jobs'
    },
    {
      title: 'Application Pipeline Management',
      description: 'Track submissions, recruiter screenings, technical assessments, system design interviews, and offer negotiations in one organized pipeline.',
      link: '/applications',
      icon: 'pipeline'
    },
    {
      title: 'Technical Interview Preparation',
      description: 'Sharpen your engineering fundamentals with deep drills tailored for Java 21, Spring Boot internals, Hibernate tuning, and PostgreSQL indexing.',
      link: '/interview-prep',
      icon: 'interview'
    }
  ];

  retryApiCheck(): void {
    this.apiService.checkHealth().subscribe();
  }
}
