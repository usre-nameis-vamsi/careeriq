import { Component, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { ApiService } from '../../../core/services/api.service';
import { ThemeService } from '../../../core/services/theme.service';

interface NavItem {
  path: string;
  label: string;
  badge?: string;
  icon: string;
}

@Component({
  selector: 'app-sidebar',
  standalone: true,
  imports: [CommonModule, RouterLink, RouterLinkActive],
  template: `
    <!-- Mobile Navigation Bar / Trigger for Smaller Screens -->
    <div class="mobile-nav-bar">
      <button class="mobile-sidebar-toggle btn btn-secondary btn-sm" (click)="toggleMobileDrawer()" aria-label="Toggle App Navigation">
        <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
          <line x1="3" y1="12" x2="21" y2="12"></line>
          <line x1="3" y1="6" x2="21" y2="6"></line>
          <line x1="3" y1="18" x2="21" y2="18"></line>
        </svg>
        <span>Platform Menu</span>
      </button>
      <span class="mobile-current-brand">CareerIQ Navigation</span>
    </div>

    <!-- Mobile Drawer Backdrop -->
    <div class="mobile-drawer-backdrop" *ngIf="isMobileDrawerOpen" (click)="closeMobileDrawer()"></div>

    <!-- Main Sidebar Container -->
    <aside class="sidebar-container glass-panel" [class.mobile-open]="isMobileDrawerOpen" [class.collapsed]="isCollapsed">
      <!-- Mobile Close Header -->
      <div class="mobile-drawer-header">
        <div class="drawer-title">
          <span class="brand-name">Career<span class="brand-accent">IQ</span></span>
        </div>
        <button class="btn btn-ghost btn-sm close-btn" (click)="closeMobileDrawer()" aria-label="Close navigation">
          ✕
        </button>
      </div>

      <!-- Desktop Collapse/Expand Header -->
      <div class="sidebar-header-desktop">
        <span class="nav-category-title" *ngIf="!isCollapsed">MAIN NAVIGATION</span>
        <button
          class="collapse-toggle-btn"
          (click)="toggleCollapse()"
          [attr.aria-label]="isCollapsed ? 'Expand sidebar navigation' : 'Collapse sidebar navigation'"
          [title]="isCollapsed ? 'Expand sidebar' : 'Collapse sidebar'">
          <svg *ngIf="!isCollapsed" viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
            <polyline points="15 18 9 12 15 6"></polyline>
          </svg>
          <svg *ngIf="isCollapsed" viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
            <polyline points="9 18 15 12 9 6"></polyline>
          </svg>
        </button>
      </div>

      <!-- Section: Navigation List -->
      <div class="sidebar-section">
        <nav class="nav-menu">
          <a *ngFor="let item of navItems"
             [routerLink]="item.path"
             routerLinkActive="active"
             [routerLinkActiveOptions]="{ exact: item.path === '/dashboard' }"
             (click)="closeMobileDrawer()"
             [attr.title]="isCollapsed ? item.label : null"
             class="nav-item">
            <span class="nav-icon" [ngSwitch]="item.icon">
              <!-- Dashboard -->
              <svg *ngSwitchCase="'dashboard'" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
                <rect x="3" y="3" width="7" height="7"></rect><rect x="14" y="3" width="7" height="7"></rect><rect x="14" y="14" width="7" height="7"></rect><rect x="3" y="14" width="7" height="7"></rect>
              </svg>
              <!-- Resumes -->
              <svg *ngSwitchCase="'resumes'" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path><polyline points="14 2 14 8 20 8"></polyline><line x1="16" y1="13" x2="8" y2="13"></line><line x1="16" y1="17" x2="8" y2="17"></line><polyline points="10 9 9 9 8 9"></polyline>
              </svg>
              <!-- Jobs -->
              <svg *ngSwitchCase="'jobs'" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
                <rect x="2" y="7" width="20" height="14" rx="2" ry="2"></rect><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"></path>
              </svg>
              <!-- Match Analysis -->
              <svg *ngSwitchCase="'match-analysis'" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
                <polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"></polygon>
              </svg>
              <!-- Applications -->
              <svg *ngSwitchCase="'applications'" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"></path><polyline points="22 4 12 14.01 9 11.01"></polyline>
              </svg>
              <!-- Interview Prep -->
              <svg *ngSwitchCase="'interview-prep'" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"></path>
              </svg>
            </span>
            <span class="nav-label">{{ item.label }}</span>
            <span *ngIf="item.badge" class="badge badge-primary">{{ item.badge }}</span>
          </a>
        </nav>
      </div>
    </aside>
  `,
  styles: [`
    .mobile-nav-bar {
      display: none;
      align-items: center;
      justify-content: space-between;
      margin-bottom: 16px;
      padding: 10px 16px;
      border-radius: var(--radius-md);
      background: var(--bg-card);
      border: 1px solid var(--border-subtle);
    }

    .mobile-current-brand {
      font-size: 0.85rem;
      font-weight: 600;
      color: var(--text-secondary);
    }

    .mobile-drawer-header {
      display: none;
      align-items: center;
      justify-content: space-between;
      padding-bottom: 16px;
      margin-bottom: 16px;
      border-bottom: 1px solid var(--border-subtle);
    }

    .brand-name {
      font-size: 1.2rem;
      font-weight: 800;
    }

    .brand-accent {
      background: linear-gradient(135deg, #818cf8 0%, #38bdf8 100%);
      -webkit-background-clip: text;
      -webkit-text-fill-color: transparent;
    }

    .sidebar-header-desktop {
      display: flex;
      align-items: center;
      justify-content: space-between;
      margin-bottom: 8px;
      padding: 0 4px;
      min-height: 28px;
    }

    .collapse-toggle-btn {
      background: rgba(255, 255, 255, 0.05);
      border: 1px solid var(--border-subtle);
      color: var(--text-secondary);
      border-radius: var(--radius-sm);
      width: 28px;
      height: 28px;
      display: flex;
      align-items: center;
      justify-content: center;
      cursor: pointer;
      transition: all var(--transition-fast);
      margin-left: auto;
    }

    .collapse-toggle-btn:hover {
      color: var(--text-primary);
      background: rgba(255, 255, 255, 0.1);
      border-color: var(--border-medium);
    }

    .sidebar-container {
      width: 260px;
      min-width: 260px;
      height: calc(100vh - 110px);
      position: sticky;
      top: 96px;
      padding: 16px 14px;
      display: flex;
      flex-direction: column;
      justify-content: flex-start;
      overflow-y: auto;
      z-index: 100;
      transition: width var(--transition-normal), min-width var(--transition-normal), padding var(--transition-normal);
    }

    .sidebar-container.collapsed {
      width: 74px;
      min-width: 74px;
      padding: 16px 8px;
    }

    .sidebar-container.collapsed .sidebar-header-desktop {
      justify-content: center;
    }

    .sidebar-container.collapsed .collapse-toggle-btn {
      margin: 0 auto;
    }

    .sidebar-container.collapsed .nav-label,
    .sidebar-container.collapsed .badge,
    .sidebar-container.collapsed .sidebar-footer {
      display: none !important;
    }

    .sidebar-container.collapsed .nav-item {
      justify-content: center;
      padding: 12px;
      gap: 0;
    }

    .sidebar-container.collapsed .nav-item.active {
      border-left: none;
      border-bottom: 3px solid var(--primary);
    }

    .nav-category-title {
      font-size: 0.72rem;
      font-weight: 700;
      color: var(--text-muted);
      letter-spacing: 0.08em;
      padding-left: 12px;
      margin-bottom: 0;
      display: block;
    }

    .nav-menu {
      display: flex;
      flex-direction: column;
      gap: 6px;
    }

    .nav-item {
      display: flex;
      align-items: center;
      gap: 12px;
      padding: 10px 14px;
      color: var(--text-secondary);
      text-decoration: none;
      font-size: 0.9rem;
      font-weight: 500;
      border-radius: var(--radius-md);
      transition: all var(--transition-fast);
      position: relative;
    }

    .nav-item:hover {
      color: var(--text-primary);
      background: rgba(255, 255, 255, 0.05);
      transform: translateX(3px);
    }

    .nav-item.active {
      color: #ffffff;
      background: linear-gradient(90deg, rgba(99, 102, 241, 0.22) 0%, rgba(139, 92, 246, 0.1) 100%);
      border-left: 3px solid var(--primary);
      font-weight: 600;
    }

    .nav-icon {
      display: flex;
      align-items: center;
      justify-content: center;
      color: currentColor;
    }

    .nav-label {
      flex: 1;
    }

    .sidebar-footer {
      margin-top: 24px;
      border-top: 1px solid var(--border-subtle);
      padding-top: 16px;
    }

    .server-card {
      background: rgba(15, 23, 42, 0.6);
      border: 1px solid var(--border-subtle);
      border-radius: var(--radius-md);
      padding: 12px;
    }

    .server-card-header {
      display: flex;
      align-items: center;
      gap: 8px;
      margin-bottom: 4px;
    }

    .server-title {
      font-size: 0.8rem;
      font-weight: 600;
      color: var(--text-primary);
    }

    .server-subtitle {
      font-size: 0.75rem;
      color: var(--text-secondary);
      font-family: var(--font-mono);
      margin-bottom: 8px;
    }

    .server-subtitle.offline {
      color: #fb7185;
    }

    .recheck-btn {
      width: 100%;
      font-size: 0.75rem;
      padding: 4px 8px;
      border: 1px solid var(--border-subtle);
      border-radius: var(--radius-sm);
    }

    @media (max-width: 900px) {
      .mobile-nav-bar {
        display: flex;
      }

      .mobile-drawer-backdrop {
        position: fixed;
        top: 0;
        left: 0;
        right: 0;
        bottom: 0;
        background: rgba(0, 0, 0, 0.75);
        backdrop-filter: blur(4px);
        z-index: 1050;
      }

      .mobile-drawer-header {
        display: flex;
      }

      .sidebar-container {
        position: fixed;
        top: 0;
        left: 0;
        bottom: 0;
        height: 100vh;
        width: 280px;
        min-width: 280px;
        background: #0d121f;
        box-shadow: var(--shadow-lg);
        z-index: 1100;
        transform: translateX(-100%);
        transition: transform 0.28s cubic-bezier(0.4, 0, 0.2, 1);
        border-radius: 0;
      }

      .sidebar-container.mobile-open {
        transform: translateX(0);
      }
    }
  `]
})
export class SidebarComponent implements OnInit {
  public apiService = inject(ApiService);
  public themeService = inject(ThemeService);
  public isMobileDrawerOpen = false;
  public isCollapsed = false;

  navItems: NavItem[] = [
    { path: '/dashboard', label: 'Dashboard', icon: 'dashboard' },
    { path: '/resumes', label: 'Resumes', icon: 'resumes' },
    { path: '/jobs', label: 'Jobs', badge: 'Active', icon: 'jobs' },
    { path: '/match-analysis', label: 'Match Analysis', badge: 'AI', icon: 'match-analysis' },
    { path: '/applications', label: 'Applications', icon: 'applications' },
    { path: '/interview-prep', label: 'Interview Prep', icon: 'interview-prep' }
  ];

  ngOnInit(): void {
    this.themeService.sidebarCollapsed$.subscribe((collapsed) => {
      this.isCollapsed = collapsed;
    });
  }

  toggleCollapse(): void {
    this.themeService.toggleSidebar();
  }

  toggleMobileDrawer(): void {
    this.isMobileDrawerOpen = !this.isMobileDrawerOpen;
  }

  closeMobileDrawer(): void {
    this.isMobileDrawerOpen = false;
  }

  recheckBackend(): void {
    this.apiService.checkHealth().subscribe();
  }
}
