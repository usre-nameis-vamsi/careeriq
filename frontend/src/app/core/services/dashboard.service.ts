import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { DashboardSummaryDto, DashboardAnalyticsDto, RecentActivityDto } from '../models/dashboard.model';

@Injectable({
  providedIn: 'root'
})
export class DashboardService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiBaseUrl}/dashboard`;

  getSummary(): Observable<DashboardSummaryDto> {
    return this.http.get<DashboardSummaryDto>(`${this.baseUrl}/summary`);
  }

  getAnalytics(): Observable<DashboardAnalyticsDto> {
    return this.http.get<DashboardAnalyticsDto>(`${this.baseUrl}/analytics`);
  }

  getRecentActivities(): Observable<RecentActivityDto[]> {
    return this.http.get<RecentActivityDto[]>(`${this.baseUrl}/recent-activity`);
  }
}
