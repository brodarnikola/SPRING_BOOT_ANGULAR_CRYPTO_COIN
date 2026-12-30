import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, switchMap, throwError } from 'rxjs';
import { environment } from '../enviroments';
import { AUTH_URL, AuthService } from './auth.service';

/** Adds the access token to API requests. On a 401 it refreshes the token and repeats the request once. */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  // Never send the token to other servers, or to the auth endpoints, which work with the cookie.
  if (!request.url.startsWith(`${environment.apiUrl}/`) || request.url.startsWith(`${AUTH_URL}/`)) {
    return next(request);
  }
  const auth = inject(AuthService);
  const router = inject(Router);
  const sentToken = auth.accessToken;

  return next(withToken(request, sentToken)).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status !== 401) {
        return throwError(() => error);
      }
      // Another request may have refreshed the token while this one was on its way.
      if (auth.accessToken && auth.accessToken !== sentToken) {
        return next(withToken(request, auth.accessToken));
      }
      return auth.refresh().pipe(
        catchError((refreshError: HttpErrorResponse) => {
          if (refreshError.status === 401) {
            router.navigate(['/login'], { queryParams: { returnUrl: router.url } });
          }
          return throwError(() => refreshError);
        }),
        switchMap(() => next(withToken(request, auth.accessToken)))
      );
    })
  );
};

function withToken(request: HttpRequest<unknown>, token: string | null): HttpRequest<unknown> {
  return token ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : request;
}
