import { Injectable } from '@angular/core';

@Injectable({
  providedIn: 'root'
})
export class ModalService {
  private activeModalCount = 0;
  private savedScrollY = 0;

  /**
   * Locks background scrolling when a modal opens, capturing the current viewport scroll position.
   * Compares client width to window width to compensate for scrollbar removal and prevent content jumps.
   */
  lockScroll(): void {
    if (this.activeModalCount === 0) {
      this.savedScrollY = window.scrollY || document.documentElement.scrollTop || 0;
      const scrollbarWidth = window.innerWidth - document.documentElement.clientWidth;
      if (scrollbarWidth > 0) {
        document.body.style.paddingRight = `${scrollbarWidth}px`;
      }
      document.body.style.overflow = 'hidden';
      document.body.classList.add('modal-open');
    }
    this.activeModalCount++;
  }

  /**
   * Restores background scrolling and original scroll position when the last active modal closes.
   */
  unlockScroll(): void {
    if (this.activeModalCount > 0) {
      this.activeModalCount--;
    }
    if (this.activeModalCount === 0) {
      document.body.style.overflow = '';
      document.body.style.paddingRight = '';
      document.body.classList.remove('modal-open');
      window.scrollTo({
        top: this.savedScrollY,
        left: 0,
        behavior: 'instant' as ScrollBehavior
      });
    }
  }

  /**
   * Emergency reset if component unmounts unexpectedly.
   */
  forceUnlock(): void {
    this.activeModalCount = 0;
    document.body.style.overflow = '';
    document.body.style.paddingRight = '';
    document.body.classList.remove('modal-open');
  }

  isLocked(): boolean {
    return this.activeModalCount > 0;
  }
}
