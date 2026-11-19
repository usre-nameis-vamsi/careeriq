import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { BehaviorSubject, Observable, catchError, map, of, tap, throwError, timeout } from 'rxjs';
import { environment } from '../../../environments/environment';
import { BackendConnectionState, HealthCheckResponse } from '../models/health.model';

@Injectable({
  providedIn: 'root'
})
export class ApiService {
  private http = inject(HttpClient);

  private baseUrlKey = 'careeriq_api_base_url';
  private _apiBaseUrl = localStorage.getItem(this.baseUrlKey) || environment.apiBaseUrl;

  private connectionStateSubject = new BehaviorSubject<BackendConnectionState>({
    status: 'CONNECTING'
  });

  public connectionState$ = this.connectionStateSubject.asObservable();

  constructor() {
    this.checkHealth().subscribe();
  }

  public get apiBaseUrl(): string {
    return this._apiBaseUrl;
  }

  public setApiBaseUrl(newUrl: string): void {
    this._apiBaseUrl = newUrl.replace(/\/+$/, '');
    localStorage.setItem(this.baseUrlKey, this._apiBaseUrl);
    this.checkHealth().subscribe();
  }

  /**
   * Pings the Spring Boot health-check REST endpoint
   */
  public checkHealth(): Observable<BackendConnectionState> {
    this.connectionStateSubject.next({
      status: 'CONNECTING',
      lastChecked: new Date()
    });

    const startTime = performance.now();
    const url = `${this._apiBaseUrl}/health`;

    return this.http.get<HealthCheckResponse>(url).pipe(
      timeout(5000),
      map((response) => {
        const responseTimeMs = Math.round(performance.now() - startTime);
        const newState: BackendConnectionState = {
          status: 'CONNECTED',
          data: response,
          lastChecked: new Date(),
          responseTimeMs
        };
        this.connectionStateSubject.next(newState);
        return newState;
      }),
      catchError((error: HttpErrorResponse) => {
        const responseTimeMs = Math.round(performance.now() - startTime);
        let errorMsg = 'Could not establish connection to the Spring Boot backend.';
        if (error.status === 0) {
          errorMsg = `Backend is currently offline or unreachable at ${url}. Start the Spring Boot server using '.\\mvnw.cmd spring-boot:run'.`;
        } else if (error.status === 404) {
          errorMsg = `Health endpoint not found at ${url}. Check API routing configuration.`;
        } else {
          errorMsg = `Backend responded with HTTP ${error.status}: ${error.statusText || error.message}`;
        }

        const failureState: BackendConnectionState = {
          status: 'DISCONNECTED',
          errorMessage: errorMsg,
          lastChecked: new Date(),
          responseTimeMs
        };
        this.connectionStateSubject.next(failureState);
        return of(failureState);
      })
    );
  }

  public get<T>(endpoint: string): Observable<T> {
    return this.http.get<T>(`${this._apiBaseUrl}${endpoint}`).pipe(
      catchError(this.handleError)
    );
  }

  public post<T>(endpoint: string, body: any): Observable<T> {
    return this.http.post<T>(`${this._apiBaseUrl}${endpoint}`, body).pipe(
      catchError(this.handleError)
    );
  }

  public put<T>(endpoint: string, body: any): Observable<T> {
    return this.http.put<T>(`${this._apiBaseUrl}${endpoint}`, body).pipe(
      catchError(this.handleError)
    );
  }

  public delete<T>(endpoint: string): Observable<T> {
    return this.http.delete<T>(`${this._apiBaseUrl}${endpoint}`).pipe(
      catchError(this.handleError)
    );
  }

  private handleError(error: HttpErrorResponse): Observable<never> {
    let message = 'An unexpected error occurred.';
    if (error.error instanceof ErrorEvent) {
      message = `Client error: ${error.error.message}`;
    } else {
      message = error.error?.message || `Server error (${error.status}): ${error.message}`;
    }
    return throwError(() => new Error(message));
  }
}
