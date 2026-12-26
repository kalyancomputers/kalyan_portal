import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

/** Only chooses the right page. The server checks the role itself. */
export const adminGuard: CanActivateFn = () => {
  return inject(AuthService).user()?.role === 'ADMIN' || inject(Router).createUrlTree(['/']);
};
