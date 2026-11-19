import { inject } from '@angular/core';
import { CanActivateFn, Router, ActivatedRouteSnapshot, RouterStateSnapshot } from '@angular/router';
import { AuthService } from '../services/auth.service';

export const authGuard: CanActivateFn = (route: ActivatedRouteSnapshot, state: RouterStateSnapshot) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (authService.isAuthenticated()) {
    return true;
  }

  const targetUrl = state.url && state.url !== '/' ? state.url : '/dashboard';
  authService.openLoginModal(targetUrl);
  return router.createUrlTree(['/'], {
    queryParams: { returnUrl: targetUrl, auth: 'login' }
  });
};
