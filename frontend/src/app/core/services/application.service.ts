import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  ApplicationDto,
  ApplicationCreateRequest,
  ApplicationUpdateRequest,
  StageUpdateRequest,
  ApplicationHistoryDto
} from '../models/application.model';

@Injectable({
  providedIn: 'root'
})
export class ApplicationService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiBaseUrl}/applications`;

  getApplications(stage?: string, search?: string): Observable<ApplicationDto[]> {
    let params = new HttpParams();
    if (stage && stage !== 'ALL') {
      params = params.set('stage', stage);
    }
    if (search && search.trim()) {
      params = params.set('search', search.trim());
    }
    return this.http.get<ApplicationDto[]>(this.baseUrl, { params });
  }

  getApplication(id: number): Observable<ApplicationDto> {
    return this.http.get<ApplicationDto>(`${this.baseUrl}/${id}`);
  }

  createApplication(req: ApplicationCreateRequest): Observable<ApplicationDto> {
    return this.http.post<ApplicationDto>(this.baseUrl, req);
  }

  updateApplication(id: number, req: ApplicationUpdateRequest): Observable<ApplicationDto> {
    return this.http.put<ApplicationDto>(`${this.baseUrl}/${id}`, req);
  }

  updateStage(id: number, req: StageUpdateRequest): Observable<ApplicationDto> {
    return this.http.patch<ApplicationDto>(`${this.baseUrl}/${id}/stage`, req);
  }

  deleteApplication(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }

  getApplicationHistory(id: number): Observable<ApplicationHistoryDto[]> {
    return this.http.get<ApplicationHistoryDto[]>(`${this.baseUrl}/${id}/history`);
  }
}
