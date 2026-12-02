import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiService, SERVER_STARTING_MESSAGE } from './api.service';
import { BackendConnectionState, HealthCheckResponse } from '../models/health.model';

describe('ApiService - Backend Wake-Up & Health Check Reliability', () => {
  let service: ApiService;
  let httpTestingController: HttpTestingController;

  const mockUpResponse: HealthCheckResponse = {
    status: 'UP',
    service: 'careeriq-backend',
    version: '1.0.0',
    timestamp: '2026-12-02T13:00:00Z',
    environment: 'running'
  };

  beforeEach(() => {
    vi.useFakeTimers();
    localStorage.clear();

    TestBed.configureTestingModule({
      providers: [
        ApiService,
        provideHttpClient(),
        provideHttpClientTesting()
      ]
    });

    service = TestBed.inject(ApiService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTestingController.verify();
    TestBed.resetTestingModule();
    vi.useRealTimers();
    localStorage.clear();
  });

  it('should emit Connecting initially and transition to CONNECTED immediately when backend is UP', () => {
    let latestState: BackendConnectionState | undefined;
    const sub = service.connectionState$.subscribe((state) => {
      latestState = state;
    });

    expect(latestState?.status).toBe('CONNECTING');
    expect(latestState?.statusLabel).toBe('Connecting');

    const req = httpTestingController.expectOne(`${service.apiBaseUrl}/health`);
    expect(req.request.method).toBe('GET');
    req.flush(mockUpResponse);

    expect(latestState?.status).toBe('CONNECTED');
    expect(latestState?.statusLabel).toBe('CONNECTED');
    expect(latestState?.data).toEqual(mockUpResponse);

    // Ensure no further retries are scheduled once connected
    vi.advanceTimersByTime(30_000);
    httpTestingController.expectNone(`${service.apiBaseUrl}/health`);
    sub.unsubscribe();
  });

  it('should transition from Connecting to Waking up backend during a slow initial response and stop retrying on success', () => {
    const states: BackendConnectionState[] = [];
    const sub = service.connectionState$.subscribe((state) => states.push(state));

    const req = httpTestingController.expectOne(`${service.apiBaseUrl}/health`);
    expect(states[states.length - 1].status).toBe('CONNECTING');
    expect(states[states.length - 1].statusLabel).toBe('Connecting');

    // Advance past WAKING_UP_NOTICE_DELAY_MS (3.5s) while first probe is still waiting
    vi.advanceTimersByTime(4_000);
    expect(states[states.length - 1].status).toBe('WAKING_UP');
    expect(states[states.length - 1].statusLabel).toBe('Waking up backend');

    // Backend finishes waking up at ~6s
    vi.advanceTimersByTime(2_000);
    req.flush(mockUpResponse);

    expect(states[states.length - 1].status).toBe('CONNECTED');
    expect(states[states.length - 1].statusLabel).toBe('CONNECTED');

    // No duplicate or follow-up retries after CONNECTED
    vi.advanceTimersByTime(20_000);
    httpTestingController.expectNone(`${service.apiBaseUrl}/health`);
    sub.unsubscribe();
  });

  it('should retry sequentially with a 9s delay during cold start and connect when backend becomes available', () => {
    const states: BackendConnectionState[] = [];
    const sub = service.connectionState$.subscribe((state) => states.push(state));

    // Attempt 1 fails with status 0 (backend still spinning up)
    const req1 = httpTestingController.expectOne(`${service.apiBaseUrl}/health`);
    req1.error(new ProgressEvent('error'), { status: 0, statusText: 'Unknown Error' });

    expect(states[states.length - 1].status).toBe('WAKING_UP');
    expect(states[states.length - 1].statusLabel).toBe('Waking up backend');
    expect(states[states.length - 1].errorKind).toBe('UNAVAILABLE');

    // Before 9s delay elapses, no retry is dispatched
    vi.advanceTimersByTime(8_500);
    httpTestingController.expectNone(`${service.apiBaseUrl}/health`);

    // After 9s delay completes, Attempt 2 is dispatched
    vi.advanceTimersByTime(500);
    const req2 = httpTestingController.expectOne(`${service.apiBaseUrl}/health`);
    req2.flush(mockUpResponse);

    expect(states[states.length - 1].status).toBe('CONNECTED');
    expect(states[states.length - 1].statusLabel).toBe('CONNECTED');

    // Stop retrying immediately on success
    vi.advanceTimersByTime(20_000);
    httpTestingController.expectNone(`${service.apiBaseUrl}/health`);
    sub.unsubscribe();
  });

  it('should handle per-request timeouts, retry within 120s window, and show friendly message without HTTP undefined when window expires', () => {
    let latestState: BackendConnectionState | undefined;
    const sub = service.connectionState$.subscribe((state) => {
      latestState = state;
    });
    const getStatus = () => latestState?.status;

    // Simulate consecutive request timeouts across the 120s startup window
    let safetyIterations = 0;
    while (getStatus() !== 'DISCONNECTED' && safetyIterations < 15) {
      safetyIterations++;
      const pending = httpTestingController.match(`${service.apiBaseUrl}/health`);
      expect(pending.length).toBeLessThanOrEqual(1);

      // Advance past per-request timeout (15s) to trigger RxJS TimeoutError
      vi.advanceTimersByTime(15_000);
      if (getStatus() !== 'DISCONNECTED') {
        expect(getStatus()).toBe('WAKING_UP');
        expect(latestState?.errorKind).toBe('TIMEOUT');
        // Advance past 9s retry delay
        vi.advanceTimersByTime(9_000);
      }
    }

    expect(latestState?.status).toBe('DISCONNECTED');
    expect(latestState?.errorKind).toBe('TIMEOUT');
    expect(latestState?.errorMessage).toBe(SERVER_STARTING_MESSAGE);
    expect(latestState?.errorMessage).not.toContain('HTTP undefined');
    expect(latestState?.errorMessage).not.toContain('undefined');

    // Ensure no endless polling continues after DISCONNECTED
    vi.advanceTimersByTime(30_000);
    httpTestingController.expectNone(`${service.apiBaseUrl}/health`);
    sub.unsubscribe();
  });

  it('should classify HTTP errors separately from unavailable and timeout errors without HTTP undefined', () => {
    let latestState: BackendConnectionState | undefined;
    const sub = service.connectionState$.subscribe((state) => {
      latestState = state;
    });

    // 404 is an explicit HTTP error from a running server -> stops without burning 120s
    const req1 = httpTestingController.expectOne(`${service.apiBaseUrl}/health`);
    req1.flush({ message: 'Not found' }, { status: 404, statusText: 'Not Found' });

    expect(latestState?.status).toBe('DISCONNECTED');
    expect(latestState?.errorKind).toBe('HTTP_ERROR');
    expect(latestState?.httpStatus).toBe(404);
    expect(latestState?.errorDetail).toContain('HTTP 404');
    expect(latestState?.errorMessage).toBe(SERVER_STARTING_MESSAGE);
    expect(latestState?.errorMessage).not.toContain('HTTP undefined');
    sub.unsubscribe();
  });

  it('should prevent duplicate simultaneous health-check requests while connecting or waking up', () => {
    const results1: BackendConnectionState[] = [];
    const results2: BackendConnectionState[] = [];
    const results3: BackendConnectionState[] = [];

    // Constructor already started one request; trigger two concurrent checkHealth() calls
    const s1 = service.checkHealth().subscribe((s) => results1.push(s));
    const s2 = service.checkHealth().subscribe((s) => results2.push(s));

    // Only a SINGLE HTTP GET /health request should exist
    const req1 = httpTestingController.expectOne(`${service.apiBaseUrl}/health`);

    // Even if Attempt 1 fails and enters 9s retry wait, calling checkHealth() must not duplicate
    req1.error(new ProgressEvent('error'), { status: 503, statusText: 'Service Unavailable' });
    const s3 = service.checkHealth().subscribe((s) => results3.push(s));

    httpTestingController.expectNone(`${service.apiBaseUrl}/health`);

    // Advance 9s for the single scheduled retry
    vi.advanceTimersByTime(9_000);
    const req2 = httpTestingController.expectOne(`${service.apiBaseUrl}/health`);
    req2.flush(mockUpResponse);

    expect(results1[results1.length - 1].status).toBe('CONNECTED');
    expect(results2[results2.length - 1].status).toBe('CONNECTED');
    expect(results3[results3.length - 1].status).toBe('CONNECTED');

    s1.unsubscribe();
    s2.unsubscribe();
    s3.unsubscribe();
  });

  it('should allow manual retry after disconnection and connect when backend comes online', () => {
    let latestState: BackendConnectionState | undefined;
    const sub = service.connectionState$.subscribe((state) => {
      latestState = state;
    });

    // Force initial check to fail with 404 -> DISCONNECTED
    const initialReq = httpTestingController.expectOne(`${service.apiBaseUrl}/health`);
    initialReq.flush({}, { status: 404, statusText: 'Not Found' });
    expect(latestState?.status).toBe('DISCONNECTED');

    // Trigger manual retry
    let retryResult: BackendConnectionState | undefined;
    const retrySub = service.checkHealth().subscribe((res) => {
      retryResult = res;
    });

    expect(latestState?.status).toBe('CONNECTING');
    const retryReq = httpTestingController.expectOne(`${service.apiBaseUrl}/health`);
    retryReq.flush(mockUpResponse);

    expect(retryResult?.status).toBe('CONNECTED');
    expect(latestState?.status).toBe('CONNECTED');

    sub.unsubscribe();
    retrySub.unsubscribe();
  });

  it('should sanitize unavailable and timeout errors in standard REST calls without HTTP undefined', () => {
    // Drain initial health check
    httpTestingController.expectOne(`${service.apiBaseUrl}/health`).flush(mockUpResponse);

    let capturedError: Error | undefined;
    service.get('/jobs').subscribe({
      error: (err) => {
        capturedError = err;
      }
    });

    const jobReq = httpTestingController.expectOne(`${service.apiBaseUrl}/jobs`);
    jobReq.error(new ProgressEvent('error'), { status: 0, statusText: 'Unknown Error' });

    expect(capturedError?.message).toBe(SERVER_STARTING_MESSAGE);
    expect(capturedError?.message).not.toContain('undefined');
  });
});
