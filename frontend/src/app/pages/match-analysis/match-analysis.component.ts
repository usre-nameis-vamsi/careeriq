import { Component, OnInit, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { ResumeService } from '../../core/services/resume.service';
import { JobService } from '../../core/services/job.service';
import { MatchAnalysisService } from '../../core/services/match-analysis.service';
import { Resume } from '../../core/models/resume.model';
import { Job } from '../../core/models/job.model';
import { MatchAnalysisRequest, MatchAnalysisResponse } from '../../core/models/match-analysis.model';
import { EmptyStateComponent } from '../../shared/components/empty-state/empty-state.component';
import { LoadingStateComponent } from '../../shared/components/loading-state/loading-state.component';
import { ErrorStateComponent } from '../../shared/components/error-state/error-state.component';

@Component({
  selector: 'app-match-analysis',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    ReactiveFormsModule,
    EmptyStateComponent,
    LoadingStateComponent
  ],
  template: `
    <div class="analysis-page animate-fade-in" id="match-analysis-root">
      <header class="page-header">
        <div>
          <h1 class="page-title">AI Match & ATS Gap Analysis</h1>
          <p class="page-subtitle">Deep comparison between job descriptions and your resume to maximize recruiter shortlist rates.</p>
        </div>
      </header>

      <!-- Feedback Alerts -->
      <div *ngIf="errorMessage" class="alert-banner danger animate-fade-in">
        <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
          <circle cx="12" cy="12" r="10"></circle>
          <line x1="12" y1="8" x2="12" y2="12"></line>
          <line x1="12" y1="16" x2="12.01" y2="16"></line>
        </svg>
        <span>{{ errorMessage }}</span>
        <button class="btn-close" (click)="errorMessage = null">✕</button>
      </div>

      <!-- Input Form Card -->
      <div class="analysis-form-card glass-panel">
        <form [formGroup]="analysisForm" (ngSubmit)="runAnalysis()">
          <!-- Select Existing Resume & Target Job Dropdowns -->
          <div class="form-row">
            <div class="form-group flex-1">
              <label class="form-label" for="resume-select">Select Saved Resume (Optional)</label>
              <select id="resume-select" class="form-control" (change)="onSelectResume($event)">
                <option value="">-- Or enter custom resume text below --</option>
                <option *ngFor="let r of resumes" [value]="r.id" [selected]="selectedResumeId === r.id">
                  {{ r.title }} ({{ r.candidateName }} - {{ r.targetRole }})
                </option>
              </select>
            </div>

            <div class="form-group flex-1">
              <label class="form-label" for="job-select">Select Target Job (Optional)</label>
              <select id="job-select" class="form-control" (change)="onSelectJob($event)">
                <option value="">-- Or enter custom job description below --</option>
                <option *ngFor="let j of jobs" [value]="j.id" [selected]="selectedJobId === j.id">
                  {{ j.title }} ({{ j.company }})
                </option>
              </select>
            </div>
          </div>

          <!-- Free-text input fallbacks -->
          <div class="form-row">
            <div class="form-group flex-1">
              <label class="form-label" for="target-role-input">Target Role Title *</label>
              <input
                id="target-role-input"
                type="text"
                class="form-control"
                formControlName="targetRole"
                placeholder="e.g. Senior Java Backend Engineer">
            </div>

            <div class="form-group flex-1">
              <label class="form-label" for="company-input">Target Company (Optional)</label>
              <input
                id="company-input"
                type="text"
                class="form-control"
                formControlName="company"
                placeholder="e.g. Stripe, Atlassian, Google">
            </div>
          </div>

          <div class="form-row">
            <div class="form-group flex-1">
              <label class="form-label" for="jd-text">Target Job Description (JD) *</label>
              <textarea
                id="jd-text"
                rows="6"
                class="form-control font-mono"
                formControlName="jobDescription"
                placeholder="Paste the target job description requirements, qualifications, and responsibilities..."></textarea>
            </div>
          </div>

          <div class="form-actions">
            <button
              type="submit"
              class="btn btn-primary btn-lg"
              [disabled]="analysisForm.invalid || isAnalyzing"
              id="run-analysis-btn">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
                <polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"></polygon>
              </svg>
              <span>{{ isAnalyzing ? 'Running Semantic Match...' : 'Calculate ATS Match' }}</span>
            </button>
          </div>
        </form>
      </div>

      <!-- Loading State -->
      <app-loading-state
        *ngIf="isAnalyzing"
        title="Analyzing Keyword Density & Qualifications"
        message="Evaluating semantic similarity, framework requirements, and ATS criteria against PostgreSQL database...">
      </app-loading-state>

      <!-- Empty State if no analysis run yet -->
      <app-empty-state
        *ngIf="!isAnalyzing && !currentAnalysis"
        id="match-analysis-empty-state"
        title="Ready to Analyze Your Compatibility"
        description="Select a saved resume and target job above (or enter custom text) to calculate ATS compatibility, missing skills, and recommended bullet enhancements.">
      </app-empty-state>

      <!-- Active Analysis Results View -->
      <div *ngIf="!isAnalyzing && currentAnalysis" class="results-container animate-fade-in" id="analysis-results-section">
        <!-- Main Score Card -->
        <div class="score-banner glass-panel">
          <div class="score-circle" [ngClass]="getScoreClass(currentAnalysis.overallScore)">
            <span class="score-number">{{ currentAnalysis.overallScore }}%</span>
            <span class="score-label">Overall ATS</span>
          </div>

          <div class="score-info">
            <h2 class="score-title">
              {{ currentAnalysis.jobTitle || currentAnalysis.targetRole }}
              <span *ngIf="currentAnalysis.company">· {{ currentAnalysis.company }}</span>
            </h2>
            <p class="score-summary">
              Analysis based on <strong>{{ currentAnalysis.resumeTitle || 'Selected Resume' }}</strong> evaluated on {{ formatDate(currentAnalysis.analyzedAt) }}.
            </p>

            <!-- Subscore bars -->
            <div class="subscores-row">
              <div class="subscore-item">
                <div class="subscore-label">Technical Skills: <strong>{{ currentAnalysis.technicalSkillsScore }}%</strong></div>
                <div class="progress-bar-bg">
                  <div class="progress-bar-fill" [style.width.%]="currentAnalysis.technicalSkillsScore"></div>
                </div>
              </div>
              <div class="subscore-item">
                <div class="subscore-label">Keyword Density: <strong>{{ currentAnalysis.keywordCoverageScore }}%</strong></div>
                <div class="progress-bar-bg">
                  <div class="progress-bar-fill fill-cyan" [style.width.%]="currentAnalysis.keywordCoverageScore"></div>
                </div>
              </div>
              <div class="subscore-item">
                <div class="subscore-label">Experience Fit: <strong>{{ currentAnalysis.experienceScore }}%</strong></div>
                <div class="progress-bar-bg">
                  <div class="progress-bar-fill fill-amber" [style.width.%]="currentAnalysis.experienceScore"></div>
                </div>
              </div>
            </div>
          </div>
        </div>

        <!-- Competencies Breakdown Grid -->
        <div class="breakdown-grid">
          <!-- Strengths -->
          <div class="breakdown-card glass-panel">
            <div class="breakdown-header success">
              <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"></polyline></svg>
              <h3>Matched Skills & Core Strengths</h3>
            </div>
            <div class="tags-row" *ngIf="currentAnalysis.matchedSkills && currentAnalysis.matchedSkills.length > 0">
              <span *ngFor="let s of currentAnalysis.matchedSkills" class="badge badge-success">{{ s }}</span>
            </div>
            <ul class="breakdown-list" style="margin-top: 14px;">
              <li *ngFor="let s of currentAnalysis.strengths">{{ s }}</li>
            </ul>
          </div>

          <!-- Missing Skills & Keywords -->
          <div class="breakdown-card glass-panel">
            <div class="breakdown-header warning">
              <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"></circle><line x1="12" y1="8" x2="12" y2="12"></line><line x1="12" y1="16" x2="12.01" y2="16"></line></svg>
              <h3>Missing Keyword & Skill Gaps</h3>
            </div>
            <div class="tags-row" *ngIf="currentAnalysis.missingSkills && currentAnalysis.missingSkills.length > 0">
              <span *ngFor="let ms of currentAnalysis.missingSkills" class="gap-tag">{{ ms }}</span>
            </div>
            <ul class="breakdown-list" style="margin-top: 14px;">
              <li *ngFor="let w of currentAnalysis.weaknesses">{{ w }}</li>
            </ul>
          </div>
        </div>

        <!-- Actionable Recommendations -->
        <div class="recommendations-card glass-panel" *ngIf="currentAnalysis.actionableRecommendations && currentAnalysis.actionableRecommendations.length > 0">
          <h3 class="rec-title">Actionable ATS Optimization Plan</h3>
          <div class="rec-list">
            <div *ngFor="let rec of currentAnalysis.actionableRecommendations" class="rec-item">
              <div class="rec-bullet-icon">&rarr;</div>
              <p class="rec-text">{{ rec }}</p>
            </div>
          </div>
        </div>

        <!-- High-Impact Bullet Enhancements -->
        <div class="recommendations-card glass-panel" *ngIf="currentAnalysis.suggestedBulletPoints && currentAnalysis.suggestedBulletPoints.length > 0">
          <h3 class="rec-title">Suggested High-Impact Resume Enhancements</h3>
          <div class="rec-list">
            <div *ngFor="let bullet of currentAnalysis.suggestedBulletPoints" class="rec-item">
              <div class="rec-bullet-icon">&plus;</div>
              <p class="rec-text">{{ bullet }}</p>
            </div>
          </div>
        </div>
      </div>

      <!-- Past Match Analyses Section -->
      <div class="past-analyses-section glass-panel">
        <div class="section-header">
          <h3 class="section-title">Analysis History</h3>
          <span class="badge badge-primary">{{ pastAnalyses.length }} Run</span>
        </div>

        <div *ngIf="pastAnalyses.length === 0" class="empty-history text-muted">
          No past match analyses found in the database. Run your first analysis above!
        </div>

        <div *ngIf="pastAnalyses.length > 0" class="history-list">
          <div *ngFor="let a of pastAnalyses" class="history-item" (click)="selectAnalysis(a)">
            <div class="history-score" [ngClass]="getScoreClass(a.overallScore)">
              {{ a.overallScore }}%
            </div>
            <div class="history-info">
              <span class="history-title">{{ a.jobTitle || a.targetRole || 'Target Role' }}</span>
              <span class="history-meta text-muted">
                {{ a.company ? a.company + ' • ' : '' }}
                {{ a.resumeTitle ? a.resumeTitle + ' • ' : '' }}
                {{ formatDate(a.analyzedAt) }}
              </span>
            </div>
            <div class="history-actions">
              <button class="btn btn-ghost btn-sm text-danger" (click)="deleteAnalysis(a, $event)" title="Delete analysis">
                ✕
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .analysis-page {
      display: flex;
      flex-direction: column;
      gap: 24px;
    }

    .page-header {
      display: flex;
      align-items: center;
      justify-content: space-between;
      flex-wrap: wrap;
      gap: 16px;
    }

    .page-title {
      font-size: 2rem;
      font-weight: 800;
    }

    .page-subtitle {
      font-size: 0.95rem;
      color: var(--text-secondary);
    }

    .alert-banner {
      display: flex;
      align-items: center;
      gap: 12px;
      padding: 12px 18px;
      border-radius: var(--radius-md);
      font-size: 0.9rem;
    }

    .alert-banner.danger {
      background: rgba(244, 63, 94, 0.15);
      border: 1px solid rgba(244, 63, 94, 0.35);
      color: #fb7185;
    }

    .alert-banner .btn-close {
      margin-left: auto;
      background: transparent;
      border: none;
      color: currentColor;
      cursor: pointer;
    }

    .analysis-form-card {
      padding: 24px;
      border-radius: var(--radius-xl);
    }

    .form-row {
      display: flex;
      gap: 16px;
      flex-wrap: wrap;
      margin-bottom: 12px;
    }

    .flex-1 {
      flex: 1;
      min-width: 280px;
    }

    .font-mono {
      font-family: var(--font-mono);
      font-size: 0.85rem;
    }

    .form-actions {
      display: flex;
      justify-content: flex-end;
      margin-top: 16px;
    }

    .results-container {
      display: flex;
      flex-direction: column;
      gap: 20px;
    }

    .score-banner {
      padding: 24px;
      display: flex;
      align-items: center;
      gap: 28px;
      border-radius: var(--radius-xl);
      flex-wrap: wrap;
    }

    .score-circle {
      width: 110px;
      height: 110px;
      border-radius: 50%;
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      flex-shrink: 0;
    }

    .score-circle.high {
      background: rgba(16, 185, 129, 0.15);
      border: 3px solid #10b981;
      box-shadow: 0 0 20px rgba(16, 185, 129, 0.35);
      color: #34d399;
    }

    .score-circle.medium {
      background: rgba(245, 158, 11, 0.15);
      border: 3px solid #f59e0b;
      box-shadow: 0 0 20px rgba(245, 158, 11, 0.35);
      color: #fbbf24;
    }

    .score-circle.low {
      background: rgba(244, 63, 94, 0.15);
      border: 3px solid #f43f5e;
      box-shadow: 0 0 20px rgba(244, 63, 94, 0.35);
      color: #fb7185;
    }

    .score-number {
      font-size: 2rem;
      font-weight: 800;
      line-height: 1;
    }

    .score-label {
      font-size: 0.65rem;
      text-transform: uppercase;
      letter-spacing: 0.05em;
    }

    .score-info {
      flex: 1;
      min-width: 280px;
    }

    .score-title {
      font-size: 1.4rem;
      font-weight: 700;
      margin-bottom: 6px;
    }

    .score-summary {
      font-size: 0.925rem;
      color: var(--text-secondary);
      margin-bottom: 14px;
    }

    .subscores-row {
      display: flex;
      gap: 20px;
      flex-wrap: wrap;
    }

    .subscore-item {
      flex: 1;
      min-width: 140px;
    }

    .subscore-label {
      font-size: 0.8rem;
      color: var(--text-secondary);
      margin-bottom: 4px;
    }

    .progress-bar-bg {
      height: 8px;
      background: rgba(255, 255, 255, 0.08);
      border-radius: 4px;
      overflow: hidden;
    }

    .progress-bar-fill {
      height: 100%;
      background: #10b981;
      border-radius: 4px;
      transition: width 0.6s ease;
    }

    .progress-bar-fill.fill-cyan {
      background: #06b6d4;
    }

    .progress-bar-fill.fill-amber {
      background: #f59e0b;
    }

    .breakdown-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
      gap: 20px;
    }

    .breakdown-card {
      padding: 24px;
      border-radius: var(--radius-lg);
    }

    .breakdown-header {
      display: flex;
      align-items: center;
      gap: 10px;
      margin-bottom: 14px;
    }

    .breakdown-header.success { color: #34d399; }
    .breakdown-header.warning { color: #fbbf24; }

    .breakdown-header h3 {
      font-size: 1.05rem;
      font-weight: 700;
    }

    .tags-row {
      display: flex;
      flex-wrap: wrap;
      gap: 6px;
    }

    .gap-tag {
      padding: 4px 10px;
      background: rgba(245, 158, 11, 0.12);
      border: 1px solid rgba(245, 158, 11, 0.3);
      color: #fbbf24;
      border-radius: var(--radius-pill);
      font-size: 0.8rem;
    }

    .breakdown-list {
      list-style-type: none;
      display: flex;
      flex-direction: column;
      gap: 8px;
    }

    .breakdown-list li {
      font-size: 0.875rem;
      color: var(--text-primary);
      position: relative;
      padding-left: 18px;
      line-height: 1.5;
    }

    .breakdown-list li::before {
      content: "•";
      color: var(--primary-light);
      position: absolute;
      left: 0;
      font-size: 1.2rem;
      line-height: 1;
    }

    .recommendations-card {
      padding: 24px;
      border-radius: var(--radius-lg);
    }

    .rec-title {
      font-size: 1.15rem;
      font-weight: 700;
      margin-bottom: 16px;
    }

    .rec-list {
      display: flex;
      flex-direction: column;
      gap: 12px;
    }

    .rec-item {
      display: flex;
      align-items: flex-start;
      gap: 12px;
      padding: 12px 16px;
      border-radius: var(--radius-md);
      background: rgba(255, 255, 255, 0.03);
      border: 1px solid var(--border-subtle);
    }

    .rec-bullet-icon {
      width: 24px;
      height: 24px;
      border-radius: 50%;
      background: rgba(99, 102, 241, 0.2);
      color: var(--primary-light);
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 1rem;
      flex-shrink: 0;
    }

    .rec-text {
      font-size: 0.9rem;
      color: var(--text-primary);
      line-height: 1.6;
    }

    .past-analyses-section {
      padding: 24px;
      border-radius: var(--radius-lg);
    }

    .section-header {
      display: flex;
      align-items: center;
      justify-content: space-between;
      margin-bottom: 16px;
    }

    .section-title {
      font-size: 1.15rem;
      font-weight: 700;
    }

    .history-list {
      display: flex;
      flex-direction: column;
      gap: 8px;
    }

    .history-item {
      display: flex;
      align-items: center;
      gap: 16px;
      padding: 12px 16px;
      border-radius: var(--radius-md);
      background: rgba(255, 255, 255, 0.03);
      border: 1px solid var(--border-subtle);
      cursor: pointer;
      transition: all var(--transition-fast);
    }

    .history-item:hover {
      background: rgba(255, 255, 255, 0.06);
      transform: translateX(4px);
    }

    .history-score {
      font-size: 1rem;
      font-weight: 800;
      padding: 4px 10px;
      border-radius: var(--radius-sm);
    }

    .history-score.high { background: rgba(16, 185, 129, 0.15); color: #34d399; }
    .history-score.medium { background: rgba(245, 158, 11, 0.15); color: #fbbf24; }
    .history-score.low { background: rgba(244, 63, 94, 0.15); color: #fb7185; }

    .history-info {
      flex: 1;
      display: flex;
      flex-direction: column;
      gap: 2px;
    }

    .history-title {
      font-size: 0.95rem;
      font-weight: 600;
      color: var(--text-primary);
    }

    .history-meta {
      font-size: 0.775rem;
    }

    .text-danger {
      color: #fb7185 !important;
    }
  `]
})
export class MatchAnalysisComponent implements OnInit {
  private fb = inject(FormBuilder);
  private route = inject(ActivatedRoute);
  private matchAnalysisService = inject(MatchAnalysisService);
  private resumeService = inject(ResumeService);
  private jobService = inject(JobService);
  private cdr = inject(ChangeDetectorRef);

  resumes: Resume[] = [];
  jobs: Job[] = [];
  pastAnalyses: MatchAnalysisResponse[] = [];

  selectedResumeId?: number;
  selectedJobId?: number;

  isAnalyzing = false;
  errorMessage: string | null = null;
  currentAnalysis: MatchAnalysisResponse | null = null;

  analysisForm: FormGroup = this.fb.group({
    targetRole: ['Senior Java Backend Engineer', Validators.required],
    company: [''],
    jobDescription: [
      'Seeking a Senior Java Engineer proficient in Java 21, Spring Boot 3, Hibernate JPA, PostgreSQL, Flyway, and REST APIs. Experience with distributed architectures and containerization preferred.',
      Validators.required
    ]
  });

  ngOnInit(): void {
    this.loadResumes();
    this.loadJobs();
    this.loadPastAnalyses();

    // Check for queryParam jobId
    this.route.queryParams.subscribe(params => {
      if (params['jobId']) {
        const jId = Number(params['jobId']);
        this.selectedJobId = jId;
        this.jobService.getJob(jId).subscribe({
          next: (job) => {
            this.analysisForm.patchValue({
              targetRole: job.title,
              company: job.company,
              jobDescription: `${job.description}\n\nRequirements:\n${job.requirements || ''}\nSkills:\n${job.skills || ''}`
            });
            this.cdr.markForCheck();
          }
        });
      }
    });
  }

  loadResumes(): void {
    this.resumeService.getResumes().subscribe({
      next: (data) => {
        this.resumes = data;
        if (data.length > 0 && !this.selectedResumeId) {
          this.selectedResumeId = data[0].id;
        }
        this.cdr.markForCheck();
      }
    });
  }

  loadJobs(): void {
    this.jobService.getJobs().subscribe({
      next: (data) => {
        this.jobs = data;
        this.cdr.markForCheck();
      }
    });
  }

  loadPastAnalyses(): void {
    this.matchAnalysisService.getAnalyses().subscribe({
      next: (data) => {
        this.pastAnalyses = data;
        if (data.length > 0 && !this.currentAnalysis) {
          this.currentAnalysis = data[0];
        }
        this.cdr.markForCheck();
      }
    });
  }

  onSelectResume(event: any): void {
    const val = event.target.value;
    this.selectedResumeId = val ? Number(val) : undefined;
    this.cdr.markForCheck();
  }

  onSelectJob(event: any): void {
    const val = event.target.value;
    if (!val) {
      this.selectedJobId = undefined;
      this.cdr.markForCheck();
      return;
    }
    const jId = Number(val);
    this.selectedJobId = jId;
    const found = this.jobs.find(j => j.id === jId);
    if (found) {
      this.analysisForm.patchValue({
        targetRole: found.title,
        company: found.company,
        jobDescription: `${found.description}\n\nRequirements:\n${found.requirements || ''}\nSkills:\n${found.skills || ''}`
      });
    }
    this.cdr.markForCheck();
  }

  runAnalysis(): void {
    if (this.analysisForm.invalid) return;

    this.isAnalyzing = true;
    this.errorMessage = null;
    this.cdr.markForCheck();

    const val = this.analysisForm.value;
    const req: MatchAnalysisRequest = {
      resumeId: this.selectedResumeId,
      jobId: this.selectedJobId,
      jobDescription: val.jobDescription,
      targetRole: val.targetRole
    };

    this.matchAnalysisService.runAnalysis(req).subscribe({
      next: (res) => {
        this.currentAnalysis = res;
        this.isAnalyzing = false;
        this.loadPastAnalyses();
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isAnalyzing = false;
        this.errorMessage = err.error?.message || err.message || 'ATS match analysis failed.';
        this.cdr.markForCheck();
      }
    });
  }

  selectAnalysis(a: MatchAnalysisResponse): void {
    this.currentAnalysis = a;
    this.cdr.markForCheck();
    const element = document.getElementById('analysis-results-section');
    if (element) {
      element.scrollIntoView({ behavior: 'smooth' });
    }
  }

  deleteAnalysis(a: MatchAnalysisResponse, event: MouseEvent): void {
    event.stopPropagation();
    if (confirm('Delete this match analysis record?')) {
      this.matchAnalysisService.deleteAnalysis(a.id).subscribe({
        next: () => {
          this.pastAnalyses = this.pastAnalyses.filter(item => item.id !== a.id);
          if (this.currentAnalysis?.id === a.id) {
            this.currentAnalysis = this.pastAnalyses.length > 0 ? this.pastAnalyses[0] : null;
          }
          this.cdr.markForCheck();
        },
        error: (err) => {
          this.errorMessage = err.error?.message || err.message || 'Could not delete analysis.';
          this.cdr.markForCheck();
        }
      });
    }
  }

  getScoreClass(score: number): string {
    if (score >= 80) return 'high';
    if (score >= 60) return 'medium';
    return 'low';
  }

  formatDate(dateStr: string): string {
    if (!dateStr) return '';
    try {
      const d = new Date(dateStr);
      return d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
    } catch {
      return dateStr;
    }
  }
}
