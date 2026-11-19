import { Component, OnInit, OnDestroy, HostListener, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { ApplicationService } from '../../core/services/application.service';
import { ResumeService } from '../../core/services/resume.service';
import { JobService } from '../../core/services/job.service';
import { ModalService } from '../../core/services/modal.service';
import { ApplicationDto, ApplicationStage, ApplicationCreateRequest, ApplicationHistoryDto } from '../../core/models/application.model';
import { Resume } from '../../core/models/resume.model';
import { Job } from '../../core/models/job.model';
import { EmptyStateComponent } from '../../shared/components/empty-state/empty-state.component';
import { LoadingStateComponent } from '../../shared/components/loading-state/loading-state.component';
import { ErrorStateComponent } from '../../shared/components/error-state/error-state.component';

@Component({
  selector: 'app-applications',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    ReactiveFormsModule,
    EmptyStateComponent,
    LoadingStateComponent,
    ErrorStateComponent
  ],
  template: `
    <div class="applications-page" id="applications-page-root">
      <header class="page-header">
        <div>
          <h1 class="page-title">Application Pipeline</h1>
          <p class="page-subtitle">Track end-to-end recruitment pipelines, recruiter notes, and stage transitions.</p>
        </div>
        <div class="header-actions">
          <button class="btn btn-secondary btn-sm" (click)="loadApplications()" title="Refresh applications">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
              <polyline points="23 4 23 10 17 10"></polyline>
              <polyline points="1 20 1 14 7 14"></polyline>
              <path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15"></path>
            </svg>
            <span>Refresh</span>
          </button>
          <button class="btn btn-primary" (click)="openAddModal()" id="add-application-btn">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2.5">
              <line x1="12" y1="5" x2="12" y2="19"></line>
              <line x1="5" y1="12" x2="19" y2="12"></line>
            </svg>
            <span>Track New Application</span>
          </button>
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

      <!-- Search Bar (Status progression removed - Applied only) -->
      <div class="filter-toolbar glass-panel">
        <div class="search-input-wrap">
          <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
            <circle cx="11" cy="11" r="8"></circle>
            <line x1="21" y1="21" x2="16.65" y2="16.65"></line>
          </svg>
          <input
            id="app-search-input"
            type="text"
            [(ngModel)]="searchQuery"
            (ngModelChange)="onFilterChanged()"
            class="search-input"
            placeholder="Search by company, role, recruiter...">
          <button *ngIf="searchQuery" class="clear-search-btn" (click)="searchQuery = ''; onFilterChanged()">✕</button>
        </div>

        <div class="filter-controls">
          <button type="button" class="btn btn-secondary btn-sm" (click)="resetFilters()">
            Clear Search
          </button>
        </div>
      </div>

      <!-- Loading State -->
      <div *ngIf="isLoading" class="loading-wrap">
        <app-loading-state message="Loading application pipeline from PostgreSQL database..."></app-loading-state>
      </div>

      <!-- Error State -->
      <div *ngIf="loadError && !isLoading" class="error-wrap">
        <app-error-state
          title="Could Not Load Applications"
          [message]="loadError"
          actionLabel="Retry"
          (retryClicked)="loadApplications()">
        </app-error-state>
      </div>

      <!-- Empty State -->
      <div *ngIf="!isLoading && !loadError && applications.length === 0" class="empty-wrap">
        <app-empty-state
          id="applications-empty-state"
          title="No Applications in Pipeline"
          description="Log and monitor your submissions, recruiter contacts, and application details."
          actionLabel="Track First Application"
          (actionClicked)="openAddModal()">
        </app-empty-state>
      </div>

      <!-- Applications Table -->
      <div *ngIf="!isLoading && !loadError && applications.length > 0" class="applications-table-wrap glass-panel">
        <table class="applications-table">
          <thead>
            <tr>
              <th>Company &amp; Role</th>
              <th>Status</th>
              <th>Application Date</th>
              <th>Portal Link</th>
              <th>Compensation</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            <tr *ngFor="let app of applications" [id]="'application-row-' + app.id">
              <td>
                <div class="company-cell">
                  <strong class="company-name">{{ app.company || app.companyName || 'Company not recorded' }}</strong>
                  <span class="role-sub">{{ app.roleTitle || app.jobTitle || 'Role not recorded' }}</span>
                  <span *ngIf="app.jobLocation" class="loc-sub text-muted font-sm">{{ app.jobLocation }}</span>
                </div>
              </td>
              <td>
                <!-- Non-editable Applied Status Badge (Dropdown removed) -->
                <span class="badge badge-applied font-mono" [id]="'app-status-badge-' + app.id">
                  <span class="status-dot up"></span>
                  Applied
                </span>
              </td>
              <td>
                <span class="font-mono font-sm text-secondary">{{ formatDisplayDate(app.applicationDate || app.createdAt) }}</span>
              </td>
              <td>
                <a
                  *ngIf="getSafeUrl(app.jobUrl)"
                  [href]="getSafeUrl(app.jobUrl)"
                  target="_blank"
                  rel="noopener noreferrer"
                  class="portal-link-btn"
                  title="Open application portal link">
                  <span>Portal</span>
                  <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2">
                    <path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"></path>
                    <polyline points="15 3 21 3 21 9"></polyline>
                    <line x1="10" y1="14" x2="21" y2="3"></line>
                  </svg>
                </a>
                <span *ngIf="!getSafeUrl(app.jobUrl)" class="text-muted font-sm">—</span>
              </td>
              <td class="font-mono font-sm">{{ app.salary || app.expectedSalary || '—' }}</td>
              <td>
                <div class="action-btn-group">
                  <button class="btn btn-ghost btn-sm" (click)="viewHistory(app)" title="View Stage History">
                    History
                  </button>
                  <button class="btn btn-ghost btn-sm text-danger" (click)="confirmDelete(app)" title="Delete Application">
                    ✕
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <!-- Add Application Modal (Canonical Centered Viewport Architecture) -->
    <div *ngIf="showAddModal" class="modal-backdrop" (click)="closeAddModal()">
      <div class="modal-dialog glass-panel" (click)="$event.stopPropagation()">
        <div class="modal-header">
          <div>
            <h2 class="modal-title">Track New Application</h2>
            <p class="modal-subtitle">Log application details, recruiter contacts, and scheduled interviews.</p>
          </div>
          <button class="btn-close" (click)="closeAddModal()" aria-label="Close dialog">✕</button>
        </div>

        <form [formGroup]="appForm" (ngSubmit)="submitApplication()" class="modal-form-wrapper">
          <div class="modal-body">
            <!-- Group 1: Application Information -->
            <div class="form-section">
              <h3 class="section-title">
                <span class="section-num">1</span> Application Information
              </h3>
              <div class="form-grid">
                <div class="form-group">
                  <label class="form-label" for="add-company">Company Name *</label>
                  <input id="add-company" type="text" class="form-control" formControlName="company" placeholder="e.g. Google, Atlassian, Stripe">
                  <div *ngIf="appForm.get('company')?.invalid && appForm.get('company')?.touched" class="form-error">
                    Company name is required.
                  </div>
                </div>

                <div class="form-group">
                  <label class="form-label" for="add-role">Role Title *</label>
                  <input id="add-role" type="text" class="form-control" formControlName="roleTitle" placeholder="e.g. Senior Java Backend Engineer">
                  <div *ngIf="appForm.get('roleTitle')?.invalid && appForm.get('roleTitle')?.touched" class="form-error">
                    Role title is required.
                  </div>
                </div>

                <div class="form-group">
                  <label class="form-label">Application Status</label>
                  <div class="stage-readonly-badge">
                    <span class="badge badge-applied font-mono">
                      <span class="status-dot up"></span> Applied
                    </span>
                    <span class="text-muted font-sm">(Default Status)</span>
                  </div>
                </div>

                <div class="form-group">
                  <label class="form-label" for="add-loc">Job Location</label>
                  <input id="add-loc" type="text" class="form-control" formControlName="jobLocation" placeholder="e.g. Remote / Bengaluru">
                </div>

                <div class="form-group">
                  <label class="form-label" for="add-salary">Target Compensation</label>
                  <input id="add-salary" type="text" class="form-control" formControlName="salary" placeholder="e.g. ₹45L Base + RSUs">
                </div>

                <div class="form-group">
                  <label class="form-label" for="add-app-date">Application Date</label>
                  <input id="add-app-date" type="date" class="form-control" formControlName="applicationDate">
                </div>
              </div>
            </div>

            <!-- Group 2: Associations -->
            <div class="form-section">
              <h3 class="section-title">
                <span class="section-num">2</span> Associations
              </h3>
              <div class="form-grid">
                <div class="form-group">
                  <label class="form-label" for="add-resume-select">Associated Resume</label>
                  <select id="add-resume-select" class="form-control" formControlName="resumeId">
                    <option [ngValue]="null">-- None --</option>
                    <option *ngFor="let r of resumes" [value]="r.id">{{ r.title }}</option>
                  </select>
                </div>

                <div class="form-group">
                  <label class="form-label" for="add-job-select">Associated Target Job</label>
                  <select id="add-job-select" class="form-control" formControlName="jobId">
                    <option [ngValue]="null">-- None --</option>
                    <option *ngFor="let j of jobs" [value]="j.id">{{ j.title }} ({{ j.company }})</option>
                  </select>
                </div>

                <div class="form-group full-width">
                  <label class="form-label" for="add-job-url">Job Posting URL</label>
                  <input id="add-job-url" type="url" class="form-control" formControlName="jobUrl" placeholder="https://careers.google.com/jobs/123">
                </div>
              </div>
            </div>

            <!-- Group 3: Notes & Insights -->
            <div class="form-section">
              <h3 class="section-title">
                <span class="section-num">3</span> Notes &amp; Insights
              </h3>
              <div class="form-group full-width">
                <label class="form-label" for="add-notes">Private Notes</label>
                <textarea id="add-notes" rows="3" class="form-control" formControlName="notes" placeholder="Notes on role requirements, salary expectations, tech stack questions..."></textarea>
              </div>
            </div>
          </div>

          <!-- Sticky Modal Footer -->
          <div class="modal-footer">
            <button type="button" class="btn btn-secondary" (click)="closeAddModal()" [disabled]="isSubmitting">Cancel</button>
            <button type="submit" class="btn btn-primary" [disabled]="appForm.invalid || isSubmitting">
              <span>{{ isSubmitting ? 'Saving to Pipeline...' : 'Save Application' }}</span>
            </button>
          </div>
        </form>
      </div>
    </div>

    <!-- History Modal -->
    <div *ngIf="selectedAppHistory" class="modal-backdrop" (click)="closeHistoryModal()">
      <div class="modal-dialog modal-lg glass-panel" (click)="$event.stopPropagation()">
        <div class="modal-header">
          <div>
            <span class="company-name">{{ selectedAppForHistory?.company }}</span>
            <h2 class="modal-title">Stage Progression History</h2>
          </div>
          <button class="btn-close" (click)="closeHistoryModal()" aria-label="Close dialog">✕</button>
        </div>

        <div class="modal-body">
          <div class="history-timeline">
            <div *ngIf="selectedAppHistory.length === 0" class="text-muted">
              No historical stage changes recorded yet.
            </div>
            <div *ngFor="let h of selectedAppHistory" class="timeline-item">
              <div class="timeline-dot"></div>
              <div class="timeline-content">
                <div class="timeline-header">
                  <span class="badge" [ngClass]="getStageBadgeClass(h.toStage)">{{ h.toStage }}</span>
                  <span class="timeline-date font-sm text-muted">{{ formatDate(h.changedAt) }}</span>
                </div>
                <p class="timeline-note" *ngIf="h.note">{{ h.note }}</p>
              </div>
            </div>
          </div>
        </div>

        <div class="modal-footer">
          <button type="button" class="btn btn-secondary" (click)="closeHistoryModal()">Close</button>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .applications-page {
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

    .header-actions {
      display: flex;
      gap: 12px;
      align-items: center;
    }

    .alert-banner {
      display: flex;
      align-items: center;
      gap: 12px;
      padding: 12px 18px;
      border-radius: var(--radius-md);
      font-size: 0.9rem;
    }

    .alert-banner.success {
      background: rgba(16, 185, 129, 0.15);
      border: 1px solid rgba(16, 185, 129, 0.35);
      color: #34d399;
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

    .filter-toolbar {
      padding: 16px;
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 16px;
      flex-wrap: wrap;
      border-radius: var(--radius-lg);
    }

    .search-input-wrap {
      flex: 1;
      min-width: 280px;
      display: flex;
      align-items: center;
      gap: 10px;
      background: var(--bg-input);
      border: 1px solid var(--border-medium);
      border-radius: var(--radius-md);
      padding: 8px 14px;
    }

    .search-input-wrap svg {
      color: var(--text-muted);
    }

    .search-input {
      width: 100%;
      background: transparent;
      border: none;
      outline: none;
      color: var(--text-primary);
      font-size: 0.925rem;
      font-family: var(--font-sans);
    }

    .clear-search-btn {
      background: none;
      border: none;
      color: var(--text-muted);
      cursor: pointer;
    }

    .filter-controls {
      display: flex;
      align-items: center;
      gap: 12px;
    }

    .filter-select {
      background: var(--bg-input);
      border: 1px solid var(--border-medium);
      color: var(--text-primary);
      font-size: 0.875rem;
      padding: 8px 12px;
      border-radius: var(--radius-md);
      outline: none;
    }

    .applications-table-wrap {
      overflow-x: auto;
      border-radius: var(--radius-lg);
    }

    .applications-table {
      width: 100%;
      border-collapse: collapse;
      text-align: left;
    }

    .applications-table th {
      padding: 14px 18px;
      font-size: 0.775rem;
      font-weight: 700;
      color: var(--text-muted);
      text-transform: uppercase;
      letter-spacing: 0.05em;
      border-bottom: 1px solid var(--border-medium);
      background: rgba(15, 23, 42, 0.4);
    }

    .applications-table td {
      padding: 16px 18px;
      border-bottom: 1px solid var(--border-subtle);
      font-size: 0.875rem;
      vertical-align: middle;
    }

    .company-cell {
      display: flex;
      flex-direction: column;
      gap: 2px;
    }

    .company-name {
      font-size: 0.95rem;
      color: var(--text-primary);
    }

    .role-sub {
      color: var(--primary-light);
      font-size: 0.825rem;
    }

    .loc-sub {
      font-size: 0.75rem;
    }

    .font-sm {
      font-size: 0.775rem;
    }

    .action-btn-group {
      display: flex;
      gap: 6px;
    }

    .badge-applied {
      background: rgba(99, 102, 241, 0.16);
      color: #a5b4fc;
      border: 1px solid rgba(99, 102, 241, 0.35);
      font-weight: 700;
      padding: 5px 12px;
      border-radius: var(--radius-pill);
      display: inline-flex;
      align-items: center;
      gap: 6px;
      letter-spacing: 0.03em;
      font-size: 0.8rem;
    }

    .portal-link-btn {
      display: inline-flex;
      align-items: center;
      gap: 5px;
      color: #38bdf8;
      text-decoration: none;
      font-size: 0.8rem;
      font-weight: 600;
      padding: 4px 10px;
      border-radius: var(--radius-sm);
      background: rgba(6, 182, 212, 0.1);
      border: 1px solid rgba(6, 182, 212, 0.25);
      transition: all var(--transition-fast);
    }

    .portal-link-btn:hover {
      background: rgba(6, 182, 212, 0.2);
      color: #7dd3fc;
      border-color: rgba(6, 182, 212, 0.4);
    }

    .stage-readonly-badge {
      display: inline-flex;
      align-items: center;
      gap: 10px;
      padding: 6px 12px;
      background: rgba(255, 255, 255, 0.03);
      border: 1px solid var(--border-subtle);
      border-radius: var(--radius-md);
      width: fit-content;
    }

    /* Modal Form Sections & Fields */
    .form-section {
      display: flex;
      flex-direction: column;
      gap: 12px;
      padding-bottom: 16px;
      border-bottom: 1px solid rgba(255, 255, 255, 0.05);
    }

    .form-section:last-child {
      border-bottom: none;
      padding-bottom: 0;
    }

    .section-title {
      font-size: 0.95rem;
      font-weight: 700;
      color: var(--text-primary);
      display: flex;
      align-items: center;
      gap: 8px;
      margin: 0;
    }

    .section-num {
      width: 22px;
      height: 22px;
      border-radius: 50%;
      background: rgba(99, 102, 241, 0.2);
      border: 1px solid rgba(99, 102, 241, 0.4);
      color: var(--primary-light);
      font-size: 0.75rem;
      display: flex;
      align-items: center;
      justify-content: center;
      font-weight: 800;
    }

    .form-grid {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 14px;
    }

    .full-width {
      grid-column: 1 / -1;
    }

    .form-group {
      display: flex;
      flex-direction: column;
      gap: 6px;
    }

    .form-error {
      color: #fb7185;
      font-size: 0.775rem;
    }

    /* History Timeline */
    .history-timeline {
      display: flex;
      flex-direction: column;
      gap: 16px;
      padding: 10px 0;
    }

    .timeline-item {
      display: flex;
      gap: 14px;
      position: relative;
    }

    .timeline-dot {
      width: 12px;
      height: 12px;
      border-radius: 50%;
      background: #6366f1;
      box-shadow: 0 0 10px rgba(99, 102, 241, 0.6);
      margin-top: 5px;
      flex-shrink: 0;
    }

    .timeline-content {
      flex: 1;
      display: flex;
      flex-direction: column;
      gap: 4px;
    }

    .timeline-header {
      display: flex;
      align-items: center;
      gap: 10px;
    }

    .timeline-note {
      font-size: 0.85rem;
      color: var(--text-secondary);
    }

    @media (max-width: 640px) {
      .form-grid {
        grid-template-columns: 1fr;
      }
    }
  `]
})
export class ApplicationsComponent implements OnInit, OnDestroy {
  private applicationService = inject(ApplicationService);
  private resumeService = inject(ResumeService);
  private jobService = inject(JobService);
  private fb = inject(FormBuilder);
  private cdr = inject(ChangeDetectorRef);
  private modalService = inject(ModalService);

  applications: ApplicationDto[] = [];
  resumes: Resume[] = [];
  jobs: Job[] = [];

  isLoading = false;
  loadError: string | null = null;
  successMessage: string | null = null;
  errorMessage: string | null = null;

  searchQuery = '';
  selectedStage = 'ALL';

  showAddModal = false;
  isSubmitting = false;

  selectedAppForHistory: ApplicationDto | null = null;
  selectedAppHistory: ApplicationHistoryDto[] | null = null;

  appForm: FormGroup = this.fb.group({
    company: ['', Validators.required],
    roleTitle: ['', Validators.required],
    stage: ['APPLIED', Validators.required],
    jobLocation: [''],
    salary: [''],
    applicationDate: [new Date().toISOString().split('T')[0]],
    recruiterName: [''],
    recruiterEmail: [''],
    nextStep: [''],
    followUpDate: [''],
    resumeId: [null],
    jobId: [null],
    jobUrl: [''],
    notes: ['']
  });

  ngOnInit(): void {
    this.loadApplications();
    this.loadResumesAndJobs();
  }

  loadApplications(): void {
    this.isLoading = true;
    this.loadError = null;
    this.cdr.markForCheck();

    this.applicationService.getApplications(this.selectedStage, this.searchQuery).subscribe({
      next: (data) => {
        this.applications = data;
        this.isLoading = false;
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.loadError = err.message || 'Failed to load applications from database.';
        this.isLoading = false;
        this.cdr.markForCheck();
      }
    });
  }

  loadResumesAndJobs(): void {
    this.resumeService.getResumes().subscribe({
      next: (data) => {
        this.resumes = data;
        this.cdr.markForCheck();
      }
    });
    this.jobService.getJobs().subscribe({
      next: (data) => {
        this.jobs = data;
        this.cdr.markForCheck();
      }
    });
  }

  onFilterChanged(): void {
    this.loadApplications();
  }

  @HostListener('window:keydown.escape')
  handleEscapeKey(): void {
    if (this.showAddModal) {
      this.closeAddModal();
    } else if (this.selectedAppHistory) {
      this.closeHistoryModal();
    }
  }

  ngOnDestroy(): void {
    this.modalService.forceUnlock();
  }

  resetFilters(): void {
    this.searchQuery = '';
    this.selectedStage = 'ALL';
    this.loadApplications();
  }

  openAddModal(): void {
    this.appForm.reset({
      stage: 'APPLIED',
      applicationDate: new Date().toISOString().split('T')[0],
      resumeId: null,
      jobId: null
    });
    this.modalService.lockScroll();
    this.showAddModal = true;
    this.cdr.markForCheck();
  }

  closeAddModal(): void {
    if (this.showAddModal) {
      this.showAddModal = false;
      this.modalService.unlockScroll();
    }
    this.isSubmitting = false;
    this.cdr.markForCheck();
  }

  closeHistoryModal(): void {
    if (this.selectedAppHistory) {
      this.selectedAppHistory = null;
      this.selectedAppForHistory = null;
      this.modalService.unlockScroll();
    }
    this.cdr.markForCheck();
  }

  submitApplication(): void {
    if (this.appForm.invalid) {
      this.appForm.markAllAsTouched();
      return;
    }

    this.isSubmitting = true;
    this.errorMessage = null;
    this.cdr.markForCheck();

    const val = this.appForm.value;
    const req: ApplicationCreateRequest = {
      ...val,
      company: val.company,
      companyName: val.company,
      roleTitle: val.roleTitle,
      jobTitle: val.roleTitle,
      salary: val.salary,
      expectedSalary: val.salary,
      stage: val.stage
    };

    this.applicationService.createApplication(req).subscribe({
      next: (created) => {
        this.isSubmitting = false;
        this.closeAddModal();
        const role = created.roleTitle || created.jobTitle || 'Role';
        const comp = created.company || created.companyName || 'Company';
        this.successMessage = `Application for ${role} at ${comp} added to pipeline!`;
        // Prepend immediately to local list
        this.applications = [created, ...this.applications.filter(a => a.id !== created.id)];
        this.cdr.markForCheck();
        setTimeout(() => {
          this.successMessage = null;
          this.cdr.markForCheck();
        }, 4000);
      },
      error: (err) => {
        this.isSubmitting = false;
        this.errorMessage = err.error?.message || err.message || 'Could not save application.';
        this.cdr.markForCheck();
      }
    });
  }

  formatDisplayDate(dateStr?: string): string {
    if (!dateStr) return '—';
    try {
      const d = new Date(dateStr);
      if (isNaN(d.getTime())) return dateStr;
      return d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
    } catch {
      return dateStr;
    }
  }

  viewHistory(app: ApplicationDto): void {
    this.selectedAppForHistory = app;
    this.applicationService.getApplicationHistory(app.id).subscribe({
      next: (hist) => {
        this.selectedAppHistory = hist;
        this.modalService.lockScroll();
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.errorMessage = err.error?.message || err.message || 'Could not load application history.';
        this.cdr.markForCheck();
      }
    });
  }

  confirmDelete(app: ApplicationDto): void {
    const role = app.roleTitle || app.jobTitle || 'Role';
    const comp = app.company || app.companyName || 'Company';
    if (confirm(`Remove application for ${role} at ${comp}?`)) {
      this.applicationService.deleteApplication(app.id).subscribe({
        next: () => {
          this.applications = this.applications.filter(a => a.id !== app.id);
          this.successMessage = 'Application deleted.';
          this.cdr.markForCheck();
          setTimeout(() => {
            this.successMessage = null;
            this.cdr.markForCheck();
          }, 3000);
        },
        error: (err) => {
          this.errorMessage = err.error?.message || err.message || 'Could not delete application.';
          this.cdr.markForCheck();
        }
      });
    }
  }

  getStageBadgeClass(stage: ApplicationStage): string {
    switch (stage) {
      case 'OFFER_RECEIVED': return 'badge-success';
      case 'TECHNICAL_INTERVIEW':
      case 'HR_INTERVIEW': return 'badge-primary';
      case 'RESUME_SCREENING':
      case 'ASSESSMENT': return 'badge-cyan';
      case 'APPLIED':
      case 'SAVED': return 'badge-warning';
      case 'REJECTED':
      case 'WITHDRAWN': return 'badge-danger';
      default: return 'badge-primary';
    }
  }

  formatDate(dateStr: string): string {
    if (!dateStr) return '';
    try {
      const d = new Date(dateStr);
      return d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric', hour: '2-digit', minute: '2-digit' });
    } catch {
      return dateStr;
    }
  }

  getSafeUrl(url?: string | null): string | null {
    if (!url || typeof url !== 'string') return null;
    const trimmed = url.trim().replace(/&amp;/g, '&');
    if (/^https?:\/\//i.test(trimmed)) {
      const lower = trimmed.toLowerCase();
      if (lower === 'https://careeriq.com/jobs' ||
          lower === 'http://careeriq.com/jobs' ||
          lower === 'https://remotive.com' ||
          lower === 'https://remotive.com/' ||
          lower === 'http://remotive.com' ||
          lower === 'https://www.adzuna.in' ||
          lower === 'https://www.adzuna.in/' ||
          lower === 'https://www.adzuna.com' ||
          lower === 'https://www.adzuna.com/' ||
          lower === 'https://api.adzuna.com') {
        return null;
      }
      return trimmed;
    }
    return null;
  }
}
