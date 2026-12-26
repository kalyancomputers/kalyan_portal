import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

// These only choose the right page. The server checks the role itself.

/** Engineers start on their projects, they have no dashboard. */
export const dashboardGuard: CanActivateFn = () => {
  return inject(AuthService).user()?.role === 'ENGINEER'
    ? inject(Router).createUrlTree(['/projects'])
    : true;
};

export const projectsGuard: CanActivateFn = () => {
  return inject(AuthService).user()?.role === 'OFFICER'
    ? inject(Router).createUrlTree(['/'])
    : true;
};
