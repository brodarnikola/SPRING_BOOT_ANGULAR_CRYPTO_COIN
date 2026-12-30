import { inject } from '@angular/core';
import { CanActivateFn, Router, UrlTree } from '@angular/router';
import { map } from 'rxjs';
import { AuthService, CurrentUser } from './auth.service';

/** Guards only choose which page to show. The server has to protect the data itself. */
function guard(check: (user: CurrentUser, router: Router) => boolean | UrlTree): CanActivateFn {
  return (_route, state) => {
    const auth = inject(AuthService);
    const router = inject(Router);
    return auth.restoreSession().pipe(map(() => {
      const user = auth.user();
      return user
        ? check(user, router)
        : router.createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
    }));
  };
}

export const loggedInGuard = guard(() => true);

/** Sends normal users to their own wallet. */
export const adminGuard = guard((user, router) => user.isAdmin || router.createUrlTree(['/my-wallet']));
