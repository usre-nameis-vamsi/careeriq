import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Observable, catchError, map, throwError } from 'rxjs';
import { ApiService } from './api.service';
import {
  JobMatchRequest,
  JobMatchResponse,
  OptimizationSuggestion,
  ResumeAnalysisRequest,
  ResumeAnalysisResponse,
  ResumeIntelligenceSummary,
  SkillGapResponse
} from '../models/resume-intelligence.model';

@Injectable({
  providedIn: 'root'
})
export class ResumeIntelligenceService {
  private http = inject(HttpClient);
  private apiService = inject(ApiService);

  private getBaseUrl(resumeId: number): string {
    return `${this.apiService.apiBaseUrl}/resumes/${resumeId}`;
  }

  /**
   * Fetches high-level resume intelligence summary and latest ATS score.
   */
  public getResumeSummary(resumeId: number): Observable<ResumeIntelligenceSummary> {
    return this.http.get<ResumeIntelligenceSummary>(`${this.getBaseUrl(resumeId)}/intelligence`).pipe(
      catchError(this.handleError)
    );
  }

  /**
   * Executes AI resume analysis (GENERAL, TARGET_ROLE, SPECIFIC_JOB).
   */
  public analyzeResume(resumeId: number, request?: ResumeAnalysisRequest): Observable<ResumeAnalysisResponse> {
    return this.http.post<ResumeAnalysisResponse>(`${this.getBaseUrl(resumeId)}/analyze`, request || {}).pipe(
      catchError(this.handleError)
    );
  }

  /**
   * Lists past historical analyses for this resume.
   */
  public listAnalyses(resumeId: number, page: number = 0, size: number = 10): Observable<{ content: ResumeAnalysisResponse[]; totalElements: number; totalPages: number }> {
    const params = new HttpParams().set('page', page.toString()).set('size', size.toString());
    return this.http.get<{ content: ResumeAnalysisResponse[]; totalElements: number; totalPages: number }>(
      `${this.getBaseUrl(resumeId)}/analyses`, { params }
    ).pipe(
      catchError(this.handleError)
    );
  }

  /**
   * Retrieves single historical analysis report by ID.
   */
  public getAnalysisById(resumeId: number, analysisId: number): Observable<ResumeAnalysisResponse> {
    return this.http.get<ResumeAnalysisResponse>(`${this.getBaseUrl(resumeId)}/analyses/${analysisId}`).pipe(
      catchError(this.handleError)
    );
  }

  /**
   * Matches resume against a saved job or custom job description.
   */
  public matchJob(resumeId: number, request: JobMatchRequest): Observable<JobMatchResponse> {
    return this.http.post<JobMatchResponse>(`${this.getBaseUrl(resumeId)}/match-job`, request).pipe(
      catchError(this.handleError)
    );
  }

  /**
   * Computes skill gaps and learning roadmap for target role.
   */
  public getSkillGaps(resumeId: number, targetRole?: string): Observable<SkillGapResponse> {
    let params = new HttpParams();
    if (targetRole) {
      params = params.set('targetRole', targetRole);
    }
    return this.http.post<SkillGapResponse>(`${this.getBaseUrl(resumeId)}/skill-gap`, {}, { params }).pipe(
      catchError(this.handleError)
    );
  }

  /**
   * Generates AI bullet-point rewrites with STAR formatting and evidence preservation.
   */
  public optimizeResume(resumeId: number, targetRole?: string, focusArea?: string): Observable<OptimizationSuggestion[]> {
    return this.http.post<OptimizationSuggestion[]>(`${this.getBaseUrl(resumeId)}/optimize`, { targetRole, focusArea }).pipe(
      catchError(this.handleError)
    );
  }

  /**
   * Accepts an optimization suggestion.
   */
  public acceptOptimization(resumeId: number, suggestionId: number): Observable<OptimizationSuggestion> {
    return this.http.post<OptimizationSuggestion>(`${this.getBaseUrl(resumeId)}/optimize/${suggestionId}/accept`, {}).pipe(
      catchError(this.handleError)
    );
  }

  /**
   * Rejects an optimization suggestion.
   */
  public rejectOptimization(resumeId: number, suggestionId: number): Observable<OptimizationSuggestion> {
    return this.http.post<OptimizationSuggestion>(`${this.getBaseUrl(resumeId)}/optimize/${suggestionId}/reject`, {}).pipe(
      catchError(this.handleError)
    );
  }

  private handleError(error: HttpErrorResponse): Observable<never> {
    let msg = 'An unexpected error occurred while communicating with the Resume Intelligence engine.';
    if (error.status === 0) {
      msg = 'Cannot connect to CareerIQ backend. Please verify the backend service is running.';
    } else if (error.status === 401 || error.status === 403) {
      msg = 'Your session has expired or you do not have permission. Please sign in again.';
    } else if (error.status === 404) {
      msg = 'Resume or requested intelligence record was not found.';
    } else if (error.error) {
      if (typeof error.error === 'object' && error.error.message) {
        msg = error.error.message;
      } else if (typeof error.error === 'string') {
        msg = error.error;
      }
    }
    return throwError(() => new Error(msg));
  }
}
