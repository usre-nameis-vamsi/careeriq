import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterOutlet, NavigationEnd } from '@angular/router';
import { filter } from 'rxjs';
import { NavbarComponent } from './shared/components/navbar/navbar.component';
import { SidebarComponent } from './shared/components/sidebar/sidebar.component';
import { ThemeService } from './core/services/theme.service';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, RouterOutlet, NavbarComponent, SidebarComponent],
  templateUrl: './app.component.html',
  styleUrl: './app.component.css'
})
export class AppComponent {
  private router = inject(Router);
  public themeService = inject(ThemeService);
  isLandingPage = true;

  constructor() {
    this.updateLandingState(this.router.url);
    this.router.events.pipe(
      filter(event => event instanceof NavigationEnd)
    ).subscribe((event: any) => {
      const url = event.urlAfterRedirects || event.url || '';
      this.updateLandingState(url);
    });
  }

  private updateLandingState(rawUrl: string): void {
    const url = (rawUrl || '').split('?')[0].split('#')[0];
    this.isLandingPage = url === '' || url === '/' || url === '/welcome' || url.startsWith('/welcome') || url.startsWith('/landing');
  }
}
