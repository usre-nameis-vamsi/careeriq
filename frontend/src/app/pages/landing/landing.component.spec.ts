import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { BehaviorSubject, of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { LandingPageComponent } from './landing.component';
import { ApiService } from '../../core/services/api.service';
import { AuthService } from '../../core/services/auth.service';
import { BackendConnectionState } from '../../core/models/health.model';

describe('LandingPageComponent - Spring Boot Status Section & Raw Error Suppression', () => {
  let component: LandingPageComponent;
  let fixture: ComponentFixture<LandingPageComponent>;
  let connectionStateSubject: BehaviorSubject<BackendConnectionState>;
  let apiServiceMock: any;
  let authServiceMock: any;

  beforeEach(async () => {
    connectionStateSubject = new BehaviorSubject<BackendConnectionState>({
      status: 'CONNECTING'
    });

    apiServiceMock = {
      connectionState$: connectionStateSubject.asObservable(),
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

  it('should display Spring Boot REST API CONNECTING indicator while checking', () => {
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('.live-status-card')).toBeTruthy();
    expect(el.querySelector('.status-label')?.textContent?.trim()).toBe('Spring Boot REST API');
    expect(el.querySelector('.status-value')?.textContent?.trim()).toBe('CONNECTING');
    expect(el.querySelector('.status-offline-alert')).toBeNull();
  });

  it('should preserve Connected indicator when backend is CONNECTED', () => {
    connectionStateSubject.next({ status: 'CONNECTED' });
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    const badge = el.querySelector('.status-value');
    expect(badge?.textContent?.trim()).toBe('CONNECTED');
    expect(badge?.classList.contains('badge-success')).toBe(true);
    expect(el.querySelector('.status-dot.up')).toBeTruthy();
    expect(el.querySelector('.status-offline-alert')).toBeNull();
  });

  it('should preserve Disconnected indicator and Retry Connection button while suppressing raw backend error messages', () => {
    connectionStateSubject.next({
      status: 'DISCONNECTED',
      errorMessage: 'Backend responded with HTTP undefined: Timeout has occurred'
    });
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    const badge = el.querySelector('.status-value');
    expect(badge?.textContent?.trim()).toBe('DISCONNECTED');
    expect(badge?.classList.contains('badge-danger')).toBe(true);
    expect(el.querySelector('.status-dot.down')).toBeTruthy();

    const text = el.textContent || '';
    expect(text).not.toContain('Backend responded with HTTP undefined');
    expect(text).not.toContain('Timeout has occurred');
    expect(el.querySelector('.status-offline-alert p')).toBeNull();

    const retryBtn = el.querySelector('#btn-retry-connection') as HTMLButtonElement;
    expect(retryBtn).toBeTruthy();
    expect(retryBtn.textContent?.trim()).toBe('Retry Connection');
    retryBtn.click();
    expect(apiServiceMock.checkHealth).toHaveBeenCalledTimes(1);
  });
});
