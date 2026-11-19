import { Component, Input } from '@angular/core';
import { CommonModule } from '@angular/common';

@Component({
  selector: 'app-loading-state',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="loading-container glass-panel" [id]="id || 'loading-state'">
      <div class="spinner-wrapper">
        <div class="pulse-ring"></div>
        <div class="glow-orb"></div>
      </div>
      <h3 class="loading-title">{{ title || 'Loading Information...' }}</h3>
      <p class="loading-message">{{ message || 'Communicating with CareerIQ services...' }}</p>
    </div>
  `,
  styles: [`
    .loading-container {
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      padding: 48px 24px;
      text-align: center;
      margin: 20px 0;
      min-height: 220px;
    }

    .spinner-wrapper {
      position: relative;
      width: 56px;
      height: 56px;
      margin-bottom: 20px;
      display: flex;
      align-items: center;
      justify-content: center;
    }

    .pulse-ring {
      position: absolute;
      width: 100%;
      height: 100%;
      border-radius: 50%;
      border: 3px solid rgba(99, 102, 241, 0.2);
      border-top-color: var(--primary);
      border-right-color: var(--accent-cyan);
      animation: spin 1s infinite linear;
    }

    .glow-orb {
      width: 22px;
      height: 22px;
      background: var(--primary-gradient);
      border-radius: 50%;
      box-shadow: 0 0 16px rgba(99, 102, 241, 0.6);
      animation: pulseGlow 1.8s infinite ease-in-out;
    }

    .loading-title {
      font-size: 1.15rem;
      font-weight: 600;
      color: var(--text-primary);
      margin-bottom: 6px;
    }

    .loading-message {
      font-size: 0.9rem;
      color: var(--text-secondary);
      max-width: 400px;
    }
  `]
})
export class LoadingStateComponent {
  @Input() id?: string;
  @Input() title?: string;
  @Input() message?: string;
}
