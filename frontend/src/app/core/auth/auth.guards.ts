import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

// These only choose the right page. The server checks every request itself.

/** For normal screens: logged in, and not with a temporary password. */
export const readyToWorkGuard: CanActivateFn = (route, state) => {
  const user = inject(AuthService).user();
  return user?.mustChangePassword
    ? inject(Router).createUrlTree(['/change-password'])
    : loggedInGuard(route, state);
};

export const loggedInGuard: CanActivateFn = (_route, state) => {
  return inject(AuthService).user()
    ? true
    : inject(Router).createUrlTree(['/login'], {
        queryParams: state.url === '/' ? {} : { returnUrl: state.url },
      });
};

export const loggedOutGuard: CanActivateFn = () => {
  return inject(AuthService).user() ? inject(Router).createUrlTree(['/']) : true;
};
