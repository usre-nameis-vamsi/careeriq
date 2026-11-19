import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  QuestionDto,
  InterviewProgressDto,
  SubsectionOverview,
  LearningContent,
  StartQuizResponse,
  QuizResult,
  CurriculumProgressSummary
} from '../models/interview.model';

@Injectable({
  providedIn: 'root'
})
export class InterviewService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiBaseUrl}/interview`;

  // =========================================================================
  // 1. CURRICULUM, SUBSECTIONS & STRUCTURED LEARNING
  // =========================================================================

  getCurriculumCategories(): Observable<string[]> {
    return this.http.get<string[]>(`${this.baseUrl}/curriculum/categories`);
  }

  getCategorySubsections(category: string, difficulty: string = 'Mid'): Observable<SubsectionOverview[]> {
    const params = new HttpParams().set('difficulty', difficulty);
    return this.http.get<SubsectionOverview[]>(`${this.baseUrl}/curriculum/${encodeURIComponent(category)}/subsections`, { params });
  }

  getSubsectionLearningContent(subsectionId: string, difficulty: string = 'Mid'): Observable<LearningContent> {
    const params = new HttpParams().set('difficulty', difficulty);
    return this.http.get<LearningContent>(`${this.baseUrl}/subsections/${encodeURIComponent(subsectionId)}`, { params });
  }

  markLearningCompleted(subsectionId: string): Observable<{ completed: boolean; subsectionId: string }> {
    return this.http.post<{ completed: boolean; subsectionId: string }>(
      `${this.baseUrl}/subsections/${encodeURIComponent(subsectionId)}/complete-learning`,
      {}
    );
  }

  // =========================================================================
  // 2. QUIZZES, ATTEMPTS & PROGRESS TRACKING
  // =========================================================================

  startQuiz(request: { category: string; subsectionId: string; difficulty?: string }): Observable<StartQuizResponse> {
    return this.http.post<StartQuizResponse>(`${this.baseUrl}/quizzes/start`, request);
  }

  saveQuizAnswer(attemptId: number, questionIndex: number, selectedOption: string): Observable<{ saved: boolean; questionIndex: number; selectedOption: string }> {
    return this.http.post<{ saved: boolean; questionIndex: number; selectedOption: string }>(
      `${this.baseUrl}/attempts/${attemptId}/answers`,
      { questionIndex, selectedOption }
    );
  }

  submitQuiz(attemptId: number, timeSpentSeconds?: number): Observable<QuizResult> {
    return this.http.post<QuizResult>(
      `${this.baseUrl}/attempts/${attemptId}/submit`,
      { timeSpentSeconds }
    );
  }

  getQuizResult(attemptId: number): Observable<QuizResult> {
    return this.http.get<QuizResult>(`${this.baseUrl}/attempts/${attemptId}/results`);
  }

  getQuizHistory(): Observable<QuizResult[]> {
    return this.http.get<QuizResult[]>(`${this.baseUrl}/attempts/history`);
  }

  getCurriculumProgress(difficulty?: string): Observable<CurriculumProgressSummary> {
    let params = new HttpParams();
    if (difficulty && difficulty !== 'All') {
      params = params.set('difficulty', difficulty);
    }
    return this.http.get<CurriculumProgressSummary>(`${this.baseUrl}/curriculum/progress`, { params });
  }

  // =========================================================================
  // 3. LEGACY QUESTION BANK (PRESERVED)
  // =========================================================================

  getQuestions(
    category?: string,
    difficulty?: string,
    bookmarked?: boolean,
    search?: string
  ): Observable<QuestionDto[]> {
    let params = new HttpParams();
    if (category && category !== 'All') {
      params = params.set('category', category);
    }
    if (difficulty && difficulty !== 'All') {
      params = params.set('difficulty', difficulty);
    }
    if (bookmarked !== undefined && bookmarked !== null) {
      params = params.set('bookmarked', bookmarked.toString());
    }
    if (search && search.trim()) {
      params = params.set('search', search.trim());
    }
    return this.http.get<QuestionDto[]>(`${this.baseUrl}/questions`, { params });
  }

  getQuestion(id: number): Observable<QuestionDto> {
    return this.http.get<QuestionDto>(`${this.baseUrl}/questions/${id}`);
  }

  toggleBookmark(id: number): Observable<QuestionDto> {
    return this.http.post<QuestionDto>(`${this.baseUrl}/questions/${id}/bookmark`, {});
  }

  toggleComplete(id: number): Observable<QuestionDto> {
    return this.http.post<QuestionDto>(`${this.baseUrl}/questions/${id}/complete`, {});
  }

  getProgress(): Observable<InterviewProgressDto> {
    return this.http.get<InterviewProgressDto>(`${this.baseUrl}/progress`);
  }

  getMockSession(count?: number, category?: string, difficulty?: string): Observable<QuestionDto[]> {
    let params = new HttpParams();
    if (count) params = params.set('count', count.toString());
    if (category && category !== 'All') params = params.set('category', category);
    if (difficulty && difficulty !== 'All') params = params.set('difficulty', difficulty);
    return this.http.get<QuestionDto[]>(`${this.baseUrl}/mock-session`, { params });
  }

  getCategories(): Observable<string[]> {
    return this.http.get<string[]>(`${this.baseUrl}/categories`);
  }
}
