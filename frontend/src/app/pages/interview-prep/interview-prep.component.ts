import { Component, OnInit, OnDestroy, inject, ChangeDetectorRef, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { InterviewService } from '../../core/services/interview.service';
import { ModalService } from '../../core/services/modal.service';
import {
  SubsectionOverview,
  LearningContent,
  StartQuizResponse,
  QuizResult,
  CurriculumProgressSummary,
  CategoryProgress,
  QuizQuestion
} from '../../core/models/interview.model';
import { LoadingStateComponent } from '../../shared/components/loading-state/loading-state.component';
import { ErrorStateComponent } from '../../shared/components/error-state/error-state.component';

type ActiveTab = 'curriculum' | 'results';
type DifficultyLevel = 'Entry' | 'Mid' | 'Senior';

@Component({
  selector: 'app-interview-prep',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    LoadingStateComponent,
    ErrorStateComponent
  ],
  templateUrl: './interview-prep.component.html',
  styleUrls: ['./interview-prep.component.scss']
})
export class InterviewPrepComponent implements OnInit, OnDestroy {
  private interviewService = inject(InterviewService);
  private modalService = inject(ModalService);
  private cdr = inject(ChangeDetectorRef);

  // --- Main Navigation & Categories ---
  activeTab: ActiveTab = 'curriculum';
  categories: string[] = [
    'Angular',
    'Data Structures and Algorithms',
    'Java 21',
    'PostgreSQL',
    'Spring Boot',
    'Spring Security',
    'System Design'
  ];
  selectedCategory: string = 'Java 21';
  selectedDifficulty: DifficultyLevel = 'Mid';
  difficulties: DifficultyLevel[] = ['Entry', 'Mid', 'Senior'];
  searchQuery: string = '';

  // --- Curriculum & Subsections ---
  subsections: SubsectionOverview[] = [];
  curriculumProgress: CurriculumProgressSummary | null = null;
  isLoadingSubsections: boolean = false;
  loadError: string | null = null;

  // --- Structured Learning Modal ---
  showLearningModal: boolean = false;
  currentLearningContent: LearningContent | null = null;
  isLoadingLearning: boolean = false;
  isMarkingComplete: boolean = false;

  // --- Timed Evaluation Quiz Modal ---
  showQuizModal: boolean = false;
  quizStage: 'START' | 'ACTIVE' | 'RESULTS' = 'START';
  quizSubsection: SubsectionOverview | null = null;
  quizDifficulty: DifficultyLevel = 'Mid';
  activeQuiz: StartQuizResponse | null = null;
  currentQuestionIndex: number = 0;
  selectedOption: string = '';
  userAnswers: { [questionIndex: number]: string } = {};
  timerRemainingSeconds: number = 600;
  timerInterval: any = null;
  quizResult: QuizResult | null = null;
  isStartingQuiz: boolean = false;
  isSubmittingQuiz: boolean = false;

  // --- Quiz Results & History ---
  quizHistory: QuizResult[] = [];
  isLoadingHistory: boolean = false;
  showDetailResultModal: boolean = false;
  detailQuizResult: QuizResult | null = null;

  // Global Alerts
  successMessage: string | null = null;
  errorMessage: string | null = null;

  ngOnInit(): void {
    try {
      const storedCategory = localStorage.getItem('careeriq_interview_category');
      if (storedCategory && this.categories.includes(storedCategory)) {
        this.selectedCategory = storedCategory;
      }
      const storedDifficulty = localStorage.getItem('careeriq_interview_difficulty') as DifficultyLevel;
      if (storedDifficulty && this.difficulties.includes(storedDifficulty)) {
        this.selectedDifficulty = storedDifficulty;
      }
    } catch (e) {
      console.warn('Could not restore interview preferences', e);
    }

    this.loadCurriculumProgress();
    this.loadCategorySubsections(this.selectedCategory, this.selectedDifficulty);
    this.loadQuizHistory();
  }

  ngOnDestroy(): void {
    this.stopTimer();
    this.modalService.forceUnlock();
  }

  // =========================================================================
  // SCROLL LOCKING & MODAL VIEWPORT MANAGEMENT (Problem 2)
  // =========================================================================

  private lockBodyScroll(): void {
    this.modalService.lockScroll();
  }

  private unlockBodyScroll(): void {
    this.modalService.unlockScroll();
  }

  @HostListener('window:keydown.escape')
  handleEscapeKey(): void {
    if (this.showLearningModal) {
      this.closeLearningModal();
    } else if (this.showQuizModal) {
      this.confirmCloseQuiz();
    } else if (this.showDetailResultModal) {
      this.closeDetailResult();
    }
  }

  setTab(tab: ActiveTab): void {
    this.activeTab = tab;
    this.clearAlerts();
    if (tab === 'results' && this.quizHistory.length === 0) {
      this.loadQuizHistory();
    }
  }

  // =========================================================================
  // 1. PROGRESS & CATEGORIES
  // =========================================================================

  loadCurriculumProgress(): void {
    this.interviewService.getCurriculumProgress(this.selectedDifficulty).subscribe({
      next: (prog) => {
        this.curriculumProgress = prog;
        this.cdr.markForCheck();
      },
      error: (err) => {
        console.warn('Could not load curriculum progress', err);
      }
    });
  }

  get selectedCategoryProgress(): CategoryProgress | undefined {
    return this.getCategoryProgress(this.selectedCategory);
  }

  getCategoryProgress(categoryName: string): CategoryProgress | undefined {
    if (!this.curriculumProgress || !this.curriculumProgress.categories) {
      return undefined;
    }
    return this.curriculumProgress.categories[categoryName];
  }

  selectCategory(category: string): void {
    this.selectedCategory = category;
    this.searchQuery = '';
    try {
      localStorage.setItem('careeriq_interview_category', category);
    } catch (e) {
      console.warn('Could not persist category to localStorage', e);
    }
    this.loadCategorySubsections(category, this.selectedDifficulty);
  }

  setDifficulty(diff: DifficultyLevel): void {
    if (this.selectedDifficulty === diff) return;
    this.selectedDifficulty = diff;
    try {
      localStorage.setItem('careeriq_interview_difficulty', diff);
    } catch (e) {
      console.warn('Could not persist difficulty to localStorage', e);
    }
    this.loadCategorySubsections(this.selectedCategory, diff);
    this.loadCurriculumProgress();
    this.cdr.markForCheck();
  }

  // =========================================================================
  // 2. SUBSECTIONS
  // =========================================================================

  loadCategorySubsections(category: string, difficulty: DifficultyLevel = this.selectedDifficulty): void {
    this.isLoadingSubsections = true;
    this.loadError = null;
    this.cdr.markForCheck();

    this.interviewService.getCategorySubsections(category, difficulty).subscribe({
      next: (subs) => {
        this.subsections = subs || [];
        this.isLoadingSubsections = false;
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isLoadingSubsections = false;
        this.loadError = 'Failed to load curriculum modules: ' + (err.error?.message || err.message);
        this.cdr.markForCheck();
      }
    });
  }

  get filteredSubsections(): SubsectionOverview[] {
    if (!this.subsections) return [];
    if (!this.searchQuery || !this.searchQuery.trim()) {
      return this.subsections;
    }
    const q = this.searchQuery.toLowerCase().trim();
    return this.subsections.filter((s) => s.title.toLowerCase().includes(q));
  }

  // =========================================================================
  // 3. STRUCTURED LEARNING MATERIAL
  // =========================================================================

  openLearning(sub: SubsectionOverview): void {
    this.currentLearningContent = null;
    this.lockBodyScroll();
    this.showLearningModal = true;
    this.isLoadingLearning = true;
    this.quizSubsection = sub;
    this.cdr.markForCheck();

    this.interviewService
      .getSubsectionLearningContent(sub.id, this.selectedDifficulty)
      .subscribe({
        next: (content) => {
          this.currentLearningContent = content;
          this.isLoadingLearning = false;
          this.cdr.markForCheck();
        },
        error: (err) => {
          this.isLoadingLearning = false;
          this.showError('Could not load learning material: ' + (err.error?.message || err.message));
        }
      });
  }

  closeLearningModal(): void {
    this.showLearningModal = false;
    this.currentLearningContent = null;
    this.unlockBodyScroll();
    this.cdr.markForCheck();
  }

  markLearningComplete(): void {
    if (!this.currentLearningContent) return;
    this.isMarkingComplete = true;

    this.interviewService
      .markLearningCompleted(this.currentLearningContent.subsectionId)
      .subscribe({
        next: (res) => {
          this.isMarkingComplete = false;
          if (this.currentLearningContent) {
            this.currentLearningContent.learningCompleted = true;
          }
          const sub = this.subsections.find(
            (s) => s.id === this.currentLearningContent?.subsectionId
          );
          if (sub) {
            sub.learningCompleted = true;
            sub.fullyCompleted = sub.quizCompleted;
          }
          this.loadCurriculumProgress();
          this.showSuccess('Lesson marked as completed! Progress updated.');
          this.cdr.markForCheck();
        },
        error: (err) => {
          this.isMarkingComplete = false;
          this.showError('Failed to record completion: ' + (err.error?.message || err.message));
        }
      });
  }

  transitionToQuiz(): void {
    if (!this.quizSubsection && this.currentLearningContent) {
      this.quizSubsection = {
        id: this.currentLearningContent.subsectionId,
        title: this.currentLearningContent.title,
        category: this.currentLearningContent.category,
        orderIndex: 1,
        learningCompleted: this.currentLearningContent.learningCompleted,
        quizCompleted: false,
        fullyCompleted: false,
        bestQuizScore: 0,
        attemptsCount: 0
      };
    }
    this.closeLearningModal();
    if (this.quizSubsection) {
      this.openQuizStart(this.quizSubsection);
    }
  }

  splitParagraphs(text?: string): string[] {
    if (!text) return [];
    return text.split('\n\n').filter((p) => p.trim().length > 0);
  }

  // =========================================================================
  // 4. TIMED EVALUATION QUIZ (Part 6)
  // =========================================================================

  openQuizStart(sub: SubsectionOverview, diff?: DifficultyLevel): void {
    this.quizSubsection = sub;
    this.quizDifficulty = diff || this.selectedDifficulty;
    this.quizStage = 'START';
    this.activeQuiz = null;
    this.quizResult = null;
    this.currentQuestionIndex = 0;
    this.selectedOption = '';
    this.userAnswers = {};
    this.lockBodyScroll();
    this.showQuizModal = true;
    this.cdr.markForCheck();
  }

  closeQuizModal(): void {
    this.stopTimer();
    this.showQuizModal = false;
    this.activeQuiz = null;
    this.quizResult = null;
    this.unlockBodyScroll();
    this.cdr.markForCheck();
  }

  confirmCloseQuiz(): void {
    if (this.quizStage === 'ACTIVE') {
      if (confirm('A timed quiz is currently running. Exiting now will leave your session incomplete. Are you sure?')) {
        this.closeQuizModal();
      }
    } else {
      this.closeQuizModal();
    }
  }

  startActiveQuiz(): void {
    if (!this.quizSubsection) return;
    this.isStartingQuiz = true;
    this.cdr.markForCheck();

    this.interviewService
      .startQuiz({
        category: this.quizSubsection.category,
        subsectionId: this.quizSubsection.id,
        difficulty: this.quizDifficulty
      })
      .subscribe({
        next: (resp) => {
          this.activeQuiz = resp;
          this.isStartingQuiz = false;
          this.quizStage = 'ACTIVE';
          this.currentQuestionIndex = 0;
          this.userAnswers = {};
          this.selectedOption = '';
          this.startTimer(resp.timeLimitSeconds || 600);
          this.cdr.markForCheck();
        },
        error: (err) => {
          this.isStartingQuiz = false;
          this.showError('Could not start quiz: ' + (err.error?.message || err.message));
        }
      });
  }

  get currentQuestion(): QuizQuestion | null {
    if (!this.activeQuiz || !this.activeQuiz.questions) return null;
    return this.activeQuiz.questions[this.currentQuestionIndex] || null;
  }

  selectQuizOption(opt: string): void {
    this.selectedOption = opt;
    this.userAnswers[this.currentQuestionIndex] = opt;

    if (this.activeQuiz) {
      const qIndex = this.currentQuestion?.index ?? (this.currentQuestionIndex + 1);
      this.interviewService
        .saveQuizAnswer(this.activeQuiz.attemptId, qIndex, opt)
        .subscribe({
          error: (err) => {
            console.warn('Could not auto-save answer in background', err);
          }
        });
    }
    this.cdr.markForCheck();
  }

  nextQuizQuestion(): void {
    if (!this.selectedOption) return; // Mandatory selection before advancing
    if (!this.activeQuiz) return;

    if (this.currentQuestionIndex < this.activeQuiz.questions.length - 1) {
      this.currentQuestionIndex++;
      this.selectedOption = this.userAnswers[this.currentQuestionIndex] || '';
      this.cdr.markForCheck();
    }
  }

  prevQuizQuestion(): void {
    if (this.currentQuestionIndex > 0) {
      this.currentQuestionIndex--;
      this.selectedOption = this.userAnswers[this.currentQuestionIndex] || '';
      this.cdr.markForCheck();
    }
  }

  submitQuizNow(): void {
    if (!this.activeQuiz) return;
    this.stopTimer();
    this.isSubmittingQuiz = true;
    this.cdr.markForCheck();

    const timeSpent = (this.activeQuiz.timeLimitSeconds || 600) - this.timerRemainingSeconds;

    this.interviewService.submitQuiz(this.activeQuiz.attemptId, Math.max(0, timeSpent)).subscribe({
      next: (res) => {
        this.quizResult = res;
        this.isSubmittingQuiz = false;
        this.quizStage = 'RESULTS';

        // Update local subsection overview if completed
        const sub = this.subsections.find((s) => s.id === this.activeQuiz?.subsectionId);
        if (sub) {
          if (res.passed) {
            sub.quizCompleted = true;
            sub.fullyCompleted = sub.learningCompleted && sub.quizCompleted;
          }
          sub.bestQuizScore = Math.max(sub.bestQuizScore || 0, res.scorePercentage);
          sub.attemptsCount = res.attemptNumber;
        }

        // Refresh global progress & history
        this.loadCurriculumProgress();
        this.loadQuizHistory();
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isSubmittingQuiz = false;
        this.showError('Quiz submission failed: ' + (err.error?.message || err.message));
      }
    });
  }

  reattemptFromResults(): void {
    if (this.quizSubsection) {
      this.quizStage = 'START';
      this.startActiveQuiz();
    }
  }

  reattemptFromHistory(res: QuizResult): void {
    if (this.showDetailResultModal) {
      this.showDetailResultModal = false;
      this.detailQuizResult = null;
    }
    const sub: SubsectionOverview = {
      id: res.subsectionId,
      title: res.subsectionTitle,
      category: res.category,
      orderIndex: 1,
      learningCompleted: true,
      quizCompleted: res.passed,
      fullyCompleted: res.passed,
      bestQuizScore: res.bestScore || res.scorePercentage,
      attemptsCount: res.attemptNumber
    };
    this.openQuizStart(sub, res.difficulty as DifficultyLevel);
  }

  // --- Timer ---
  private startTimer(totalSeconds: number): void {
    this.stopTimer();
    this.timerRemainingSeconds = totalSeconds;
    this.timerInterval = setInterval(() => {
      this.timerRemainingSeconds--;
      if (this.timerRemainingSeconds <= 0) {
        this.stopTimer();
        this.submitQuizNow();
      }
      this.cdr.markForCheck();
    }, 1000);
  }

  private stopTimer(): void {
    if (this.timerInterval) {
      clearInterval(this.timerInterval);
      this.timerInterval = null;
    }
  }

  formatTimer(seconds?: number): string {
    if (seconds === undefined || seconds === null) return '0:00';
    const m = Math.floor(seconds / 60);
    const s = seconds % 60;
    return `${m}:${s < 10 ? '0' : ''}${s}`;
  }

  // =========================================================================
  // 5. QUIZ RESULTS & HISTORY (Part 7)
  // =========================================================================

  loadQuizHistory(): void {
    this.isLoadingHistory = true;
    this.interviewService.getQuizHistory().subscribe({
      next: (history) => {
        this.quizHistory = history || [];
        this.isLoadingHistory = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.isLoadingHistory = false;
        this.cdr.markForCheck();
      }
    });
  }

  viewDetailResult(attempt: QuizResult): void {
    this.detailQuizResult = attempt;
    this.lockBodyScroll();
    this.showDetailResultModal = true;
    this.cdr.markForCheck();
  }

  closeDetailResult(): void {
    this.showDetailResultModal = false;
    this.detailQuizResult = null;
    this.unlockBodyScroll();
    this.cdr.markForCheck();
  }

  // =========================================================================
  // UTILITIES & HELPERS
  // =========================================================================

  formatRelativeTime(isoString?: string): string {
    if (!isoString) return 'Recently';
    try {
      const date = new Date(isoString);
      const now = new Date();
      const diffMs = now.getTime() - date.getTime();
      const diffHours = Math.floor(diffMs / (1000 * 60 * 60));
      if (diffHours < 1) return 'Just now';
      if (diffHours < 24) return `${diffHours}h ago`;
      const diffDays = Math.floor(diffHours / 24);
      if (diffDays === 1) return 'Yesterday';
      return `${diffDays}d ago`;
    } catch {
      return 'Recently';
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
