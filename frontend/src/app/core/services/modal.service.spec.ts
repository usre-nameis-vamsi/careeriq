import { TestBed } from '@angular/core/testing';
import { ModalService } from './modal.service';

describe('ModalService', () => {
  let service: ModalService;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(ModalService);
    service.forceUnlock();
  });

  afterEach(() => {
    service.forceUnlock();
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('should lock body scroll and add modal-open class when lockScroll is called', () => {
    service.lockScroll();
    expect(service.isLocked()).toBe(true);
    expect(document.body.style.overflow).toBe('hidden');
    expect(document.body.classList.contains('modal-open')).toBe(true);
  });

  it('should unlock body scroll and remove modal-open class when unlockScroll is called', () => {
    service.lockScroll();
    service.unlockScroll();
    expect(service.isLocked()).toBe(false);
    expect(document.body.style.overflow).toBe('');
    expect(document.body.classList.contains('modal-open')).toBe(false);
  });

  it('should handle nested modals without unlocking prematurely', () => {
    service.lockScroll(); // Modal 1
    service.lockScroll(); // Modal 2
    expect(service.isLocked()).toBe(true);

    service.unlockScroll(); // Close Modal 2
    expect(service.isLocked()).toBe(true);
    expect(document.body.style.overflow).toBe('hidden');

    service.unlockScroll(); // Close Modal 1
    expect(service.isLocked()).toBe(false);
    expect(document.body.style.overflow).toBe('');
    expect(document.body.classList.contains('modal-open')).toBe(false);
  });

  it('should force reset on forceUnlock', () => {
    service.lockScroll();
    service.lockScroll();
    service.forceUnlock();
    expect(service.isLocked()).toBe(false);
    expect(document.body.style.overflow).toBe('');
    expect(document.body.classList.contains('modal-open')).toBe(false);
  });
});
