import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  Job,
  JobPosting,
  JobCreateRequest,
  JobUpdateRequest,
  JobFilter,
  JobSearchCriteria,
  JobSearchResponse,
  JobProviderStatus,
  ParsedJobDescription,
  JobMatchAnalysisResult,
  MatchDescriptionRequest,
  JobRecommendation,
  MarketOverview,
  SkillDemandItem,
  JobSearchHistoryItem
} from '../models/job.model';

@Injectable({
  providedIn: 'root'
})
export class JobService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiBaseUrl}/jobs`;

  // =========================================================================
  // 1. LIVE JOB DISCOVERY & SEARCH
  // =========================================================================

  searchLiveJobs(criteria?: JobSearchCriteria): Observable<JobSearchResponse> {
    let params = new HttpParams();
    if (criteria) {
      if (criteria.query && criteria.query.trim()) {
        params = params.set('query', criteria.query.trim());
      }
      if (criteria.location && criteria.location.trim()) {
        params = params.set('location', criteria.location.trim());
      }
      if (criteria.country && criteria.country.trim()) {
        params = params.set('country', criteria.country.trim());
      }
      if (criteria.workArrangement && criteria.workArrangement !== 'ALL') {
        params = params.set('workArrangement', criteria.workArrangement);
      }
      if (criteria.employmentType && criteria.employmentType !== 'ALL') {
        params = params.set('employmentType', criteria.employmentType);
      }
      if (criteria.experienceLevel && criteria.experienceLevel !== 'ALL') {
        params = params.set('experienceLevel', criteria.experienceLevel);
      }
      if (criteria.page) {
        params = params.set('page', criteria.page.toString());
      }
      if (criteria.limit) {
        params = params.set('limit', criteria.limit.toString());
      }
      if (criteria.providerId) {
        params = params.set('provider', criteria.providerId);
      }
    }
    return this.http.get<JobSearchResponse>(`${this.baseUrl}/search`, { params });
  }

  getProviderStatuses(): Observable<JobProviderStatus[]> {
    return this.http.get<JobProviderStatus[]>(`${this.baseUrl}/providers/status`);
  }

  // =========================================================================
  // 2. AI JOB DESCRIPTION INTELLIGENCE
  // =========================================================================

  analyzeJob(jobId: number): Observable<ParsedJobDescription> {
    return this.http.post<ParsedJobDescription>(`${this.baseUrl}/${jobId}/analyze`, {});
  }

  parseRawDescription(data: { title?: string; company?: string; description: string }): Observable<ParsedJobDescription> {
    return this.http.post<ParsedJobDescription>(`${this.baseUrl}/parse-description`, data);
  }

  // =========================================================================
  // 3. INTELLIGENT RESUME-TO-JOB MATCHING
  // =========================================================================

  matchResumeWithJob(jobId: number, resumeId: number): Observable<JobMatchAnalysisResult> {
    const params = new HttpParams().set('resumeId', resumeId.toString());
    return this.http.post<JobMatchAnalysisResult>(`${this.baseUrl}/${jobId}/match-resume`, {}, { params });
  }

  matchResumeWithDescription(request: MatchDescriptionRequest): Observable<JobMatchAnalysisResult> {
    return this.http.post<JobMatchAnalysisResult>(`${this.baseUrl}/match-description`, request);
  }

  getMatchHistory(page: number = 0, limit: number = 10): Observable<JobMatchAnalysisResult[]> {
    const params = new HttpParams().set('page', page.toString()).set('limit', limit.toString());
    return this.http.get<JobMatchAnalysisResult[]>(`${this.baseUrl}/matches/history`, { params });
  }

  // =========================================================================
  // 4. SMART JOB RECOMMENDATIONS
  // =========================================================================

  getRecommendations(resumeId?: number, limit: number = 15): Observable<JobRecommendation[]> {
    let params = new HttpParams().set('limit', limit.toString());
    if (resumeId) {
      params = params.set('resumeId', resumeId.toString());
    }
    return this.http.get<JobRecommendation[]>(`${this.baseUrl}/recommendations`, { params });
  }

  // =========================================================================
  // 5. LIVE SKILL DEMAND & MARKET ANALYTICS
  // =========================================================================

  getMarketOverview(): Observable<MarketOverview> {
    return this.http.get<MarketOverview>(`${this.baseUrl}/market/overview`);
  }

  getMarketSkills(): Observable<SkillDemandItem[]> {
    return this.http.get<SkillDemandItem[]>(`${this.baseUrl}/market/skills`);
  }

  // =========================================================================
  // 6. APPLICATION & SAVED OPPORTUNITIES
  // =========================================================================

  applyForJob(jobId: number, request?: { resumeId?: number; expectedSalary?: string; recruiterContact?: string; notes?: string }): Observable<any> {
    return this.http.post(`${this.baseUrl}/${jobId}/apply`, request || {});
  }

  applyForPosting(request: { posting: JobPosting; resumeId?: number; expectedSalary?: string; recruiterContact?: string; notes?: string }): Observable<any> {
    return this.http.post(`${this.baseUrl}/apply-posting`, request);
  }

  saveJob(jobId: number): Observable<{ saved: boolean; message: string }> {
    return this.http.post<{ saved: boolean; message: string }>(`${this.baseUrl}/${jobId}/save`, {});
  }

  unsaveJob(jobId: number): Observable<{ saved: boolean; message: string }> {
    return this.http.delete<{ saved: boolean; message: string }>(`${this.baseUrl}/${jobId}/save`);
  }

  toggleSave(jobId: number): Observable<{ jobId?: number; saved: boolean; message?: string }> {
    return this.http.post<{ jobId?: number; saved: boolean; message?: string }>(`${this.baseUrl}/${jobId}/toggle-save`, {});
  }

  toggleSavePosting(posting: JobPosting): Observable<{ saved: boolean; jobId: number; message: string }> {
    return this.http.post<{ saved: boolean; jobId: number; message: string }>(`${this.baseUrl}/save-posting`, posting);
  }

  getSavedJobs(): Observable<Job[]> {
    return this.http.get<Job[]>(`${this.baseUrl}/saved`);
  }

  getSearchHistory(page: number = 0, limit: number = 10): Observable<JobSearchHistoryItem[]> {
    const params = new HttpParams().set('page', page.toString()).set('limit', limit.toString());
    return this.http.get<JobSearchHistoryItem[]>(`${this.baseUrl}/search/history`, { params });
  }

  // =========================================================================
  // 7. CORE CRUD (PRESERVED)
  // =========================================================================

  getJobs(filter?: JobFilter): Observable<Job[]> {
    let params = new HttpParams();
    if (filter) {
      if (filter.keyword && filter.keyword.trim()) {
        params = params.set('query', filter.keyword.trim());
      }
      if (filter.location && filter.location.trim()) {
        params = params.set('location', filter.location.trim());
      }
      if (filter.type && filter.type !== 'All') {
        params = params.set('employmentType', filter.type);
      }
      if (filter.experienceLevel && filter.experienceLevel !== 'All') {
        params = params.set('experienceLevel', filter.experienceLevel);
      }
    }
    return this.http.get<Job[]>(this.baseUrl, { params });
  }

  getJob(id: number): Observable<Job> {
    return this.http.get<Job>(`${this.baseUrl}/${id}`);
  }

  createJob(job: JobCreateRequest): Observable<Job> {
    return this.http.post<Job>(this.baseUrl, job);
  }

  updateJob(id: number, job: JobUpdateRequest): Observable<Job> {
    return this.http.put<Job>(`${this.baseUrl}/${id}`, job);
  }

  deleteJob(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}
