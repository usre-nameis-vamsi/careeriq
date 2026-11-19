import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { MatchAnalysisRequest, MatchAnalysisResponse } from '../models/match-analysis.model';

@Injectable({
  providedIn: 'root'
})
export class MatchAnalysisService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiBaseUrl}/match-analysis`;

  runAnalysis(request: MatchAnalysisRequest): Observable<MatchAnalysisResponse> {
    return this.http.post<MatchAnalysisResponse>(this.baseUrl, request);
  }

  getAnalyses(): Observable<MatchAnalysisResponse[]> {
    return this.http.get<MatchAnalysisResponse[]>(this.baseUrl);
  }

  getAnalysis(id: number): Observable<MatchAnalysisResponse> {
    return this.http.get<MatchAnalysisResponse>(`${this.baseUrl}/${id}`);
  }

  deleteAnalysis(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}
