import { HttpInterceptorFn, HttpErrorResponse } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const authService = inject(AuthService);
  const router = inject(Router);
  const token = authService.getToken();

  let authReq = req;
  if (token) {
    authReq = req.clone({
      headers: req.headers.set('Authorization', `Bearer ${token}`)
    });
  }

  return next(authReq).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401) {
        const isAuthEndpoint = req.url.includes('/auth/login') ||
                               req.url.includes('/auth/register') ||
                               req.url.includes('/auth/forgot-password') ||
                               req.url.includes('/auth/reset-password');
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
