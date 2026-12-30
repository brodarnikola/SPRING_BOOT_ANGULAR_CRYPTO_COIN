import { inject } from '@angular/core';
import { ActivatedRouteSnapshot, CanActivateFn, Router, UrlTree } from '@angular/router';
import { map } from 'rxjs';
import { AuthService, CurrentUser } from './auth.service';

/** Guards only choose which page to show. The server has to protect the data itself. */
function guard(check: (user: CurrentUser, router: Router, route: ActivatedRouteSnapshot) => boolean | UrlTree): CanActivateFn {
  return (route, state) => {
    const auth = inject(AuthService);
    const router = inject(Router);
    return auth.restoreSession().pipe(map(() => {
      const user = auth.user();
      return user
        ? check(user, router, route)
        : router.createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
    }));
  };
}

export const loggedInGuard = guard(() => true);

/** Sends normal users to their own wallet. */
export const adminGuard = guard((user, router) =>
  user.isAdmin || router.createUrlTree(['/user-info', user.id]));

/** Lets normal users open only their own wallet. */
export const ownWalletGuard = guard((user, router, route) =>
  user.isAdmin || Number(route.paramMap.get('id')) === user.id || router.createUrlTree(['/user-info', user.id]));
