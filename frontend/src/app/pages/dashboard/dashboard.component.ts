import { Component, OnInit, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { ApiService } from '../../core/services/api.service';
import { DashboardService } from '../../core/services/dashboard.service';
import { DashboardSummaryDto, DashboardAnalyticsDto, RecentActivityDto } from '../../core/models/dashboard.model';
import { EmptyStateComponent } from '../../shared/components/empty-state/empty-state.component';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CommonModule, RouterLink, EmptyStateComponent],
  template: `
    <div class="dashboard-page animate-fade-in" id="dashboard-page-root">
      <!-- Welcome Header -->
      <header class="dashboard-header">
        <div>
          <h1 class="page-title">Executive Dashboard</h1>
          <p class="page-subtitle">Unified career intelligence, match analytics, and live pipeline status backed by PostgreSQL.</p>
        </div>
        <div class="header-actions">
          <a routerLink="/match-analysis" class="btn btn-primary" id="dash-new-analysis-btn">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2.5">
              <line x1="12" y1="5" x2="12" y2="19"></line>
              <line x1="5" y1="12" x2="19" y2="12"></line>
            </svg>
            <span>New Match Analysis</span>
          </a>
        </div>
      </header>

      <!-- KPI Metrics Grid -->
      <section class="kpi-grid">
        <div class="kpi-card glass-panel">
          <div class="kpi-top">
            <span class="kpi-label">Active Resumes</span>
            <div class="kpi-icon-box cyan">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
              </svg>
            </div>
          </div>
          <div class="kpi-val">{{ summary?.totalResumes ?? 0 }}</div>
          <div class="kpi-footer">
            <a routerLink="/resumes" class="kpi-link">Manage Resumes &rarr;</a>
          </div>
        </div>

        <div class="kpi-card glass-panel">
          <div class="kpi-top">
            <span class="kpi-label">Tracked Applications</span>
            <div class="kpi-icon-box violet">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"></path>
                <polyline points="22 4 12 14.01 9 11.01"></polyline>
              </svg>
            </div>
          </div>
          <div class="kpi-val">{{ summary?.totalApplications ?? 0 }}</div>
          <div class="kpi-footer">
            <a routerLink="/applications" class="kpi-link">
              <span>{{ summary?.activeApplications ?? 0 }} Active in Pipeline &rarr;</span>
            </a>
          </div>
        </div>

        <div class="kpi-card glass-panel">
          <div class="kpi-top">
            <span class="kpi-label">Target Jobs Monitored</span>
            <div class="kpi-icon-box amber">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
                <rect x="2" y="7" width="20" height="14" rx="2" ry="2"></rect>
              </svg>
            </div>
          </div>
          <div class="kpi-val">{{ summary?.totalJobs ?? 0 }}</div>
          <div class="kpi-footer">
            <a routerLink="/jobs" class="kpi-link">
              <span>{{ summary?.savedJobsCount ?? 0 }} Saved Roles &rarr;</span>
            </a>
          </div>
        </div>

        <div class="kpi-card glass-panel">
          <div class="kpi-top">
            <span class="kpi-label">Average ATS Match</span>
            <div class="kpi-icon-box emerald">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
                <polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"></polygon>
              </svg>
            </div>
          </div>
          <div class="kpi-val">{{ summary?.averageAtsScore ?? 0 }}%</div>
          <div class="kpi-footer">
            <a routerLink="/match-analysis" class="kpi-link">
              <span>{{ summary?.totalMatchAnalyses ?? 0 }} Analyses Run &rarr;</span>
            </a>
          </div>
        </div>
      </section>

      <!-- Main Dashboard Content Split -->
      <div class="dash-content-grid">
        <!-- Left: Application Pipeline Breakdown & Recent Activity -->
        <div class="dash-main-column">
          <!-- Application Pipeline Distribution -->
          <div class="dash-card glass-panel">
            <div class="card-header">
              <h2 class="card-title">Application Pipeline Stages</h2>
              <a routerLink="/applications" class="card-link">View Full Pipeline &rarr;</a>
            </div>

            <div class="stage-pipeline-bars" *ngIf="analytics && hasApplications()">
              <div *ngFor="let stage of pipelineStages" class="stage-row">
                <div class="stage-info">
                  <span class="stage-name">{{ formatStageName(stage) }}</span>
                  <span class="stage-count font-mono">{{ getStageCount(stage) }}</span>
                </div>
                <div class="stage-bar-bg">
                  <div
                    class="stage-bar-fill"
                    [ngClass]="getStageBarColor(stage)"
                    [style.width.%]="getStagePercentage(stage)">
                  </div>
                </div>
              </div>
            </div>

            <div *ngIf="!hasApplications()" class="empty-state-box">
              <app-empty-state
                title="Application Pipeline is Empty"
                description="Keep track of job submissions, recruiter screenings, technical rounds, and offer packages in one central pipeline."
                actionLabel="Track Your First Application"
                (actionClicked)="navigateToApplications()">
              </app-empty-state>
            </div>
          </div>

          <!-- Recent Activity Feed -->
          <div class="dash-card glass-panel">
            <div class="card-header">
              <h2 class="card-title">Live Activity Audit</h2>
              <span class="badge badge-primary">Database Synced</span>
            </div>

            <div *ngIf="recentActivities.length === 0" class="empty-activities text-muted">
              No recent database activities yet. Add a resume or track a job opportunity to start logging activity.
            </div>

            <div *ngIf="recentActivities.length > 0" class="activity-feed">
              <div *ngFor="let act of recentActivities" class="activity-item">
                <div class="act-icon-box" [ngClass]="act.type.toLowerCase()">
                  <span>{{ act.icon || '📌' }}</span>
                </div>
                <div class="act-details">
                  <span class="act-title">{{ act.title }}</span>
                  <p class="act-desc">{{ act.description }}</p>
                  <span class="act-time text-muted font-sm">{{ formatActivityTime(act.timestamp) }}</span>
                </div>
              </div>
            </div>
          </div>
        </div>

        <!-- Right: Interview Mastery & Live Architecture Diagnostics -->
        <div class="dash-side-column">
          <!-- Interview Prep Mastery Card -->
          <div class="dash-card glass-panel">
            <div class="card-header">
              <h2 class="card-title">Interview Readiness</h2>
              <a routerLink="/interview-prep" class="card-link">Practice &rarr;</a>
            </div>

            <div class="prep-mastery-box">
              <div class="mastery-circle">
                <span class="mastery-pct font-mono">{{ summary?.interviewCompletionRate ?? 0 }}%</span>
                <span class="mastery-label">Mastery</span>
              </div>
              <div class="mastery-stats">
                <p><strong>{{ summary?.interviewQuestionsCompleted ?? 0 }}</strong> / <strong>{{ summary?.totalInterviewQuestions ?? 0 }}</strong> Questions</p>
                <span class="text-muted font-sm">11 Core Categories Covered</span>
              </div>
            </div>

            <div class="quick-drills-list">
              <a routerLink="/interview-prep" class="prep-tag">Java 21 & Spring Boot 3</a>
              <a routerLink="/interview-prep" class="prep-tag">PostgreSQL & Flyway Architecture</a>
              <a routerLink="/interview-prep" class="prep-tag">System Design & REST Idempotency</a>
            </div>
          </div>

          <!-- System Architecture & Health Diagnostics -->
          <div class="dash-card glass-panel" *ngIf="apiService.connectionState$ | async as state">
            <div class="card-header" style="margin-bottom: 0;">
              <div style="display: flex; align-items: center; gap: 10px;">
                <span class="status-dot" [ngClass]="state.status === 'CONNECTED' ? 'up' : ((state.status === 'CONNECTING' || state.status === 'WAKING_UP') ? 'checking' : 'down')"></span>
                <h2 class="card-title" style="margin: 0; font-size: 1rem;">Spring Boot REST API</h2>
              </div>
              <span class="badge" [ngClass]="state.status === 'CONNECTED' ? 'badge-success' : ((state.status === 'CONNECTING' || state.status === 'WAKING_UP') ? 'badge-warning' : 'badge-danger')">
                {{ state.statusLabel || (state.status === 'CONNECTING' ? 'Connecting' : (state.status === 'WAKING_UP' ? 'Waking up backend' : state.status)) }}
              </span>
            </div>

            <div *ngIf="state.status === 'WAKING_UP'" class="diag-waking" style="margin-top: 14px;">
              <p class="diag-waking-text">{{ state.statusDetail || 'Waking up backend server. This may take up to 1–2 minutes...' }}</p>
            </div>

            <div *ngIf="state.status === 'DISCONNECTED'" class="diag-instructions" style="margin-top: 14px;">
              <p class="diag-inst-title">{{ state.errorMessage }}</p>
              <button type="button" class="btn btn-outline-primary btn-sm" style="margin-top: 8px;" (click)="retryApiCheck()">Retry Connection</button>
            </div>
          </div>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .dashboard-page {
      display: flex;
      flex-direction: column;
      gap: 24px;
    }

    .dashboard-header {
      display: flex;
      align-items: center;
      justify-content: space-between;
      flex-wrap: wrap;
      gap: 16px;
    }

    .page-title {
      font-size: 2rem;
      font-weight: 800;
      letter-spacing: -0.02em;
    }

    .page-subtitle {
      font-size: 0.95rem;
      color: var(--text-secondary);
    }

    .kpi-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(210px, 1fr));
      gap: 16px;
    }

    .kpi-card {
      padding: 20px;
      display: flex;
      flex-direction: column;
      gap: 12px;
      border-radius: var(--radius-lg);
    }

    .kpi-top {
      display: flex;
      align-items: center;
      justify-content: space-between;
    }

    .kpi-label {
      font-size: 0.8rem;
      color: var(--text-secondary);
      font-weight: 600;
      text-transform: uppercase;
      letter-spacing: 0.04em;
    }

    .kpi-icon-box {
      width: 34px;
      height: 34px;
      border-radius: var(--radius-sm);
      display: flex;
      align-items: center;
      justify-content: center;
    }

    .kpi-icon-box.cyan { background: rgba(6, 182, 212, 0.15); color: #38bdf8; }
    .kpi-icon-box.violet { background: rgba(139, 92, 246, 0.15); color: #a78bfa; }
    .kpi-icon-box.amber { background: rgba(245, 158, 11, 0.15); color: #fbbf24; }
    .kpi-icon-box.emerald { background: rgba(16, 185, 129, 0.15); color: #34d399; }

    .kpi-val {
      font-size: 1.85rem;
      font-weight: 800;
      letter-spacing: -0.02em;
    }

    .kpi-footer {
      font-size: 0.825rem;
    }

    .kpi-link {
      color: var(--primary-light);
      text-decoration: none;
      font-weight: 600;
      transition: color var(--transition-fast);
    }

    .kpi-link:hover {
      color: #ffffff;
    }

    .dash-content-grid {
      display: grid;
      grid-template-columns: 1fr 340px;
      gap: 24px;
    }

    .dash-main-column, .dash-side-column {
      display: flex;
      flex-direction: column;
      gap: 24px;
    }

    .dash-card {
      padding: 24px;
      border-radius: var(--radius-lg);
    }

    .card-header {
      display: flex;
      align-items: center;
      justify-content: space-between;
      margin-bottom: 16px;
    }

    .card-title {
      font-size: 1.15rem;
      font-weight: 700;
    }

    .card-link {
      font-size: 0.85rem;
      color: var(--primary-light);
      text-decoration: none;
      font-weight: 600;
    }

    .stage-pipeline-bars {
      display: flex;
      flex-direction: column;
      gap: 12px;
    }

    .stage-row {
      display: flex;
      flex-direction: column;
      gap: 4px;
    }

    .stage-info {
      display: flex;
      justify-content: space-between;
      font-size: 0.825rem;
    }

    .stage-name {
      color: var(--text-primary);
      font-weight: 500;
    }

    .stage-bar-bg {
      height: 8px;
      background: rgba(255, 255, 255, 0.06);
      border-radius: 4px;
      overflow: hidden;
    }

    .stage-bar-fill {
      height: 100%;
      border-radius: 4px;
      transition: width 0.5s ease;
    }

    .stage-bar-fill.bar-primary { background: var(--primary); }
    .stage-bar-fill.bar-cyan { background: #06b6d4; }
    .stage-bar-fill.bar-warning { background: #f59e0b; }
    .stage-bar-fill.bar-success { background: #10b981; }
    .stage-bar-fill.bar-danger { background: #f43f5e; }

    .activity-feed {
      display: flex;
      flex-direction: column;
      gap: 12px;
    }

    .activity-item {
      display: flex;
      gap: 12px;
      padding: 10px 14px;
      border-radius: var(--radius-md);
      background: rgba(255, 255, 255, 0.02);
      border: 1px solid var(--border-subtle);
    }

    .act-icon-box {
      width: 32px;
      height: 32px;
      border-radius: 50%;
      display: flex;
      align-items: center;
      justify-content: center;
      background: rgba(99, 102, 241, 0.15);
      flex-shrink: 0;
    }

    .act-details {
      flex: 1;
      display: flex;
      flex-direction: column;
      gap: 2px;
    }

    .act-title {
      font-size: 0.9rem;
      font-weight: 600;
      color: var(--text-primary);
    }

    .act-desc {
      font-size: 0.825rem;
      color: var(--text-secondary);
    }

    .font-sm {
      font-size: 0.75rem;
    }

    .prep-mastery-box {
      display: flex;
      align-items: center;
      gap: 20px;
      margin-bottom: 20px;
    }

    .mastery-circle {
      width: 80px;
      height: 80px;
      border-radius: 50%;
      background: rgba(99, 102, 241, 0.15);
      border: 3px solid var(--primary);
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      flex-shrink: 0;
    }

    .mastery-pct {
      font-size: 1.25rem;
      font-weight: 800;
      color: #818cf8;
      line-height: 1;
    }

    .mastery-label {
      font-size: 0.6rem;
      text-transform: uppercase;
      color: var(--text-muted);
    }

    .mastery-stats p {
      font-size: 0.95rem;
      margin-bottom: 4px;
    }

    .quick-drills-list {
      display: flex;
      flex-direction: column;
      gap: 8px;
    }

    .prep-tag {
      padding: 10px 14px;
      background: rgba(255, 255, 255, 0.04);
      border: 1px solid var(--border-subtle);
      border-radius: var(--radius-md);
      color: var(--text-primary);
      text-decoration: none;
      font-size: 0.875rem;
      font-weight: 500;
      transition: all var(--transition-fast);
    }

    .prep-tag:hover {
      background: rgba(99, 102, 241, 0.12);
      border-color: rgba(99, 102, 241, 0.3);
      transform: translateX(4px);
    }

    .diag-list {
      display: flex;
      flex-direction: column;
      gap: 10px;
    }

    .diag-row {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 12px;
      padding-bottom: 8px;
      border-bottom: 1px solid var(--border-subtle);
    }

    .diag-label {
      font-size: 0.825rem;
      color: var(--text-secondary);
    }

    .diag-val {
      font-size: 0.8rem;
      color: var(--text-primary);
    }

    .diag-waking {
      padding: 10px 12px;
      border-radius: var(--radius-md);
      background: rgba(245, 158, 11, 0.08);
      border: 1px solid rgba(245, 158, 11, 0.25);
    }

    .diag-waking-text {
      font-size: 0.775rem;
      color: #fbbf24;
      margin: 0;
    }

    .diag-instructions {
      margin-top: 16px;
      padding: 12px;
      border-radius: var(--radius-md);
      background: rgba(244, 63, 94, 0.08);
      border: 1px solid rgba(244, 63, 94, 0.2);
    }

    .diag-inst-title {
      font-size: 0.775rem;
      color: #fb7185;
      font-weight: 600;
      margin-bottom: 4px;
    }

    .diag-instructions code {
      font-family: var(--font-mono);
      font-size: 0.75rem;
      color: #ffffff;
      background: rgba(0, 0, 0, 0.4);
      padding: 4px 6px;
      border-radius: 4px;
      display: block;
      word-break: break-all;
    }

    @media (max-width: 1080px) {
      .dash-content-grid {
        grid-template-columns: 1fr;
      }
    }
  `]
})
export class DashboardComponent implements OnInit {
  public apiService = inject(ApiService);
  private dashboardService = inject(DashboardService);
  private router = inject(Router);
  private cdr = inject(ChangeDetectorRef);

  summary: DashboardSummaryDto | null = null;
  analytics: DashboardAnalyticsDto | null = null;
  recentActivities: RecentActivityDto[] = [];

  pipelineStages: string[] = [
    'APPLIED',
    'RESUME_SCREENING',
    'ASSESSMENT',
    'TECHNICAL_INTERVIEW',
    'HR_INTERVIEW',
    'OFFER_RECEIVED'
  ];

  ngOnInit(): void {
    this.refreshData();
  }

  retryApiCheck(): void {
    this.apiService.checkHealth().subscribe({
      next: () => this.cdr.markForCheck(),
      error: () => this.cdr.markForCheck()
    });
  }

  refreshData(): void {
    this.apiService.checkHealth().subscribe({
      next: () => this.cdr.markForCheck(),
      error: () => this.cdr.markForCheck()
    });
    this.loadSummary();
    this.loadAnalytics();
    this.loadRecentActivities();
  }

  loadSummary(): void {
    this.dashboardService.getSummary().subscribe({
      next: (s) => {
        this.summary = s;
        this.cdr.markForCheck();
      },
      error: () => this.cdr.markForCheck()
    });
  }

  loadAnalytics(): void {
    this.dashboardService.getAnalytics().subscribe({
      next: (a) => {
        this.analytics = a;
        this.cdr.markForCheck();
      },
      error: () => this.cdr.markForCheck()
    });
  }

  loadRecentActivities(): void {
    this.dashboardService.getRecentActivities().subscribe({
      next: (acts) => {
        this.recentActivities = acts;
        this.cdr.markForCheck();
      },
      error: () => this.cdr.markForCheck()
    });
  }

  hasApplications(): boolean {
    return (this.summary?.totalApplications ?? 0) > 0;
  }

  getStageCount(stage: string): number {
    return this.analytics?.stageCounts?.[stage] ?? 0;
  }

  getStagePercentage(stage: string): number {
    const total = this.summary?.totalApplications ?? 0;
    if (total === 0) return 0;
    const count = this.getStageCount(stage);
    return Math.min(100, Math.round((count / total) * 100));
  }

  formatStageName(stage: string): string {
    return stage.replace('_', ' ').toLowerCase().replace(/\b\w/g, l => l.toUpperCase());
  }

  getStageBarColor(stage: string): string {
    switch (stage) {
      case 'OFFER_RECEIVED': return 'bar-success';
      case 'TECHNICAL_INTERVIEW':
      case 'HR_INTERVIEW': return 'bar-primary';
      case 'RESUME_SCREENING':
      case 'ASSESSMENT': return 'bar-cyan';
      case 'APPLIED': return 'bar-warning';
      default: return 'bar-primary';
    }
  }

  formatActivityTime(ts: string): string {
    if (!ts) return '';
    try {
      const d = new Date(ts);
      return d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' });
    } catch {
      return ts;
    }
  }

  navigateToAnalysis(): void {
    this.router.navigate(['/match-analysis']);
  }

  navigateToApplications(): void {
    this.router.navigate(['/applications']);
  }
}
