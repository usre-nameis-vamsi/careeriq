import { Component, EventEmitter, Input, Output } from '@angular/core';
import { CommonModule } from '@angular/common';

@Component({
  selector: 'app-error-state',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="error-container glass-panel" [id]="id || 'error-state'">
      <div class="error-icon-circle">
        <svg viewBox="0 0 24 24" width="30" height="30" fill="none" stroke="currentColor" stroke-width="2">
          <circle cx="12" cy="12" r="10"></circle>
          <line x1="12" y1="8" x2="12" y2="12"></line>
          <line x1="12" y1="16" x2="12.01" y2="16"></line>
        </svg>
      </div>
      <h3 class="error-title">{{ title || 'Connection or Service Error' }}</h3>
      <p class="error-message">{{ message }}</p>
      <div *ngIf="actionLabel" class="error-actions">
        <button class="btn btn-outline-primary" (click)="onRetry()">
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
            <polyline points="23 4 23 10 17 10"></polyline>
            <polyline points="1 20 1 14 7 14"></polyline>
            <path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15"></path>
          </svg>
          <span>{{ actionLabel }}</span>
        </button>
      </div>
    </div>
  `,
  styles: [`
    .error-container {
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      padding: 40px 24px;
      text-align: center;
      margin: 20px 0;
      border: 1px solid rgba(244, 63, 94, 0.3);
      background: rgba(244, 63, 94, 0.04);
    }

    .error-icon-circle {
      width: 58px;
      height: 58px;
      border-radius: 50%;
      background: rgba(244, 63, 94, 0.12);
      border: 1px solid rgba(244, 63, 94, 0.35);
      display: flex;
      align-items: center;
      justify-content: center;
      color: var(--accent-rose);
      margin-bottom: 18px;
    }

    .error-title {
      font-size: 1.15rem;
      font-weight: 700;
      color: var(--text-primary);
      margin-bottom: 8px;
    }

    .error-message {
      font-size: 0.9rem;
      color: var(--text-secondary);
      max-width: 520px;
      margin-bottom: 20px;
      font-family: var(--font-sans);
      word-break: break-word;
    }

    .error-actions {
      display: flex;
      gap: 12px;
    }
  `]
})
export class ErrorStateComponent {
  @Input() id?: string;
  @Input() title?: string;
  @Input({ required: true }) message!: string;
  @Input() actionLabel: string = 'Retry';
  @Output() retryClicked = new EventEmitter<void>();

  onRetry(): void {
    this.retryClicked.emit();
  }
}
