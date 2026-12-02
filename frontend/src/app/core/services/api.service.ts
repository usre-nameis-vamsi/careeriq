import { Injectable, OnDestroy, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import {
  BehaviorSubject,
  Observable,
  Subject,
  Subscription,
  TimeoutError,
  catchError,
  defer,
  finalize,
  map,
  of,
  shareReplay,
  switchMap,
  takeUntil,
  throwError,
  timeout,
  timer
} from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  BackendConnectionState,
  HealthCheckResponse,
  HealthErrorKind
} from '../models/health.model';

export const SERVER_STARTING_MESSAGE =
  'CareerIQ is online. The application server is starting. Please try again shortly.';

interface HealthErrorClassification {
  kind: HealthErrorKind;
  retryable: boolean;
  httpStatus?: number;
  detailMessage: string;
  userMessage: string;
}

@Injectable({
  providedIn: 'root'
})
export class ApiService implements OnDestroy {
  private http = inject(HttpClient);

  private baseUrlKey = 'careeriq_api_base_url';
  private _apiBaseUrl = localStorage.getItem(this.baseUrlKey) || environment.apiBaseUrl;

  public readonly STARTUP_TIMEOUT_MS = 120_000;
  public readonly REQUEST_TIMEOUT_MS = 15_000;
  public readonly RETRY_DELAY_MS = 9_000;
  public readonly WAKING_UP_NOTICE_DELAY_MS = 3_500;

  private connectionStateSubject = new BehaviorSubject<BackendConnectionState>({
    status: 'CONNECTING',
    statusLabel: 'Connecting',
    statusDetail: 'Checking Spring Boot REST API availability...'
  });

  public connectionState$ = this.connectionStateSubject.asObservable();

  private activeHealthCheck$: Observable<BackendConnectionState> | null = null;
  private cancelHealthCheck$ = new Subject<void>();

  constructor() {
    this.checkHealth().subscribe();
  }

  ngOnDestroy(): void {
    this.cancelHealthCheck$.next();
    this.cancelHealthCheck$.complete();
    this.activeHealthCheck$ = null;
  }

  public get apiBaseUrl(): string {
    return this._apiBaseUrl;
  }

  public setApiBaseUrl(newUrl: string): void {
    this._apiBaseUrl = newUrl.replace(/\/+$/, '');
    localStorage.setItem(this.baseUrlKey, this._apiBaseUrl);
    this.cancelHealthCheck$.next();
    this.activeHealthCheck$ = null;
    this.checkHealth().subscribe();
  }

  /**
   * Pings the Spring Boot health-check REST endpoint with controlled cold-start retries
   * up to 120 seconds, preventing duplicate simultaneous health-check requests.
   */
  public checkHealth(): Observable<BackendConnectionState> {
    if (this.activeHealthCheck$) {
      return this.activeHealthCheck$;
    }

    const shared$ = this.runHealthCheckFlow().pipe(
      takeUntil(this.cancelHealthCheck$),
      finalize(() => {
        if (this.activeHealthCheck$ === shared$) {
          this.activeHealthCheck$ = null;
        }
      }),
      shareReplay({ bufferSize: 1, refCount: true })
    );

    this.activeHealthCheck$ = shared$;
    return shared$;
  }

  private runHealthCheckFlow(): Observable<BackendConnectionState> {
    const flowStartMs = Date.now();
    let coldStartTimerSub: Subscription | null = null;

    this.connectionStateSubject.next({
      status: 'CONNECTING',
      statusLabel: 'Connecting',
      statusDetail: 'Checking Spring Boot REST API availability...',
      attempt: 1,
      elapsedSeconds: 0,
      lastChecked: new Date()
    });

    const executeAttempt = (attempt: number): Observable<BackendConnectionState> => {
      const elapsedMs = Date.now() - flowStartMs;
      const remainingMs = Math.max(1000, this.STARTUP_TIMEOUT_MS - elapsedMs);
      const attemptTimeoutMs = Math.min(this.REQUEST_TIMEOUT_MS, remainingMs);
      const attemptStartPerf = performance.now();
      const url = `${this._apiBaseUrl}/health`;

      if (attempt === 1) {
        coldStartTimerSub?.unsubscribe();
        coldStartTimerSub = timer(this.WAKING_UP_NOTICE_DELAY_MS).subscribe(() => {
          const current = this.connectionStateSubject.value;
          if (current.status === 'CONNECTING') {
            this.connectionStateSubject.next({
              ...current,
              status: 'WAKING_UP',
              statusLabel: 'Waking up backend',
              statusDetail: 'Waking up backend server. Cold starts on the free tier may take up to 1–2 minutes...',
              elapsedSeconds: Math.round((Date.now() - flowStartMs) / 1000)
            });
          }
        });
      }

      return this.http.get<HealthCheckResponse>(url).pipe(
        timeout(attemptTimeoutMs),
        map((response) => {
          coldStartTimerSub?.unsubscribe();
          coldStartTimerSub = null;
          const responseTimeMs = Math.round(performance.now() - attemptStartPerf);
          const connectedState: BackendConnectionState = {
            status: 'CONNECTED',
            statusLabel: 'CONNECTED',
            statusDetail: 'Spring Boot REST API is online and ready.',
            data: response,
            attempt,
            elapsedSeconds: Math.round((Date.now() - flowStartMs) / 1000),
            lastChecked: new Date(),
            responseTimeMs
          };
          this.connectionStateSubject.next(connectedState);
          return connectedState;
        }),
        catchError((error: unknown) => {
          coldStartTimerSub?.unsubscribe();
          coldStartTimerSub = null;

          const classified = this.classifyHealthError(error);
          const nowElapsedMs = Date.now() - flowStartMs;
          const remainingAfterDelayMs = this.STARTUP_TIMEOUT_MS - nowElapsedMs - this.RETRY_DELAY_MS;

          if (classified.retryable && remainingAfterDelayMs >= 1000) {
            const nextAttempt = attempt + 1;
            const retryDelaySec = Math.round(this.RETRY_DELAY_MS / 1000);
            this.connectionStateSubject.next({
              status: 'WAKING_UP',
              statusLabel: 'Waking up backend',
              statusDetail: `Waking up backend... Retrying in ${retryDelaySec}s (attempt ${nextAttempt}).`,
              errorKind: classified.kind,
              attempt,
              elapsedSeconds: Math.round(nowElapsedMs / 1000),
              lastChecked: new Date()
            });

            return timer(this.RETRY_DELAY_MS).pipe(
              switchMap(() => {
                const retryElapsedMs = Date.now() - flowStartMs;
                this.connectionStateSubject.next({
                  status: 'WAKING_UP',
                  statusLabel: 'Waking up backend',
                  statusDetail: `Waking up backend (attempt ${nextAttempt})...`,
                  attempt: nextAttempt,
                  elapsedSeconds: Math.round(retryElapsedMs / 1000),
                  lastChecked: new Date()
                });
                return executeAttempt(nextAttempt);
              })
            );
          }

          const responseTimeMs = Math.round(performance.now() - attemptStartPerf);
          const failureState: BackendConnectionState = {
            status: 'DISCONNECTED',
            statusLabel: 'DISCONNECTED',
            errorMessage: classified.userMessage,
            errorDetail: classified.detailMessage,
            errorKind: classified.kind,
            httpStatus: classified.httpStatus,
            attempt,
            elapsedSeconds: Math.round(nowElapsedMs / 1000),
            lastChecked: new Date(),
            responseTimeMs
          };
          this.connectionStateSubject.next(failureState);
          return of(failureState);
        })
      );
    };

    return defer(() => executeAttempt(1)).pipe(
      finalize(() => {
        coldStartTimerSub?.unsubscribe();
        coldStartTimerSub = null;
      })
    );
  }

  private classifyHealthError(error: unknown): HealthErrorClassification {
    if (error instanceof TimeoutError || (error as { name?: string })?.name === 'TimeoutError') {
      return {
        kind: 'TIMEOUT',
        retryable: true,
        detailMessage: 'Connection attempt timed out while waiting for the backend server to respond.',
        userMessage: SERVER_STARTING_MESSAGE
      };
    }

    if (error instanceof HttpErrorResponse) {
      if (error.status === 0) {
        return {
          kind: 'UNAVAILABLE',
          retryable: true,
          httpStatus: 0,
          detailMessage: 'Backend server is currently unreachable or waking up.',
          userMessage: SERVER_STARTING_MESSAGE
        };
      }

      if (error.status === 502 || error.status === 503 || error.status === 504 || error.status === 200) {
        return {
          kind: 'UNAVAILABLE',
          retryable: true,
          httpStatus: error.status,
          detailMessage: `Application server is temporarily unavailable while starting (HTTP ${error.status}).`,
          userMessage: SERVER_STARTING_MESSAGE
        };
      }

      if (typeof error.status === 'number' && error.status > 0) {
        return {
          kind: 'HTTP_ERROR',
          retryable: error.status >= 500,
          httpStatus: error.status,
          detailMessage:
            error.status === 404
              ? 'Health endpoint returned HTTP 404 Not Found.'
              : `Backend returned HTTP ${error.status}${error.statusText ? ' ' + error.statusText : ''}.`,
          userMessage: SERVER_STARTING_MESSAGE
        };
      }
    }

    return {
      kind: 'UNAVAILABLE',
      retryable: true,
      detailMessage: 'Backend server could not be reached.',
      userMessage: SERVER_STARTING_MESSAGE
    };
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

  private handleError(error: unknown): Observable<never> {
    let message = 'An unexpected error occurred.';

    if (error instanceof TimeoutError || (error as { name?: string })?.name === 'TimeoutError') {
      message = SERVER_STARTING_MESSAGE;
    } else if (error instanceof HttpErrorResponse) {
      if (error.error instanceof ErrorEvent) {
        message = `Client error: ${error.error.message}`;
      } else if (error.status === 0 || error.status === 502 || error.status === 503 || error.status === 504) {
        message = SERVER_STARTING_MESSAGE;
      } else if (typeof error.status === 'number' && error.status > 0) {
        message = error.error?.message || `Server error (${error.status}): ${error.statusText || error.message}`;
      } else {
        message = error.error?.message || error.message || message;
      }
    } else if (error instanceof Error) {
      message = error.message || message;
    }

    return throwError(() => new Error(message));
  }
}
