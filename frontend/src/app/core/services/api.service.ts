import { Injectable, OnDestroy, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import {
  BehaviorSubject,
  Observable,
  Subject,
  TimeoutError,
  catchError,
  defer,
  filter,
  finalize,
  map,
  of,
  shareReplay,
  switchMap,
  take,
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
import {
  SERVICE_UNAVAILABLE_MESSAGE,
  formatFriendlyError
} from '../utils/error-utils';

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
    statusLabel: 'Connecting'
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
   * Emits true once the backend silently reports healthy, or false if the
   * bounded startup window expires without a successful response.
   */
  public waitForBackendReady$(): Observable<boolean> {
    return this.connectionState$.pipe(
      filter((state) => state.status === 'CONNECTED' || state.status === 'DISCONNECTED'),
      take(1),
      map((state) => state.status === 'CONNECTED')
    );
  }

  /**
   * Silently probes the health-check endpoint in the background with bounded
   * sequential retries up to 120 seconds, preventing duplicate simultaneous calls.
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
    let coldStartTimerSub: { unsubscribe(): void } | null = null;

    this.connectionStateSubject.next({
      status: 'CONNECTING',
      statusLabel: 'Connecting',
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
            this.connectionStateSubject.next({
              status: 'WAKING_UP',
              statusLabel: 'WAKING_UP',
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
                  statusLabel: 'WAKING_UP',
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
        detailMessage: 'Health check request timed out.',
        userMessage: SERVICE_UNAVAILABLE_MESSAGE
      };
    }

    if (error instanceof HttpErrorResponse) {
      if (error.status === 0 || error.status === 502 || error.status === 503 || error.status === 504 || error.status === 200) {
        return {
          kind: 'UNAVAILABLE',
          retryable: true,
          httpStatus: error.status,
          detailMessage: 'Service temporarily unavailable.',
          userMessage: SERVICE_UNAVAILABLE_MESSAGE
        };
      }

      if (typeof error.status === 'number' && error.status > 0) {
        return {
          kind: 'HTTP_ERROR',
          retryable: error.status >= 500,
          httpStatus: error.status,
          detailMessage: `Unexpected response (${error.status}).`,
          userMessage: formatFriendlyError(error, SERVICE_UNAVAILABLE_MESSAGE)
        };
      }
    }

    return {
      kind: 'UNAVAILABLE',
      retryable: true,
      detailMessage: 'Service temporarily unavailable.',
      userMessage: SERVICE_UNAVAILABLE_MESSAGE
    };
  }

  public get<T>(endpoint: string): Observable<T> {
    return this.http.get<T>(`${this._apiBaseUrl}${endpoint}`).pipe(
      catchError((err) => this.handleError(err))
    );
  }

  public post<T>(endpoint: string, body: any): Observable<T> {
    return this.http.post<T>(`${this._apiBaseUrl}${endpoint}`, body).pipe(
      catchError((err) => this.handleError(err))
    );
  }

  public put<T>(endpoint: string, body: any): Observable<T> {
    return this.http.put<T>(`${this._apiBaseUrl}${endpoint}`, body).pipe(
      catchError((err) => this.handleError(err))
    );
  }

  public delete<T>(endpoint: string): Observable<T> {
    return this.http.delete<T>(`${this._apiBaseUrl}${endpoint}`).pipe(
      catchError((err) => this.handleError(err))
    );
  }

  private handleError(error: unknown): Observable<never> {
    return throwError(() => new Error(formatFriendlyError(error)));
  }
}
