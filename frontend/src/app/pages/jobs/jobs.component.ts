import { Component, OnInit, OnDestroy, HostListener, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule, ReactiveFormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { JobService } from '../../core/services/job.service';
import { ResumeService } from '../../core/services/resume.service';
import { ModalService } from '../../core/services/modal.service';
import {
  Job,
  JobPosting,
  JobSearchCriteria,
  JobSearchResponse,
  JobProviderStatus,
  ParsedJobDescription,
  JobMatchAnalysisResult,
  JobRecommendation,
  MarketOverview,
  SkillDemandItem,
  JobSearchHistoryItem
} from '../../core/models/job.model';
import { Resume } from '../../core/models/resume.model';
import { EmptyStateComponent } from '../../shared/components/empty-state/empty-state.component';
import { LoadingStateComponent } from '../../shared/components/loading-state/loading-state.component';
import { ErrorStateComponent } from '../../shared/components/error-state/error-state.component';

type ActiveTab = 'discovery' | 'matching' | 'recommendations' | 'market' | 'saved';

@Component({
  selector: 'app-jobs',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    ReactiveFormsModule,
    EmptyStateComponent,
    LoadingStateComponent,
    ErrorStateComponent
  ],
  templateUrl: './jobs.component.html',
  styleUrls: ['./jobs.component.css']
})
export class JobsComponent implements OnInit, OnDestroy {
  private jobService = inject(JobService);
  private resumeService = inject(ResumeService);
  private modalService = inject(ModalService);
  private cdr = inject(ChangeDetectorRef);
  private router = inject(Router);

  // Active navigation tab
  activeTab: ActiveTab = 'discovery';

  // Modal Viewport & Background Scroll Locking Management via Canonical ModalService
  private lockBodyScroll(): void {
    this.modalService.lockScroll();
  }

  private unlockBodyScroll(): void {
    this.modalService.unlockScroll();
  }

  @HostListener('window:keydown.escape')
  handleEscapeKey(): void {
    if (this.showApplyModal) {
      this.closeApplyModal();
    } else if (this.showJobModal) {
      this.closeJobModal();
    } else if (this.showJobSelectModal) {
      this.closeJobSelectModal();
    } else if (this.showProviderModal) {
      this.closeProviderModal();
    }
  }

  openProviderModal(): void {
    this.lockBodyScroll();
    this.showProviderModal = true;
    this.cdr.markForCheck();
  }

  closeProviderModal(): void {
    this.showProviderModal = false;
    this.unlockBodyScroll();
    this.cdr.markForCheck();
  }

  ngOnDestroy(): void {
    this.modalService.forceUnlock();
  }

  // Provider Statuses
  providerStatuses: JobProviderStatus[] = [];
  showProviderModal = false;

  isProviderConfigured(providerId: string): boolean {
    if (!this.providerStatuses || this.providerStatuses.length === 0) return true;
    const match = this.providerStatuses.find(p => p.providerId.toLowerCase() === providerId.toLowerCase());
    return match ? match.configured : true;
  }

  // Resumes list for matching & recommendations
  userResumes: Resume[] = [];
  selectedResumeId: number | null = null;

  // --- 1. Job Discovery ---
  searchQuery = '';
  searchLocation = 'India';
  searchCountry = 'in';
  searchArrangement = 'ALL';
  searchEmploymentType = 'ALL';
  searchExperienceLevel = 'ALL';
  searchProvider = 'all';
  currentPage = 1;
  pageSize = 12;

  indianTechHubs = [
    { label: 'India (All)', location: 'India' },
    { label: 'Bengaluru', location: 'Bengaluru' },
    { label: 'Hyderabad', location: 'Hyderabad' },
    { label: 'Chennai', location: 'Chennai' },
    { label: 'Mumbai', location: 'Mumbai' },
    { label: 'Pune', location: 'Pune' },
    { label: 'Delhi NCR', location: 'Delhi' },
    { label: 'Worldwide Remote', location: 'Worldwide' }
  ];

  liveJobs: JobPosting[] = [];
  totalResults = 0;
  totalPages = 1;
  providerAttribution = 'CareerIQ Live Feeds';
  isLiveFeed = false;
  lastVerifiedAt: string | null = null;
  searchHistory: JobSearchHistoryItem[] = [];

  isLoadingDiscovery = false;
  discoveryError: string | null = null;

  // Selected Job for Details / AI Analysis Modal
  selectedJob: JobPosting | null = null;
  parsedJd: ParsedJobDescription | null = null;
  isLoadingAiParse = false;
  showJobModal = false;

  // Apply Modal
  showApplyModal = false;
  applyTargetJob: JobPosting | null = null;
  applyNotes = '';
  applyExpectedSalary = '';
  isApplying = false;
  fallbackApplicationUrl: string | null = null;

  // --- 2. AI Resume Matching ---
  matchJobId: number | null = null;
  matchTargetJob: JobPosting | null = null;
  adHocTitle = '';
  adHocCompany = '';
  adHocDescription = '';
  isAdHocMode = false;
  matchResult: JobMatchAnalysisResult | null = null;
  matchHistory: JobMatchAnalysisResult[] = [];
  isLoadingMatch = false;
  matchError: string | null = null;

  // --- 3. Smart Recommendations ---
  recommendations: JobRecommendation[] = [];
  isLoadingRecommendations = false;
  recommendationsError: string | null = null;

  // --- 4. Live Market Intelligence ---
  marketOverview: MarketOverview | null = null;
  topSkillsList: SkillDemandItem[] = [];
  isLoadingMarket = false;
  marketError: string | null = null;

  // --- 5. Saved Jobs ---
  savedJobs: Job[] = [];
  savedJobKeys = new Set<string>();
  isLoadingSaved = false;

  // --- 6. Live Job Selection Modal for Matching ---
  showJobSelectModal = false;
  jobSelectSearchQuery = '';

  // Global alerts
  successMessage: string | null = null;
  errorMessage: string | null = null;

  ngOnInit(): void {
    this.loadProviderStatuses();
    this.loadUserResumes();
    this.loadSavedJobs();
    this.executeSearch(1);
    this.loadSearchHistory();
  }

  getJobKey(title?: string, company?: string): string {
    return `${(title || '').trim().toLowerCase()}|${(company || '').trim().toLowerCase()}`;
  }

  isJobSaved(job?: { title?: string; company?: string; isSaved?: boolean } | null): boolean {
    if (!job) return false;
    const key = this.getJobKey(job.title, job.company);
    return this.savedJobKeys.has(key) || !!job.isSaved;
  }

  openJobSelectModal(): void {
    this.jobSelectSearchQuery = '';
    this.lockBodyScroll();
    this.showJobSelectModal = true;
    if (!this.liveJobs || this.liveJobs.length === 0) {
      this.executeSearch(1);
    }
    this.cdr.markForCheck();
  }

  closeJobSelectModal(): void {
    this.showJobSelectModal = false;
    this.unlockBodyScroll();
    this.cdr.markForCheck();
  }

  get filteredModalJobs(): JobPosting[] {
    if (!this.liveJobs) return [];
    if (!this.jobSelectSearchQuery || !this.jobSelectSearchQuery.trim()) {
      return this.liveJobs;
    }
    const q = this.jobSelectSearchQuery.toLowerCase().trim();
    return this.liveJobs.filter(j =>
      (j.title && j.title.toLowerCase().includes(q)) ||
      (j.company && j.company.toLowerCase().includes(q)) ||
      (j.location && j.location.toLowerCase().includes(q)) ||
      (j.requiredSkills && j.requiredSkills.some(s => s.toLowerCase().includes(q)))
    );
  }

  selectJobForMatch(job: JobPosting): void {
    this.matchTargetJob = job;
    this.isAdHocMode = false;
    this.closeJobSelectModal();
    this.matchError = null;
    this.cdr.markForCheck();
  }

  setTab(tab: ActiveTab): void {
    this.activeTab = tab;
    this.clearAlerts();

    if (tab === 'recommendations' && this.recommendations.length === 0) {
      this.loadRecommendations();
    } else if (tab === 'market' && !this.marketOverview) {
      this.loadMarketIntelligence();
    } else if (tab === 'saved') {
      this.loadSavedJobs();
    } else if (tab === 'matching' && this.matchHistory.length === 0) {
      this.loadMatchHistory();
    }
  }

  // =========================================================================
  // PROVIDER STATUSES
  // =========================================================================

  loadProviderStatuses(): void {
    this.jobService.getProviderStatuses().subscribe({
      next: (statuses) => {
        this.providerStatuses = statuses;
        this.cdr.markForCheck();
      },
      error: (err) => {
        console.warn('Could not fetch provider statuses', err);
      }
    });
  }

  // =========================================================================
  // USER RESUMES
  // =========================================================================

  loadUserResumes(): void {
    this.resumeService.getResumes().subscribe({
      next: (resumes) => {
        this.userResumes = resumes;
        if (resumes.length > 0) {
          if (!this.selectedResumeId || !resumes.some(r => r.id === this.selectedResumeId)) {
            this.selectedResumeId = resumes[0].id;
          }
        } else {
          this.selectedResumeId = null;
        }
        this.cdr.markForCheck();
      },
      error: (err) => {
        console.warn('Could not load user resumes', err);
      }
    });
  }

  // =========================================================================
  // 1. LIVE JOB DISCOVERY & SEARCH
  // =========================================================================

  onSearchSubmit(): void {
    this.currentPage = 1;
    this.executeSearch(1);
  }

  selectHub(hubLocation: string): void {
    this.searchLocation = hubLocation;
    this.currentPage = 1;
    this.executeSearch(1);
  }

  executeSearch(page: number): void {
    this.isLoadingDiscovery = true;
    this.discoveryError = null;
    this.currentPage = page;

    const criteria: JobSearchCriteria = {
      query: this.searchQuery,
      location: this.searchLocation,
      country: this.searchCountry,
      workArrangement: this.searchArrangement,
      employmentType: this.searchEmploymentType,
      experienceLevel: this.searchExperienceLevel,
      providerId: this.searchProvider,
      page: this.currentPage,
      limit: this.pageSize
    };

    this.jobService.searchLiveJobs(criteria).subscribe({
      next: (resp: JobSearchResponse) => {
        this.liveJobs = resp.jobs || [];
        this.totalResults = resp.totalResults;
        this.totalPages = resp.totalPages > 0 ? resp.totalPages : 1;
        this.providerAttribution = resp.providerAttribution;
        this.isLiveFeed = resp.isLiveFeed;
        this.lastVerifiedAt = resp.lastVerifiedAt;
        this.isLoadingDiscovery = false;
        this.loadSearchHistory();
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isLoadingDiscovery = false;
        this.liveJobs = [];
        this.totalResults = 0;

        let errorMsg = 'Failed to retrieve live job listings. Please check connection.';
        if (err.status === 0) {
          errorMsg = 'Backend connection unavailable. Please verify the CareerIQ server is running.';
        } else if (err.status === 401) {
          errorMsg = 'Authentication required. Please sign in to search and discover live jobs.';
        } else if (err.error?.message) {
          errorMsg = err.error.message;
        } else if (err.status === 408 || err.status === 504) {
          errorMsg = 'Request timed out while contacting live job provider. Please try again.';
        } else if (err.status === 429) {
          errorMsg = 'Rate limit reached on job provider feed. Please wait a moment before searching again.';
        } else if (err.status === 502 || err.status === 503) {
          errorMsg = 'Live job provider is temporarily unavailable or undergoing maintenance. Please retry shortly.';
        }

        this.discoveryError = errorMsg;
        this.cdr.markForCheck();
      }
    });
  }

  onFilterChange(): void {
    this.currentPage = 1;
    this.executeSearch(1);
  }

  resetFilters(): void {
    this.searchQuery = '';
    this.searchLocation = 'India';
    this.searchCountry = 'in';
    this.searchArrangement = 'ALL';
    this.searchEmploymentType = 'ALL';
    this.searchExperienceLevel = 'ALL';
    this.searchProvider = 'all';
    this.currentPage = 1;
    this.executeSearch(1);
  }

  loadSearchHistory(): void {
    this.jobService.getSearchHistory(0, 8).subscribe({
      next: (history) => {
        this.searchHistory = history;
        this.cdr.markForCheck();
      },
      error: () => {}
    });
  }

  applySearchHistory(item: JobSearchHistoryItem): void {
    if (item.query) this.searchQuery = item.query;
    if (item.location) this.searchLocation = item.location;
    if (item.workArrangement) this.searchArrangement = item.workArrangement;
    if (item.providerUsed) this.searchProvider = item.providerUsed;
    this.executeSearch(1);
  }

  openJobModal(job: JobPosting): void {
    this.selectedJob = job;
    this.parsedJd = null;
    this.lockBodyScroll();
    this.showJobModal = true;
    this.cdr.markForCheck();

    // Trigger AI parsing for structured requirements
    if (job.description && job.description.length > 30) {
      this.isLoadingAiParse = true;
      if (job.id) {
        this.jobService.analyzeJob(job.id).subscribe({
          next: (parsed) => {
            this.parsedJd = parsed;
            this.isLoadingAiParse = false;
            this.cdr.markForCheck();
          },
          error: () => {
            this.isLoadingAiParse = false;
            this.cdr.markForCheck();
          }
        });
      } else {
        this.jobService.parseRawDescription({
          title: job.title,
          company: job.company,
          description: job.description
        }).subscribe({
          next: (parsed) => {
            this.parsedJd = parsed;
            this.isLoadingAiParse = false;
            this.cdr.markForCheck();
          },
          error: () => {
            this.isLoadingAiParse = false;
            this.cdr.markForCheck();
          }
        });
      }
    }
  }

  closeJobModal(): void {
    this.showJobModal = false;
    this.selectedJob = null;
    this.parsedJd = null;
    this.unlockBodyScroll();
    this.cdr.markForCheck();
  }

  // =========================================================================
  // 2. RESUME MATCHING & SKILL GAP ANALYSIS
  // =========================================================================

  startMatchForJob(job: JobPosting): void {
    this.matchTargetJob = job;
    this.isAdHocMode = false;
    this.setTab('matching');
    this.runMatch();
  }

  runMatch(): void {
    if (!this.selectedResumeId) {
      if (this.userResumes && this.userResumes.length > 0) {
        this.selectedResumeId = this.userResumes[0].id;
      } else {
        this.matchError = 'Please upload or select an active resume first to run match analysis.';
        this.isLoadingMatch = false;
        this.cdr.markForCheck();
        return;
      }
    }

    const resumeIdNum = Number(this.selectedResumeId);
    if (!resumeIdNum || isNaN(resumeIdNum)) {
      this.matchError = 'Invalid resume selection. Please choose a valid resume.';
      this.isLoadingMatch = false;
      this.cdr.markForCheck();
      return;
    }

    this.isLoadingMatch = true;
    this.matchError = null;
    this.matchResult = null;

    if (this.isAdHocMode) {
      if (!this.adHocDescription || !this.adHocDescription.trim()) {
        this.matchError = 'Please paste a job description.';
        this.isLoadingMatch = false;
        this.cdr.markForCheck();
        return;
      }
      this.jobService.matchResumeWithDescription({
        resumeId: resumeIdNum,
        targetTitle: this.adHocTitle || 'Target Position',
        company: this.adHocCompany || 'Employer',
        description: this.adHocDescription.trim()
      }).subscribe({
        next: (result) => {
          this.matchResult = result;
          this.isLoadingMatch = false;
          this.loadMatchHistory();
          this.cdr.markForCheck();
        },
        error: (err) => {
          this.matchError = 'Failed to analyze job match: ' + (err.error?.message || err.message);
          this.isLoadingMatch = false;
          this.cdr.markForCheck();
        }
      });
    } else if (this.matchTargetJob) {
      if (this.matchTargetJob.id) {
        this.jobService.matchResumeWithJob(this.matchTargetJob.id, resumeIdNum).subscribe({
          next: (result) => {
            this.matchResult = result;
            this.isLoadingMatch = false;
            this.loadMatchHistory();
            this.cdr.markForCheck();
          },
          error: (err) => {
            this.matchError = 'Match failed: ' + (err.error?.message || err.message);
            this.isLoadingMatch = false;
            this.cdr.markForCheck();
          }
        });
      } else {
        // External job without persistent ID yet, match via description
        const desc = (this.matchTargetJob.description && this.matchTargetJob.description.trim())
          ? this.matchTargetJob.description
          : `${this.matchTargetJob.title} position at ${this.matchTargetJob.company}. Requirements: ${(this.matchTargetJob.requiredSkills || []).join(', ')}`;

        this.jobService.matchResumeWithDescription({
          resumeId: resumeIdNum,
          targetTitle: this.matchTargetJob.title,
          company: this.matchTargetJob.company,
          description: desc
        }).subscribe({
          next: (result) => {
            this.matchResult = result;
            this.isLoadingMatch = false;
            this.loadMatchHistory();
            this.cdr.markForCheck();
          },
          error: (err) => {
            this.matchError = 'Match failed: ' + (err.error?.message || err.message);
            this.isLoadingMatch = false;
            this.cdr.markForCheck();
          }
        });
      }
    } else {
      this.isLoadingMatch = false;
      this.matchError = 'No job selected. Click "Select Live Job" to browse open vacancies, or switch to "Paste Job Description" mode.';
      this.cdr.markForCheck();
    }
  }

  loadMatchHistory(): void {
    this.jobService.getMatchHistory(0, 5).subscribe({
      next: (history) => {
        this.matchHistory = history;
        this.cdr.markForCheck();
      },
      error: () => {}
    });
  }

  viewHistoricalMatch(hist: JobMatchAnalysisResult): void {
    this.matchResult = hist;
    this.cdr.markForCheck();
  }

  // =========================================================================
  // 3. SMART RECOMMENDATIONS
  // =========================================================================

  loadRecommendations(): void {
    this.isLoadingRecommendations = true;
    this.recommendationsError = null;

    this.jobService.getRecommendations(this.selectedResumeId || undefined, 15).subscribe({
      next: (recs) => {
        this.recommendations = recs;
        this.isLoadingRecommendations = false;
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isLoadingRecommendations = false;
        this.recommendationsError = 'Could not generate recommendations: ' + (err.error?.message || err.message);
        this.cdr.markForCheck();
      }
    });
  }

  // =========================================================================
  // 4. LIVE MARKET INTELLIGENCE
  // =========================================================================

  loadMarketIntelligence(): void {
    this.isLoadingMarket = true;
    this.marketError = null;

    this.jobService.getMarketOverview().subscribe({
      next: (overview) => {
        this.marketOverview = overview;
        this.isLoadingMarket = false;
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isLoadingMarket = false;
        this.marketError = 'Failed to load market analytics: ' + (err.error?.message || err.message);
        this.cdr.markForCheck();
      }
    });

    this.jobService.getMarketSkills().subscribe({
      next: (skills) => {
        this.topSkillsList = skills;
        this.cdr.markForCheck();
      },
      error: () => {}
    });
  }

  // =========================================================================
  // 5. SAVED JOBS & APPLICATIONS
  // =========================================================================

  loadSavedJobs(): void {
    this.isLoadingSaved = true;
    this.jobService.getSavedJobs().subscribe({
      next: (jobs) => {
        this.savedJobs = jobs || [];
        this.savedJobKeys = new Set(this.savedJobs.map(j => this.getJobKey(j.title, j.company)));
        if (this.liveJobs) {
          for (const lj of this.liveJobs) {
            (lj as any).isSaved = this.isJobSaved(lj);
          }
        }
        this.isLoadingSaved = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.isLoadingSaved = false;
        this.cdr.markForCheck();
      }
    });
  }

  toggleSavePosting(job: JobPosting): void {
    this.jobService.toggleSavePosting(job).subscribe({
      next: (res) => {
        const key = this.getJobKey(job.title, job.company);
        if (res.saved) {
          this.savedJobKeys.add(key);
          (job as any).isSaved = true;
        } else {
          this.savedJobKeys.delete(key);
          (job as any).isSaved = false;
        }
        if (res.jobId) {
          (job as any).id = res.jobId;
        }
        this.showSuccess(res.message);
        this.loadSavedJobs();
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.errorMessage = 'Failed to update bookmark: ' + (err.error?.message || err.message);
        this.cdr.markForCheck();
      }
    });
  }

  toggleSaveSavedJob(job: Job): void {
    if (job.id) {
      this.jobService.unsaveJob(job.id).subscribe({
        next: () => {
          const key = this.getJobKey(job.title, job.company);
          this.savedJobKeys.delete(key);
          this.savedJobs = this.savedJobs.filter(j => j.id !== job.id);
          const found = this.liveJobs.find(j => this.getJobKey(j.title, j.company) === key);
          if (found) {
            (found as any).isSaved = false;
          }
          this.showSuccess(`Removed "${job.title}" from saved jobs.`);
          this.cdr.markForCheck();
        },
        error: () => {
          this.errorMessage = 'Failed to remove job from saved list.';
          this.cdr.markForCheck();
        }
      });
    }
  }

  openApplyModalForSavedJob(job: Job): void {
    const posting: JobPosting = {
      id: job.id,
      externalJobId: job.externalJobId || String(job.id),
      providerName: job.providerName || 'Local',
      title: job.title,
      company: job.company,
      location: job.location || 'Remote',
      workArrangement: job.workArrangement || 'REMOTE',
      employmentType: job.employmentType || 'Full-time',
      experienceLevel: job.experienceLevel || 'Mid-Senior',
      salaryRange: job.salaryRange,
      description: job.description,
      requiredSkills: job.requiredSkills ? job.requiredSkills.split(',').map(s => s.trim()) : [],
      preferredSkills: job.preferredSkills ? job.preferredSkills.split(',').map(s => s.trim()) : [],
      applicationUrl: job.applicationUrl || job.canonicalUrl,
      canonicalUrl: job.canonicalUrl || job.applicationUrl,
      status: 'ACTIVE',
      isSaved: true,
      isApplied: false
    };
    this.openApplyModal(posting);
  }

  startMatchForSavedJob(job: Job): void {
    this.matchTargetJob = {
      id: job.id,
      externalJobId: job.externalJobId || String(job.id),
      providerName: job.providerName || 'Local',
      title: job.title,
      company: job.company,
      location: job.location || 'Remote',
      workArrangement: job.workArrangement || 'REMOTE',
      employmentType: job.employmentType || 'Full-time',
      experienceLevel: job.experienceLevel || 'Mid-Senior',
      description: job.description,
      requiredSkills: job.requiredSkills ? job.requiredSkills.split(',').map(s => s.trim()) : [],
      preferredSkills: job.preferredSkills ? job.preferredSkills.split(',').map(s => s.trim()) : [],
      status: 'ACTIVE',
      isSaved: true,
      isApplied: false
    };
    this.isAdHocMode = false;
    this.setTab('matching');
    this.runMatch();
  }

  startMatchForRecommendation(rec: JobRecommendation): void {
    this.matchTargetJob = {
      id: rec.jobId,
      externalJobId: String(rec.jobId || ''),
      providerName: rec.providerName || 'Local',
      title: rec.title,
      company: rec.company,
      location: rec.location || 'Remote',
      workArrangement: rec.workArrangement || 'REMOTE',
      employmentType: 'Full-time',
      experienceLevel: 'Mid-Senior',
      description: `${rec.title} at ${rec.company}. Required skills: ${rec.matchingSkills.concat(rec.criticalMissingSkills).join(', ')}`,
      requiredSkills: rec.matchingSkills,
      preferredSkills: rec.criticalMissingSkills,
      applicationUrl: rec.applicationUrl,
      canonicalUrl: rec.applicationUrl,
      status: 'ACTIVE',
      isSaved: false,
      isApplied: false
    };
    this.isAdHocMode = false;
    this.setTab('matching');
    this.runMatch();
  }

  openApplyModal(job: JobPosting): void {
    this.applyTargetJob = job;
    this.applyNotes = `Applied to ${job.title} at ${job.company} via CareerIQ.`;
    this.applyExpectedSalary = job.salaryRange || '';
    this.lockBodyScroll();
    this.showApplyModal = true;
    this.cdr.markForCheck();
  }

  closeApplyModal(): void {
    this.showApplyModal = false;
    this.applyTargetJob = null;
    this.unlockBodyScroll();
    this.cdr.markForCheck();
  }

  submitApplication(): void {
    if (!this.applyTargetJob) return;

    const target = this.applyTargetJob;
    const rawTargetUrl = target.applicationUrl || target.canonicalUrl;
    const safeTargetUrl = this.getSafeUrl(rawTargetUrl);

    if (!this.selectedResumeId && this.userResumes && this.userResumes.length > 0) {
      this.selectedResumeId = this.userResumes[0].id;
    }

    // Step 1: Open popup window synchronously on the user gesture click ONLY if authentic external URL exists
    let popupWindow: Window | null = null;
    if (safeTargetUrl) {
      try {
        popupWindow = window.open('about:blank', '_blank');
      } catch (e) {
        console.warn('Popup blocked by browser', e);
      }
    }

    this.isApplying = true;
    this.fallbackApplicationUrl = null;

    const resumeIdNum = this.selectedResumeId ? Number(this.selectedResumeId) : undefined;

    this.jobService.applyForPosting({
      posting: target,
      resumeId: resumeIdNum,
      expectedSalary: this.applyExpectedSalary,
      notes: this.applyNotes
    }).subscribe({
      next: (app) => {
        this.isApplying = false;
        (target as any).isApplied = true;

        const resolvedAppUrl = this.getSafeUrl(app?.jobUrl);
        const finalUrl = resolvedAppUrl || safeTargetUrl;

        // Navigate popup or prompt fallback
        if (finalUrl) {
          if (popupWindow && !popupWindow.closed) {
            popupWindow.location.href = finalUrl;
          } else {
            this.fallbackApplicationUrl = finalUrl;
          }
          this.showSuccess(`Application for "${target.title}" saved to your pipeline. Portal opened in a new tab.`);
        } else {
          if (popupWindow && !popupWindow.closed) {
            popupWindow.close();
          }
          this.showSuccess(`Application for "${target.title}" saved to your pipeline. Note: Direct external application portal link is unavailable for this vacancy.`);
        }

        this.closeApplyModal();
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isApplying = false;
        if (popupWindow && !popupWindow.closed) {
          popupWindow.close();
        }
        this.errorMessage = 'Failed to submit application: ' + (err.error?.message || err.message);
        this.cdr.markForCheck();
      }
    });
  }

  // =========================================================================
  // UTILITIES & HELPERS
  // =========================================================================

  getScoreBadgeClass(score: number): string {
    if (score >= 80) return 'badge-success';
    if (score >= 65) return 'badge-info';
    if (score >= 50) return 'badge-warning';
    return 'badge-danger';
  }

  getRecommendationBadgeClass(cat: string): string {
    switch (cat) {
      case 'STRONG_MATCH': return 'badge-success';
      case 'GOOD_MATCH': return 'badge-info';
      case 'POTENTIAL_MATCH': return 'badge-warning';
      default: return 'badge-muted';
    }
  }

  formatRelativeTime(isoString?: string): string {
    if (!isoString) return 'Recently verified';
    try {
      const date = new Date(isoString);
      const now = new Date();
      const diffMs = now.getTime() - date.getTime();
      const diffHours = Math.floor(diffMs / (1000 * 60 * 60));
      if (diffHours < 1) return 'Just verified';
      if (diffHours < 24) return `${diffHours}h ago`;
      const diffDays = Math.floor(diffHours / 24);
      if (diffDays === 1) return 'Yesterday';
      return `${diffDays}d ago`;
    } catch {
      return 'Recently verified';
    }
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

  getEligibilityBadge(job: { location?: string; workArrangement?: string; eligibilityBadge?: string }): string {
    if (job.eligibilityBadge) return job.eligibilityBadge;
    const loc = (job.location || '').toLowerCase();
    const arr = (job.workArrangement || '').toUpperCase();

    if (loc.includes('india') || loc.includes('bengaluru') || loc.includes('bangalore')
        || loc.includes('hyderabad') || loc.includes('chennai') || loc.includes('mumbai')
        || loc.includes('pune') || loc.includes('delhi') || loc.includes('noida')
        || loc.includes('gurgaon') || loc.includes('telangana') || loc.includes('andhra')
        || loc.includes('karnataka')) {
      if (arr === 'REMOTE' || loc.includes('remote')) {
        return 'Remote — India Eligible';
      }
      return 'India Only';
    }
    if (loc.includes('worldwide') || loc.includes('anywhere') || loc.includes('global') || loc.includes('apac')) {
      return 'Worldwide';
    }
    if (loc.includes('usa') || loc.includes('us only') || loc.includes('united states') || loc.includes('u.s.')) {
      return 'USA Only';
    }
    if (arr === 'REMOTE' || loc.includes('remote')) {
      return 'Remote — India Eligible';
    }
    return 'Location Restricted';
  }

  getEligibilityBadgeClass(job: { location?: string; workArrangement?: string; eligibilityBadge?: string }): string {
    const badge = this.getEligibilityBadge(job);
    switch (badge) {
      case 'India Only': return 'badge-india-only';
      case 'Remote — India Eligible': return 'badge-india-eligible';
      case 'Worldwide': return 'badge-worldwide';
      case 'USA Only': return 'badge-usa-only';
      default: return 'badge-restricted';
    }
  }

  private clearAlerts(): void {
    this.successMessage = null;
    this.errorMessage = null;
  }
}
