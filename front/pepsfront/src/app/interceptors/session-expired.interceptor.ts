/**
 * @author María Paz MUÑOZ ESPEJO
 * @description Redirects to /login when the backend answers 401 Unauthorized,
 * which means the HttpOnly jwt cookie is missing or has expired.
 *
 * Calls to /auth/* are left alone: AuthService already handles a failed login
 * and the initial /auth/me session check itself.
 */
import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { Injector, inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { AuthService } from '../services/auth';

export const sessionExpiredInterceptor: HttpInterceptorFn = (req, next) => {
  // AuthService is resolved lazily: it uses HttpClient in its constructor, so
  // injecting it eagerly here would create a circular dependency.
  const injector = inject(Injector);

  return next(req).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && error.status === 401 && !req.url.includes('/auth/')) {
        const authService = injector.get(AuthService);
        const router = injector.get(Router);
        if (authService.isAuthenticated()) {
          authService.expireSession();
          const returnUrl = router.url.startsWith('/login') ? undefined : router.url;
          router.navigate(['/login'], { queryParams: returnUrl ? { returnUrl } : {} });
        }
      }
      return throwError(() => error);
    }),
  );
};
