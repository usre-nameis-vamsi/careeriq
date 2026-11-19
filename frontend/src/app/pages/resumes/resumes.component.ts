import { Component, OnInit, OnDestroy, HostListener, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { ResumeService } from '../../core/services/resume.service';
import { ResumeIntelligenceService } from '../../core/services/resume-intelligence.service';
import { JobService } from '../../core/services/job.service';
import { ModalService } from '../../core/services/modal.service';
import { Resume, ResumeDetail, ExtractionStatus } from '../../core/models/resume.model';
import { Job } from '../../core/models/job.model';
import {
  AtsScoreBreakdown,
  JobMatchResponse,
  OptimizationSuggestion,
  ResumeAnalysisResponse,
  ResumeIntelligenceSummary,
  SkillGapResponse
} from '../../core/models/resume-intelligence.model';
import { EmptyStateComponent } from '../../shared/components/empty-state/empty-state.component';
import { LoadingStateComponent } from '../../shared/components/loading-state/loading-state.component';
import { ErrorStateComponent } from '../../shared/components/error-state/error-state.component';

@Component({
  selector: 'app-resumes',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    FormsModule,
    EmptyStateComponent,
    LoadingStateComponent,
    ErrorStateComponent
  ],
  templateUrl: './resumes.component.html',
  styleUrl: './resumes.component.css'
})
export class ResumesComponent implements OnInit, OnDestroy {
  private resumeService = inject(ResumeService);
  private intelligenceService = inject(ResumeIntelligenceService);
  private jobService = inject(JobService);
  private fb = inject(FormBuilder);
  private cdr = inject(ChangeDetectorRef);
  private modalService = inject(ModalService);

  resumes: Resume[] = [];
  isLoading = false;
  isLoadingDetail = false;
  loadError: string | null = null;
  successMessage: string | null = null;
  errorMessage: string | null = null;

  // Filter & Search
  searchQuery = '';
  statusFilter: ExtractionStatus | '' = '';

  // Modals
  showCreateModal = false;
  selectedDetailResume: ResumeDetail | null = null;
  editingResume: Resume | null = null;
  attachFileTargetResume: Resume | null = null;
  resumeToDelete: Resume | null = null;

  // Upload & parse in Create Modal
  selectedFile: File | null = null;
  isDraggingOver = false;
  isParsingFile = false;
  parsePreviewSuccessMessage: string | null = null;
  isSubmitting = false;

  // Attach file modal state
  attachFileToUpload: File | null = null;
  copyBtnText = 'Copy Text';

  // Forms
  resumeForm: FormGroup;
  editForm: FormGroup;

  // =========================================================================
  // AI RESUME INTELLIGENCE & ATS WORKSPACE STATE (Phase 4.2)
  // =========================================================================
  selectedIntelligenceResume: Resume | null = null;
  activeIntelligenceTab: 'ats' | 'skills' | 'matching' | 'optimization' | 'history' = 'ats';
  currentSummary: ResumeIntelligenceSummary | null = null;
  currentAnalysis: ResumeAnalysisResponse | null = null;
  isRunningAnalysis = false;
  analysisProgressStep = 0;
  analysisProgressMessage = '';

  // Job matching
  availableJobs: Job[] = [];
  selectedJobId: number | null = null;
  customJdText = '';
  currentJobMatch: JobMatchResponse | null = null;
  isMatchingJob = false;

  // Skill gaps
  currentSkillGaps: SkillGapResponse | null = null;
  isLoadingSkillGaps = false;

  // Optimization rewrites
  optimizationSuggestions: OptimizationSuggestion[] = [];
  isGeneratingOptimizations = false;
  optimizationFocusArea = 'IMPACT';

  // Analysis History
  historicalAnalyses: ResumeAnalysisResponse[] = [];
  isLoadingHistory = false;

  get activeBreakdown(): AtsScoreBreakdown | null {
    return this.currentAnalysis?.atsBreakdown ?? this.currentSummary?.latestAtsBreakdown ?? null;
  }

  get activeScore(): number | null {
    return this.currentAnalysis?.overallAtsScore ?? this.currentSummary?.latestOverallAtsScore ?? null;
  }

  constructor() {
    this.resumeForm = this.fb.group({
      title: ['', [Validators.required, Validators.minLength(3)]],
      candidateName: ['', Validators.required],
      candidateEmail: ['', [Validators.required, Validators.email]],
      candidatePhone: [''],
      targetRole: ['', Validators.required],
      experienceYears: [0, [Validators.required, Validators.min(0)]],
      skills: ['', Validators.required],
      education: [''],
      summary: ['']
    });

    this.editForm = this.fb.group({
      title: ['', [Validators.required, Validators.minLength(3)]],
      candidateName: ['', Validators.required],
      candidateEmail: ['', [Validators.required, Validators.email]],
      candidatePhone: [''],
      targetRole: ['', Validators.required],
      experienceYears: [0, [Validators.required, Validators.min(0)]],
      skills: ['', Validators.required],
      education: [''],
      summary: ['']
    });
  }

  ngOnInit(): void {
    this.loadResumes();
  }

  loadResumes(): void {
    this.isLoading = true;
    this.loadError = null;
    this.cdr.markForCheck();

    this.resumeService.getResumes(this.searchQuery, this.statusFilter).subscribe({
      next: (data) => {
        this.resumes = data;
        this.isLoading = false;
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isLoading = false;
        this.loadError = err.error?.message || 'Could not connect to CareerIQ backend. Ensure the backend service is running.';
        this.cdr.markForCheck();
      }
    });
  }

  onFilterChanged(): void {
    this.loadResumes();
  }

  clearFilters(): void {
    this.searchQuery = '';
    this.statusFilter = '';
    this.loadResumes();
  }

  // =========================================================================
  // AI RESUME INTELLIGENCE WORKSPACE ACTIONS
  // =========================================================================
  openIntelligenceWorkspace(resume: Resume): void {
    this.modalService.lockScroll();
    this.selectedIntelligenceResume = resume;
    this.activeIntelligenceTab = 'ats';
    this.currentSummary = null;
    this.currentAnalysis = null;
    this.currentJobMatch = null;
    this.currentSkillGaps = null;
    this.optimizationSuggestions = [];
    this.cdr.markForCheck();

    // 1. Fetch available jobs for dropdown
    this.jobService.getJobs().subscribe({
      next: (jobs) => {
        this.availableJobs = jobs;
        this.cdr.markForCheck();
      },
      error: () => {}
    });

    // 2. Fetch high-level summary
    this.intelligenceService.getResumeSummary(resume.id).subscribe({
      next: (summary) => {
        this.currentSummary = summary;
        this.cdr.markForCheck();

        // 3. If previous analyses exist, fetch the latest one
        if (summary.totalAnalysesCount > 0) {
          this.loadLatestAnalysis(resume.id);
        }
      },
      error: (err) => {
        this.errorMessage = err.message || 'Could not load resume intelligence summary. You can still run a fresh analysis below.';
        this.cdr.markForCheck();
      }
    });
  }

  closeIntelligenceWorkspace(): void {
    if (this.selectedIntelligenceResume) {
      this.selectedIntelligenceResume = null;
      this.modalService.unlockScroll();
    }
    this.currentSummary = null;
    this.currentAnalysis = null;
    this.cdr.markForCheck();
  }

  loadLatestAnalysis(resumeId: number): void {
    this.intelligenceService.listAnalyses(resumeId, 0, 1).subscribe({
      next: (res) => {
        if (res.content && res.content.length > 0) {
          this.currentAnalysis = res.content[0];
          this.optimizationSuggestions = this.currentAnalysis.optimizationSuggestions || [];
          this.cdr.markForCheck();
        }
      },
      error: () => {}
    });
  }

  runFullAnalysis(mode: 'GENERAL' | 'TARGET_ROLE' | 'SPECIFIC_JOB' = 'GENERAL'): void {
    if (!this.selectedIntelligenceResume) return;

    const resumeId = this.selectedIntelligenceResume.id;
    this.isRunningAnalysis = true;
    this.errorMessage = null;
    this.analysisProgressStep = 1;
    this.analysisProgressMessage = 'Reading document structure and normalizing text...';
    this.cdr.markForCheck();

    // Visual step progression feedback
    setTimeout(() => {
      if (this.isRunningAnalysis) {
        this.analysisProgressStep = 2;
        this.analysisProgressMessage = 'Extracting technical competencies and verifying evidence...';
        this.cdr.markForCheck();
      }
    }, 800);

    setTimeout(() => {
      if (this.isRunningAnalysis) {
        this.analysisProgressStep = 3;
        this.analysisProgressMessage = 'Engaging Google Gemini for structured reasoning and STAR analysis...';
        this.cdr.markForCheck();
      }
    }, 1800);

    setTimeout(() => {
      if (this.isRunningAnalysis) {
        this.analysisProgressStep = 4;
        this.analysisProgressMessage = 'Computing transparent ATS Compatibility Score across 6 dimensions...';
        this.cdr.markForCheck();
      }
    }, 2800);

    const req = {
      analysisMode: mode,
      targetRole: this.selectedIntelligenceResume.targetRole,
      jobId: this.selectedJobId || undefined,
      jobDescription: this.customJdText.trim() ? this.customJdText.trim() : undefined
    };

    this.intelligenceService.analyzeResume(resumeId, req).subscribe({
      next: (response) => {
        this.isRunningAnalysis = false;
        this.analysisProgressStep = 5;
        this.analysisProgressMessage = 'Analysis Complete!';
        this.currentAnalysis = response;
        this.optimizationSuggestions = response.optimizationSuggestions || [];
        this.successMessage = `AI Analysis complete! Overall ATS Compatibility Score: ${response.overallAtsScore} / 100.`;

        // Refresh high level summary
        this.intelligenceService.getResumeSummary(resumeId).subscribe({
          next: (s) => {
            this.currentSummary = s;
            this.cdr.markForCheck();
          }
        });

        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isRunningAnalysis = false;
        this.analysisProgressStep = 0;
        this.errorMessage = err.message || 'Failed to complete resume analysis.';
        this.cdr.markForCheck();
      }
    });
  }

  executeJobMatch(): void {
    if (!this.selectedIntelligenceResume) return;

    this.isMatchingJob = true;
    this.currentJobMatch = null;
    this.cdr.markForCheck();

    const req = {
      jobId: this.selectedJobId || undefined,
      jobDescription: this.customJdText.trim() ? this.customJdText.trim() : undefined,
      targetRole: this.selectedIntelligenceResume.targetRole
    };

    this.intelligenceService.matchJob(this.selectedIntelligenceResume.id, req).subscribe({
      next: (match) => {
        this.currentJobMatch = match;
        this.isMatchingJob = false;
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isMatchingJob = false;
        this.errorMessage = err.message || 'Job match calculation failed.';
        this.cdr.markForCheck();
      }
    });
  }

  loadSkillGaps(): void {
    if (!this.selectedIntelligenceResume) return;

    this.isLoadingSkillGaps = true;
    this.cdr.markForCheck();

    this.intelligenceService.getSkillGaps(this.selectedIntelligenceResume.id, this.selectedIntelligenceResume.targetRole).subscribe({
      next: (gaps) => {
        this.currentSkillGaps = gaps;
        this.isLoadingSkillGaps = false;
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isLoadingSkillGaps = false;
        this.errorMessage = err.message || 'Could not calculate skill gaps.';
        this.cdr.markForCheck();
      }
    });
  }

  generateOptimizations(focusArea: string): void {
    if (!this.selectedIntelligenceResume) return;

    this.isGeneratingOptimizations = true;
    this.optimizationFocusArea = focusArea;
    this.cdr.markForCheck();

    this.intelligenceService.optimizeResume(this.selectedIntelligenceResume.id, this.selectedIntelligenceResume.targetRole, focusArea).subscribe({
      next: (suggestions) => {
        this.optimizationSuggestions = suggestions;
        this.isGeneratingOptimizations = false;
        this.successMessage = `Generated ${suggestions.length} AI bullet-point rewrites with STAR formatting!`;
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isGeneratingOptimizations = false;
        this.errorMessage = err.message || 'Failed to generate optimization suggestions.';
        this.cdr.markForCheck();
      }
    });
  }

  acceptSuggestion(sugg: OptimizationSuggestion): void {
    if (!this.selectedIntelligenceResume) return;

    this.intelligenceService.acceptOptimization(this.selectedIntelligenceResume.id, sugg.id).subscribe({
      next: (accepted) => {
        const idx = this.optimizationSuggestions.findIndex(s => s.id === sugg.id);
        if (idx !== -1) {
          this.optimizationSuggestions[idx] = accepted;
        }
        this.successMessage = 'Optimization accepted! Human verification confirmed.';
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.errorMessage = err.message || 'Could not accept optimization.';
        this.cdr.markForCheck();
      }
    });
  }

  rejectSuggestion(sugg: OptimizationSuggestion): void {
    if (!this.selectedIntelligenceResume) return;

    this.intelligenceService.rejectOptimization(this.selectedIntelligenceResume.id, sugg.id).subscribe({
      next: (rejected) => {
        const idx = this.optimizationSuggestions.findIndex(s => s.id === sugg.id);
        if (idx !== -1) {
          this.optimizationSuggestions[idx] = rejected;
        }
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.errorMessage = err.message || 'Could not reject optimization.';
        this.cdr.markForCheck();
      }
    });
  }

  loadAnalysisHistory(): void {
    if (!this.selectedIntelligenceResume) return;

    this.isLoadingHistory = true;
    this.cdr.markForCheck();

    this.intelligenceService.listAnalyses(this.selectedIntelligenceResume.id, 0, 20).subscribe({
      next: (res) => {
        this.historicalAnalyses = res.content || [];
        this.isLoadingHistory = false;
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isLoadingHistory = false;
        this.errorMessage = err.message || 'Could not load analysis history.';
        this.cdr.markForCheck();
      }
    });
  }

  @HostListener('window:keydown.escape')
  handleEscapeKey(): void {
    if (this.showCreateModal) {
      this.closeCreateModal();
    } else if (this.selectedDetailResume || this.isLoadingDetail) {
      this.closeDetailModal();
    } else if (this.editingResume) {
      this.closeEditModal();
    } else if (this.attachFileTargetResume) {
      this.closeAttachFileModal();
    } else if (this.resumeToDelete) {
      this.closeDeleteModal();
    } else if (this.selectedIntelligenceResume) {
      this.closeIntelligenceWorkspace();
    }
  }

  ngOnDestroy(): void {
    this.modalService.forceUnlock();
  }

  // --- Modal Management ---
  openCreateModal(): void {
    this.resumeForm.reset({ experienceYears: 0 });
    this.selectedFile = null;
    this.parsePreviewSuccessMessage = null;
    this.modalService.lockScroll();
    this.showCreateModal = true;
    this.cdr.markForCheck();
  }

  closeCreateModal(): void {
    if (this.showCreateModal) {
      this.showCreateModal = false;
      this.modalService.unlockScroll();
    }
    this.selectedFile = null;
    this.parsePreviewSuccessMessage = null;
    this.isSubmitting = false;
    this.cdr.markForCheck();
  }

  openDetailModal(id: number): void {
    this.modalService.lockScroll();
    this.isLoadingDetail = true;
    this.errorMessage = null;
    this.cdr.markForCheck();

    this.resumeService.getResume(id).subscribe({
      next: (detail) => {
        this.selectedDetailResume = detail;
        this.copyBtnText = 'Copy Text';
        this.isLoadingDetail = false;
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isLoadingDetail = false;
        this.errorMessage = err.error?.message || 'Failed to load resume details.';
        this.modalService.unlockScroll();
        this.cdr.markForCheck();
      }
    });
  }

  closeDetailModal(): void {
    if (this.selectedDetailResume || this.isLoadingDetail) {
      this.selectedDetailResume = null;
      this.isLoadingDetail = false;
      this.modalService.unlockScroll();
    }
    this.cdr.markForCheck();
  }

  openEditModal(resume: Resume): void {
    this.modalService.lockScroll();
    this.editingResume = resume;
    this.editForm.patchValue({
      title: resume.title,
      candidateName: resume.candidateName,
      candidateEmail: resume.candidateEmail,
      candidatePhone: resume.candidatePhone || '',
      targetRole: resume.targetRole,
      experienceYears: resume.experienceYears,
      skills: resume.skills,
      education: resume.education || '',
      summary: resume.summary || ''
    });
    this.cdr.markForCheck();
  }

  closeEditModal(): void {
    if (this.editingResume) {
      this.editingResume = null;
      this.modalService.unlockScroll();
    }
    this.cdr.markForCheck();
  }

  openUploadOnlyModal(resume: Resume): void {
    this.modalService.lockScroll();
    this.attachFileTargetResume = resume;
    this.attachFileToUpload = null;
    this.cdr.markForCheck();
  }

  closeAttachFileModal(): void {
    if (this.attachFileTargetResume) {
      this.attachFileTargetResume = null;
      this.attachFileToUpload = null;
      this.modalService.unlockScroll();
    }
    this.cdr.markForCheck();
  }

  confirmDelete(resume: Resume): void {
    this.modalService.lockScroll();
    this.resumeToDelete = resume;
    this.cdr.markForCheck();
  }

  closeDeleteModal(): void {
    if (this.resumeToDelete) {
      this.resumeToDelete = null;
      this.modalService.unlockScroll();
    }
    this.cdr.markForCheck();
  }

  // --- File Drop & Selection Handlers ---
  onDragOver(event: DragEvent): void {
    event.preventDefault();
    event.stopPropagation();
    this.isDraggingOver = true;
  }

  onDragLeave(event: DragEvent): void {
    event.preventDefault();
    event.stopPropagation();
    this.isDraggingOver = false;
  }

  onFileDrop(event: DragEvent): void {
    event.preventDefault();
    event.stopPropagation();
    this.isDraggingOver = false;

    if (event.dataTransfer && event.dataTransfer.files.length > 0) {
      this.handleFileSelected(event.dataTransfer.files[0]);
    }
  }

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    if (input.files && input.files.length > 0) {
      this.handleFileSelected(input.files[0]);
    }
  }

  private handleFileSelected(file: File): void {
    const extension = file.name.split('.').pop()?.toLowerCase();
    if (extension !== 'pdf' && extension !== 'docx') {
      this.errorMessage = 'Unsupported file format. Please select a PDF (.pdf) or Microsoft Word (.docx) document.';
      return;
    }

    if (file.size > 5 * 1024 * 1024) {
      this.errorMessage = 'File exceeds the maximum 5 MB limit.';
      return;
    }

    this.selectedFile = file;
    this.errorMessage = null;

    this.isParsingFile = true;
    this.parsePreviewSuccessMessage = null;

    this.resumeService.parsePreview(file).subscribe({
      next: (preview) => {
        this.isParsingFile = false;

        this.resumeForm.patchValue({
          title: this.resumeForm.get('title')?.value || preview.suggestedTitle,
          candidateName: preview.candidateName || this.resumeForm.get('candidateName')?.value,
          candidateEmail: preview.candidateEmail || this.resumeForm.get('candidateEmail')?.value,
          candidatePhone: preview.candidatePhone || this.resumeForm.get('candidatePhone')?.value,
          targetRole: preview.targetRole || this.resumeForm.get('targetRole')?.value,
          skills: preview.skills || this.resumeForm.get('skills')?.value,
          experienceYears: preview.experienceYears || this.resumeForm.get('experienceYears')?.value || 0,
          education: preview.education || this.resumeForm.get('education')?.value,
          summary: preview.summary || this.resumeForm.get('summary')?.value
        });

        this.parsePreviewSuccessMessage = 'Document parsed! Form fields pre-filled below. Review and adjust any details before saving.';
        this.cdr.markForCheck();
      },
      error: () => {
        this.isParsingFile = false;
        this.cdr.markForCheck();
      }
    });
  }

  removeSelectedFile(): void {
    this.selectedFile = null;
    this.parsePreviewSuccessMessage = null;
    this.cdr.markForCheck();
  }

  onAttachFileDrop(event: DragEvent): void {
    event.preventDefault();
    event.stopPropagation();
    if (event.dataTransfer && event.dataTransfer.files.length > 0) {
      this.handleAttachFile(event.dataTransfer.files[0]);
    }
  }

  onAttachFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    if (input.files && input.files.length > 0) {
      this.handleAttachFile(input.files[0]);
    }
  }

  private handleAttachFile(file: File): void {
    const extension = file.name.split('.').pop()?.toLowerCase();
    if (extension !== 'pdf' && extension !== 'docx') {
      this.errorMessage = 'Only PDF and DOCX files are allowed.';
      this.cdr.markForCheck();
      return;
    }
    if (file.size > 5 * 1024 * 1024) {
      this.errorMessage = 'File exceeds maximum 5 MB limit.';
      this.cdr.markForCheck();
      return;
    }
    this.attachFileToUpload = file;
    this.cdr.markForCheck();
  }

  submitResume(): void {
    if (this.isSubmitting) return;
    if (this.resumeForm.invalid) {
      this.resumeForm.markAllAsTouched();
      return;
    }

    this.isSubmitting = true;
    this.errorMessage = null;
    this.cdr.markForCheck();

    const formVal = this.resumeForm.value;
    const createReq = {
      title: formVal.title.trim(),
      candidateName: formVal.candidateName.trim(),
      candidateEmail: formVal.candidateEmail.trim(),
      candidatePhone: formVal.candidatePhone ? formVal.candidatePhone.trim() : '',
      targetRole: formVal.targetRole.trim(),
      skills: formVal.skills.trim(),
      experienceYears: Number(formVal.experienceYears),
      education: formVal.education ? formVal.education.trim() : '',
      summary: formVal.summary ? formVal.summary.trim() : ''
    };

    if (this.selectedFile) {
      this.resumeService.createResumeWithFile(createReq, this.selectedFile).subscribe({
        next: (saved) => {
          this.isSubmitting = false;
          this.closeCreateModal();
          this.successMessage = `Resume "${saved.title}" registered and text extracted successfully!`;
          this.resumes = [saved, ...this.resumes.filter(r => r.id !== saved.id)];
          this.cdr.markForCheck();
          this.loadResumes();
        },
        error: (err) => {
          this.isSubmitting = false;
          this.errorMessage = err.error?.message || 'Failed to save resume. Please verify all fields and retry.';
          this.cdr.markForCheck();
        }
      });
    } else {
      this.resumeService.createResume(createReq).subscribe({
        next: (saved) => {
          this.isSubmitting = false;
          this.closeCreateModal();
          this.successMessage = `Resume "${saved.title}" registered successfully in PostgreSQL!`;
          this.resumes = [saved, ...this.resumes.filter(r => r.id !== saved.id)];
          this.cdr.markForCheck();
          this.loadResumes();
        },
        error: (err) => {
          this.isSubmitting = false;
          this.errorMessage = err.error?.message || 'Failed to save resume. Please verify all fields and retry.';
          this.cdr.markForCheck();
        }
      });
    }
  }

  submitEdit(): void {
    if (this.isSubmitting) return;
    if (this.editForm.invalid || !this.editingResume) {
      this.editForm.markAllAsTouched();
      return;
    }

    this.isSubmitting = true;
    this.errorMessage = null;
    this.cdr.markForCheck();

    const val = this.editForm.value;
    const updateReq = {
      title: val.title.trim(),
      candidateName: val.candidateName.trim(),
      candidateEmail: val.candidateEmail.trim(),
      candidatePhone: val.candidatePhone ? val.candidatePhone.trim() : '',
      targetRole: val.targetRole.trim(),
      skills: val.skills.trim(),
      experienceYears: Number(val.experienceYears),
      education: val.education ? val.education.trim() : '',
      summary: val.summary ? val.summary.trim() : ''
    };

    this.resumeService.updateResume(this.editingResume.id, updateReq).subscribe({
      next: (updated) => {
        this.isSubmitting = false;
        this.closeEditModal();
        this.successMessage = `Resume "${updated.title}" updated successfully!`;
        this.cdr.markForCheck();
        this.loadResumes();
      },
      error: (err) => {
        this.isSubmitting = false;
        this.errorMessage = err.error?.message || 'Failed to update resume.';
        this.cdr.markForCheck();
      }
    });
  }

  submitAttachFile(): void {
    if (this.isSubmitting) return;
    if (!this.attachFileTargetResume || !this.attachFileToUpload) return;

    this.isSubmitting = true;
    this.errorMessage = null;
    this.cdr.markForCheck();

    this.resumeService.uploadResumeFile(this.attachFileTargetResume.id, this.attachFileToUpload).subscribe({
      next: (updated) => {
        this.isSubmitting = false;
        this.closeAttachFileModal();
        this.successMessage = `Attached document "${updated.fileOriginalName}" and extracted text successfully!`;
        this.cdr.markForCheck();
        this.loadResumes();
      },
      error: (err) => {
        this.isSubmitting = false;
        this.errorMessage = err.error?.message || 'Failed to attach file.';
        this.cdr.markForCheck();
      }
    });
  }

  executeDelete(): void {
    if (this.isSubmitting) return;
    if (!this.resumeToDelete) return;

    const id = this.resumeToDelete.id;
    const title = this.resumeToDelete.title;
    this.isSubmitting = true;
    this.cdr.markForCheck();

    this.resumeService.deleteResume(id).subscribe({
      next: () => {
        this.isSubmitting = false;
        this.closeDeleteModal();
        this.successMessage = `Deleted resume "${title}" and associated document.`;
        this.resumes = this.resumes.filter(r => r.id !== id);
        this.cdr.markForCheck();
        this.loadResumes();
      },
      error: (err) => {
        this.isSubmitting = false;
        this.errorMessage = err.error?.message || 'Failed to delete resume.';
        this.cdr.markForCheck();
      }
    });
  }

  downloadFile(resume: Resume | ResumeDetail): void {
    this.resumeService.downloadResumeFile(resume.id).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = resume.fileOriginalName || `resume-${resume.id}.pdf`;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        window.URL.revokeObjectURL(url);
      },
      error: () => {
        this.errorMessage = 'Could not download resume file from server.';
      }
    });
  }

  copyExtractedText(): void {
    if (this.selectedDetailResume?.extractedText) {
      navigator.clipboard.writeText(this.selectedDetailResume.extractedText).then(() => {
        this.copyBtnText = 'Copied to Clipboard!';
        setTimeout(() => this.copyBtnText = 'Copy Text', 2000);
      });
    }
  }

  // --- Template Helpers ---
  isFieldInvalid(fieldName: string): boolean {
    const field = this.resumeForm.get(fieldName);
    return !!(field && field.invalid && (field.dirty || field.touched));
  }

  getStatusBadgeClass(status: ExtractionStatus): string {
    switch (status) {
      case 'COMPLETED': return 'badge-success';
      case 'PENDING': return 'badge-warning';
      case 'FAILED': return 'badge-danger';
      default: return 'badge-primary';
    }
  }

  getSkillsArray(skills: string): string[] {
    if (!skills) return [];
    return skills.split(',')
      .map(s => s.trim())
      .filter(s => s.length > 0)
      .slice(0, 7);
  }

  isPdf(filename?: string): boolean {
    return !!(filename && filename.toLowerCase().endsWith('.pdf'));
  }

  isDocx(filename?: string): boolean {
    return !!(filename && filename.toLowerCase().endsWith('.docx'));
  }

  getFileBadgeText(resume: Resume): string {
    const ext = this.isPdf(resume.fileOriginalName) ? 'PDF' : (this.isDocx(resume.fileOriginalName) ? 'DOCX' : 'DOC');
    if (resume.fileSizeBytes) {
      const kb = Math.round(resume.fileSizeBytes / 1024);
      return `${ext} · ${kb} KB`;
    }
    return ext;
  }

  formatDate(dateStr?: string): string {
    if (!dateStr) return '';
    try {
      const d = new Date(dateStr);
      return d.toLocaleDateString(undefined, { month: 'short', day: 'numeric', year: 'numeric' });
    } catch {
      return dateStr;
    }
  }

  getAtsRatingClass(score?: number | null): string {
    if (score === undefined || score === null) return 'rating-neutral';
    if (score >= 80) return 'rating-excellent';
    if (score >= 65) return 'rating-good';
    if (score >= 50) return 'rating-fair';
    return 'rating-poor';
  }

  getAtsRatingLabel(score?: number | null): string {
    if (score === undefined || score === null) return 'Not Yet Analyzed';
    if (score >= 85) return 'Excellent ATS Compatibility';
    if (score >= 70) return 'Good Match — Recommended Minor Polish';
    if (score >= 50) return 'Moderate Match — Key Skills Missing';
    return 'Needs Significant Optimization';
  }
}
