import { HttpInterceptorFn, HttpErrorResponse } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const authService = inject(AuthService);
  const router = inject(Router);
  const token = authService.getToken();

  const isHealthEndpoint = req.url.endsWith('/health') || req.url.includes('/api/health');

  let authReq = req;
  if (token && !isHealthEndpoint) {
    authReq = req.clone({
      headers: req.headers.set('Authorization', `Bearer ${token}`)
    });
  }

  return next(authReq).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401 && !isHealthEndpoint) {
        const isAuthEndpoint = req.url.includes('/auth/login') ||
                               req.url.includes('/auth/register') ||
                               req.url.includes('/auth/forgot-password') ||
                               req.url.includes('/auth/verify-otp') ||
                               req.url.includes('/auth/reset-password') ||
                               req.url.includes('/auth/oauth2/');
        if (!isAuthEndpoint) {
          authService.logout();
          const returnUrl = router.url && router.url !== '/' ? router.url : '/dashboard';
          authService.openLoginModal(returnUrl);
          router.navigate(['/'], { queryParams: { returnUrl, auth: 'login' } });
        }
      }
      return throwError(() => error);
    })
  );
};
