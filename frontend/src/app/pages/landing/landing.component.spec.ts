import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { BehaviorSubject, of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { LandingPageComponent } from './landing.component';
import { ApiService } from '../../core/services/api.service';
import { AuthService } from '../../core/services/auth.service';
import { BackendConnectionState } from '../../core/models/health.model';

describe('LandingPageComponent - Backend-Independent Public Render', () => {
  let component: LandingPageComponent;
  let fixture: ComponentFixture<LandingPageComponent>;
  let connectionStateSubject: BehaviorSubject<BackendConnectionState>;
  let apiServiceMock: any;
  let authServiceMock: any;

  beforeEach(async () => {
    connectionStateSubject = new BehaviorSubject<BackendConnectionState>({
      status: 'CONNECTING',
      statusLabel: 'Connecting'
    });

    apiServiceMock = {
      connectionState$: connectionStateSubject.asObservable(),
      waitForBackendReady$: vi.fn().mockReturnValue(of(true)),
      checkHealth: vi.fn().mockReturnValue(of({ status: 'CONNECTED' }))
    };

    authServiceMock = {
      isAuthenticated: vi.fn().mockReturnValue(false),
      openLoginModal: vi.fn()
    };

    await TestBed.configureTestingModule({
      imports: [LandingPageComponent],
      providers: [
        provideRouter([]),
        { provide: ApiService, useValue: apiServiceMock },
        { provide: AuthService, useValue: authServiceMock }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(LandingPageComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  function expectNoInfrastructureIndicators(el: HTMLElement): void {
    const text = el.textContent || '';
    expect(el.querySelector('.live-status-card')).toBeNull();
    expect(el.querySelector('.status-offline-alert')).toBeNull();
    expect(el.querySelector('.status-waking-notice')).toBeNull();
    expect(el.querySelector('#btn-retry-connection')).toBeNull();
    expect(text).not.toContain('Spring Boot REST API');
    expect(text).not.toContain('CONNECTING');
    expect(text).not.toContain('Waking up backend');
    expect(text).not.toContain('DISCONNECTED');
    expect(text).not.toContain('Retry Connection');
    expect(text).not.toContain('HTTP undefined');
  }

  it('should render public landing page immediately while backend is starting', () => {
    connectionStateSubject.next({ status: 'WAKING_UP', statusLabel: 'WAKING_UP', attempt: 2 });
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('#landing-page-root')).toBeTruthy();
    expect(el.querySelector('#hero-launch-careeriq-btn')).toBeTruthy();
    expect(el.querySelector('#hero-resumes-btn')).toBeTruthy();
    expectNoInfrastructureIndicators(el);
  });

  it('should render public landing page normally while backend is unavailable without status cards or banners', () => {
    connectionStateSubject.next({
      status: 'DISCONNECTED',
      statusLabel: 'DISCONNECTED',
      errorKind: 'TIMEOUT',
      errorMessage: 'Service unavailable'
    });
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('#landing-page-root')).toBeTruthy();
    expect(el.querySelectorAll('.feature-card').length).toBe(5);
    expect(el.querySelector('#bottom-launch-careeriq-btn')).toBeTruthy();
    expectNoInfrastructureIndicators(el);
  });

  it('should render cleanly once backend becomes CONNECTED without displaying status panels', () => {
    connectionStateSubject.next({ status: 'CONNECTED', statusLabel: 'CONNECTED' });
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('#landing-page-root')).toBeTruthy();
    expectNoInfrastructureIndicators(el);
  });
});
