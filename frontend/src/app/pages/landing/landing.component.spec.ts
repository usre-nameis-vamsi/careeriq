import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { BehaviorSubject, of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { LandingPageComponent } from './landing.component';
import { ApiService, SERVER_STARTING_MESSAGE } from '../../core/services/api.service';
import { AuthService } from '../../core/services/auth.service';
import { BackendConnectionState } from '../../core/models/health.model';

describe('LandingPageComponent - Public Render & Backend Wake-Up Status', () => {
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
      checkHealth: vi.fn().mockReturnValue(of({ status: 'CONNECTED', statusLabel: 'CONNECTED' }))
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

  it('should render the public homepage immediately while backend is Connecting', () => {
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('#landing-page-root')).toBeTruthy();
    expect(el.querySelector('#hero-launch-careeriq-btn')).toBeTruthy();
    expect(el.querySelector('.status-value')?.textContent?.trim()).toBe('Connecting');
    expect(el.querySelector('.status-offline-alert')).toBeNull();
  });

  it('should display Waking up backend notice without blocking landing page', () => {
    connectionStateSubject.next({
      status: 'WAKING_UP',
      statusLabel: 'Waking up backend',
      statusDetail: 'Waking up backend... Retrying in 9s (attempt 2).'
    });
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('.status-value')?.textContent?.trim()).toBe('Waking up backend');
    expect(el.querySelector('.status-waking-notice')?.textContent).toContain('Retrying in 9s');
    expect(el.querySelector('#hero-launch-careeriq-btn')).toBeTruthy();
  });

  it('should display CONNECTED when backend responds successfully', () => {
    connectionStateSubject.next({
      status: 'CONNECTED',
      statusLabel: 'CONNECTED'
    });
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    const badge = el.querySelector('.status-value');
    expect(badge?.textContent?.trim()).toBe('CONNECTED');
    expect(badge?.classList.contains('badge-success')).toBe(true);
    expect(el.querySelector('.status-offline-alert')).toBeNull();
  });

  it('should display friendly starting message and working Retry Connection button when DISCONNECTED', () => {
    connectionStateSubject.next({
      status: 'DISCONNECTED',
      statusLabel: 'DISCONNECTED',
      errorKind: 'TIMEOUT',
      errorMessage: SERVER_STARTING_MESSAGE
    });
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    const alert = el.querySelector('.status-offline-alert');
    expect(alert).toBeTruthy();
    expect(alert?.textContent).toContain(SERVER_STARTING_MESSAGE);
    expect(alert?.textContent).not.toContain('HTTP undefined');

    const retryBtn = el.querySelector('#btn-retry-connection') as HTMLButtonElement;
    expect(retryBtn).toBeTruthy();
    retryBtn.click();

    expect(apiServiceMock.checkHealth).toHaveBeenCalledTimes(1);
  });
});
