import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TimeoutError } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiService } from './api.service';
import { BackendConnectionState, HealthCheckResponse } from '../models/health.model';
import {
  INTERNAL_ERROR_MESSAGE,
  REQUEST_TIMEOUT_MESSAGE,
  SERVICE_UNAVAILABLE_MESSAGE,
  formatFriendlyError
} from '../utils/error-utils';

describe('ApiService - Silent Backend Initialization & Error Resilience', () => {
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

  it('should emit CONNECTING initially and transition to CONNECTED immediately when backend is UP', () => {
    let latestState: BackendConnectionState | undefined;
    let readyResult: boolean | undefined;
    const sub = service.connectionState$.subscribe((state) => {
      latestState = state;
    });
    const readySub = service.waitForBackendReady$().subscribe((ready) => {
      readyResult = ready;
    });

    expect(latestState?.status).toBe('CONNECTING');

    const req = httpTestingController.expectOne(`${service.apiBaseUrl}/health`);
    expect(req.request.method).toBe('GET');
    req.flush(mockUpResponse);

    expect(latestState?.status).toBe('CONNECTED');
    expect(latestState?.data).toEqual(mockUpResponse);
    expect(readyResult).toBe(true);

    // Ensure no endless polling continues once connected
    vi.advanceTimersByTime(30_000);
    httpTestingController.expectNone(`${service.apiBaseUrl}/health`);
    sub.unsubscribe();
    readySub.unsubscribe();
  });

  it('should handle delayed backend startup and resolve CONNECTED without extra retries', () => {
    const states: BackendConnectionState[] = [];
    const sub = service.connectionState$.subscribe((state) => states.push(state));

    const req = httpTestingController.expectOne(`${service.apiBaseUrl}/health`);
    expect(states[states.length - 1].status).toBe('CONNECTING');

    // Slow initial response past 3.5s
    vi.advanceTimersByTime(4_000);
    expect(states[states.length - 1].status).toBe('WAKING_UP');

    // Backend responds at ~6s
    vi.advanceTimersByTime(2_000);
    req.flush(mockUpResponse);

    expect(states[states.length - 1].status).toBe('CONNECTED');

    vi.advanceTimersByTime(20_000);
    httpTestingController.expectNone(`${service.apiBaseUrl}/health`);
    sub.unsubscribe();
  });

  it('should retry sequentially with 9s delay on transient 502/503/504/0 and connect when backend recovers', () => {
    const states: BackendConnectionState[] = [];
    const sub = service.connectionState$.subscribe((state) => states.push(state));

    // Attempt 1 fails with 503
    const req1 = httpTestingController.expectOne(`${service.apiBaseUrl}/health`);
    req1.error(new ProgressEvent('error'), { status: 503, statusText: 'Service Unavailable' });

    expect(states[states.length - 1].status).toBe('WAKING_UP');
    expect(states[states.length - 1].errorKind).toBe('UNAVAILABLE');

    vi.advanceTimersByTime(8_500);
    httpTestingController.expectNone(`${service.apiBaseUrl}/health`);

    vi.advanceTimersByTime(500);
    const req2 = httpTestingController.expectOne(`${service.apiBaseUrl}/health`);
    req2.flush(mockUpResponse);

    expect(states[states.length - 1].status).toBe('CONNECTED');

    vi.advanceTimersByTime(20_000);
    httpTestingController.expectNone(`${service.apiBaseUrl}/health`);
    sub.unsubscribe();
  });

  it('should stop retrying after the 120s startup deadline and emit false on waitForBackendReady$', () => {
    let latestState: BackendConnectionState | undefined;
    let readyResult: boolean | undefined;
    const sub = service.connectionState$.subscribe((state) => {
      latestState = state;
    });
    const readySub = service.waitForBackendReady$().subscribe((ready) => {
      readyResult = ready;
    });
    const getStatus = () => latestState?.status;

    let safetyIterations = 0;
    while (getStatus() !== 'DISCONNECTED' && safetyIterations < 15) {
      safetyIterations++;
      const pending = httpTestingController.match(`${service.apiBaseUrl}/health`);
      expect(pending.length).toBeLessThanOrEqual(1);

      vi.advanceTimersByTime(15_000);
      if (getStatus() !== 'DISCONNECTED') {
        expect(getStatus()).toBe('WAKING_UP');
        expect(latestState?.errorKind).toBe('TIMEOUT');
        vi.advanceTimersByTime(9_000);
      }
    }

    expect(latestState?.status).toBe('DISCONNECTED');
    expect(latestState?.errorKind).toBe('TIMEOUT');
    expect(latestState?.errorMessage).toBe(SERVICE_UNAVAILABLE_MESSAGE);
    expect(readyResult).toBe(false);

    // Bounded: no further requests after deadline
    vi.advanceTimersByTime(30_000);
    httpTestingController.expectNone(`${service.apiBaseUrl}/health`);
    sub.unsubscribe();
    readySub.unsubscribe();
  });

  it('should prevent duplicate simultaneous health-check requests while connecting or waiting to retry', () => {
    const results1: BackendConnectionState[] = [];
    const results2: BackendConnectionState[] = [];
    const results3: BackendConnectionState[] = [];

    const s1 = service.checkHealth().subscribe((s) => results1.push(s));
    const s2 = service.checkHealth().subscribe((s) => results2.push(s));

    const req1 = httpTestingController.expectOne(`${service.apiBaseUrl}/health`);
    req1.error(new ProgressEvent('error'), { status: 0, statusText: 'Unknown Error' });

    const s3 = service.checkHealth().subscribe((s) => results3.push(s));
    httpTestingController.expectNone(`${service.apiBaseUrl}/health`);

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

  it('should handle HTTP 401, 403, 500, 502, 503, 504, and timeout errors without leaking URLs or raw HTTP messages', () => {
    httpTestingController.expectOne(`${service.apiBaseUrl}/health`).flush(mockUpResponse);

    const statusExpectations: Array<{ status: number; expected: string }> = [
      { status: 401, expected: 'Authentication required. Please sign in and try again.' },
      { status: 403, expected: 'You do not have permission to perform this action.' },
      { status: 500, expected: INTERNAL_ERROR_MESSAGE },
      { status: 502, expected: SERVICE_UNAVAILABLE_MESSAGE },
      { status: 503, expected: SERVICE_UNAVAILABLE_MESSAGE },
      { status: 504, expected: SERVICE_UNAVAILABLE_MESSAGE },
      { status: 0, expected: SERVICE_UNAVAILABLE_MESSAGE }
    ];

    for (const item of statusExpectations) {
      let capturedError: Error | undefined;
      service.get(`/test-${item.status}`).subscribe({
        error: (err) => {
          capturedError = err;
        }
      });

      const req = httpTestingController.expectOne(`${service.apiBaseUrl}/test-${item.status}`);
      req.flush(
        item.status === 500 ? { message: 'java.lang.NullPointerException at com.careeriq.Test' } : null,
        { status: item.status, statusText: 'Error' }
      );

      expect(capturedError?.message).toBe(item.expected);
      expect(capturedError?.message).not.toContain('http://');
      expect(capturedError?.message).not.toContain('https://');
      expect(capturedError?.message).not.toContain('HTTP undefined');
      expect(capturedError?.message).not.toContain('NullPointerException');
    }

    expect(formatFriendlyError(new TimeoutError())).toBe(REQUEST_TIMEOUT_MESSAGE);
  });
});
