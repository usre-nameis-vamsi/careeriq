import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  Resume,
  ResumeDetail,
  ResumeCreateRequest,
  ResumeUpdateRequest,
  ParsedResumePreview,
  ResumeCountResponse,
  ExtractionStatus
} from '../models/resume.model';

@Injectable({
  providedIn: 'root'
})
export class ResumeService {
  private http = inject(HttpClient);
  private baseUrl = `${environment.apiBaseUrl}/resumes`;

  getResumes(search?: string, status?: ExtractionStatus | ''): Observable<Resume[]> {
    let params = new HttpParams();
    if (search && search.trim()) {
      params = params.set('search', search.trim());
    }
    if (status) {
      params = params.set('status', status);
    }
    return this.http.get<Resume[]>(this.baseUrl, { params });
  }

  getResume(id: number): Observable<ResumeDetail> {
    return this.http.get<ResumeDetail>(`${this.baseUrl}/${id}`);
  }

  createResume(data: ResumeCreateRequest): Observable<Resume> {
    return this.http.post<Resume>(this.baseUrl, data);
  }

  createResumeWithFile(data: ResumeCreateRequest, file?: File): Observable<ResumeDetail> {
    const formData = new FormData();
    formData.append('data', new Blob([JSON.stringify(data)], { type: 'application/json' }));
    if (file) {
      formData.append('file', file, file.name);
    }
    return this.http.post<ResumeDetail>(`${this.baseUrl}/with-file`, formData);
  }

  uploadResumeFile(id: number, file: File): Observable<ResumeDetail> {
    const formData = new FormData();
    formData.append('file', file, file.name);
    return this.http.post<ResumeDetail>(`${this.baseUrl}/${id}/upload`, formData);
  }

  parsePreview(file: File): Observable<ParsedResumePreview> {
    const formData = new FormData();
    formData.append('file', file, file.name);
    return this.http.post<ParsedResumePreview>(`${this.baseUrl}/parse-preview`, formData);
  }

  updateResume(id: number, data: ResumeUpdateRequest): Observable<ResumeDetail> {
    return this.http.put<ResumeDetail>(`${this.baseUrl}/${id}`, data);
  }

  deleteResume(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }

  getResumeCount(): Observable<ResumeCountResponse> {
    return this.http.get<ResumeCountResponse>(`${this.baseUrl}/count`);
  }

  downloadResumeFile(id: number): Observable<Blob> {
    return this.http.get(`${this.baseUrl}/${id}/download`, {
      responseType: 'blob'
    });
  }
}
