import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { BehaviorSubject, Observable, catchError, finalize, map, tap, throwError } from 'rxjs';
import { ApiService } from './api.service';
import {
  AiErrorResponse,
  AiRequest,
  AiResponse,
  AiStatusResponse
} from '../models/ai.model';

@Injectable({
  providedIn: 'root'
})
export class AiService {
  private http = inject(HttpClient);
  private apiService = inject(ApiService);

  private statusSubject = new BehaviorSubject<AiStatusResponse | null>(null);
  public status$ = this.statusSubject.asObservable();

  private isValidatingSubject = new BehaviorSubject<boolean>(false);
  public isValidating$ = this.isValidatingSubject.asObservable();

  private isGeneratingSubject = new BehaviorSubject<boolean>(false);
  public isGenerating$ = this.isGeneratingSubject.asObservable();

  private lastErrorSubject = new BehaviorSubject<string | null>(null);
  public lastError$ = this.lastErrorSubject.asObservable();

  private get aiBaseUrl(): string {
    return `${this.apiService.apiBaseUrl}/ai`;
  }

  /**
   * Retrieves current AI status and cached connectivity state from the backend.
   */
  public getAiStatus(): Observable<AiStatusResponse> {
    return this.http.get<AiStatusResponse>(`${this.aiBaseUrl}/status`).pipe(
      tap((status) => {
        this.statusSubject.next(status);
        this.lastErrorSubject.next(null);
      }),
      catchError((error: HttpErrorResponse) => {
        const errorMsg = this.extractErrorMessage(error);
        this.lastErrorSubject.next(errorMsg);
        return throwError(() => error);
      })
    );
  }

  /**
   * Performs an active roundtrip verification of the Gemini API using a lightweight test prompt.
   */
  public validateConnection(): Observable<AiStatusResponse> {
    this.isValidatingSubject.next(true);
    this.lastErrorSubject.next(null);

    return this.http.post<AiStatusResponse>(`${this.aiBaseUrl}/validate-connection`, {}).pipe(
      tap((status) => {
        this.statusSubject.next(status);
      }),
      catchError((error: HttpErrorResponse) => {
        const errorMsg = this.extractErrorMessage(error);
        this.lastErrorSubject.next(errorMsg);
        // Also update local cached status if returned
        if (this.statusSubject.value) {
          this.statusSubject.next({
            ...this.statusSubject.value,
            connectionStatus: 'UNAVAILABLE',
            message: errorMsg
          });
        }
        return throwError(() => error);
      }),
      finalize(() => {
        this.isValidatingSubject.next(false);
      })
    );
  }

  /**
   * Sends a prompt and context to the Gemini AI backend.
   */
  public generate(request: AiRequest): Observable<AiResponse> {
    this.isGeneratingSubject.next(true);
    this.lastErrorSubject.next(null);

    return this.http.post<AiResponse>(`${this.aiBaseUrl}/generate`, request).pipe(
      catchError((error: HttpErrorResponse) => {
        const errorMsg = this.extractErrorMessage(error);
        this.lastErrorSubject.next(errorMsg);
        return throwError(() => error);
      }),
      finalize(() => {
        this.isGeneratingSubject.next(false);
      })
    );
  }

  /**
   * Extracts user-friendly error message from backend response.
   */
  public extractErrorMessage(error: HttpErrorResponse): string {
    if (error.error && typeof error.error === 'object') {
      const aiError = error.error as AiErrorResponse;
      if (aiError.message) {
        return aiError.message;
      }
      if ((error.error as any).error) {
        return (error.error as any).error;
      }
    }
    if (error.status === 0) {
      return 'Unable to reach the CareerIQ backend server. Please verify backend is running on port 8080.';
    }
    if (error.status === 401) {
      return 'Session expired or unauthorized. Please log in again to use AI features.';
    }
    if (error.status === 503) {
      return 'Google Gemini API is not configured on the backend server. Set GEMINI_API_KEY environment variable.';
    }
    if (error.status === 429) {
      return 'Gemini API rate limit or quota exceeded. Please wait a moment and try again.';
    }
    return error.message || 'An unexpected error occurred while communicating with the AI service.';
  }

  /**
   * Clears the current error state.
   */
  public clearError(): void {
    this.lastErrorSubject.next(null);
  }
}
