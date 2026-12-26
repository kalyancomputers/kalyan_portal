import { Routes } from '@angular/router';
import { adminGuard } from './core/auth/admin.guard';
import { loggedInGuard, loggedOutGuard, readyToWorkGuard } from './core/auth/auth.guards';
import { ENGINEERS, OFFICERS } from './features/people/people.models';

export const routes: Routes = [
  {
    path: 'login',
    title: 'Sign in - Kalyan Computers Portal',
    canActivate: [loggedOutGuard],
    loadComponent: () => import('./features/auth/login-page').then((m) => m.LoginPage),
  },
  {
    path: 'change-password',
    title: 'Change password - Kalyan Computers Portal',
    canActivate: [loggedInGuard],
    loadComponent: () =>
      import('./features/auth/change-password-page').then((m) => m.ChangePasswordPage),
  },
  {
    // Every other screen goes here, as a child of the page with the top bar
    path: '',
    canActivate: [readyToWorkGuard],
    loadComponent: () => import('./layout/main-layout').then((m) => m.MainLayout),
    children: [
      {
        path: '',
        title: 'Dashboard - Kalyan Computers Portal',
        loadComponent: () => import('./features/home/home-page').then((m) => m.HomePage),
      },
      {
        path: 'locations',
        title: 'Divisions & Talukas - Kalyan Computers Portal',
        canActivate: [adminGuard],
        loadComponent: () =>
          import('./features/locations/locations-page').then((m) => m.LocationsPage),
      },
      {
        path: 'engineers',
        title: 'Engineers & Staff - Kalyan Computers Portal',
        canActivate: [adminGuard],
        data: { kind: ENGINEERS },
        loadComponent: () => import('./features/people/people-page').then((m) => m.PeoplePage),
      },
      {
        path: 'officers',
        title: 'Government Officers - Kalyan Computers Portal',
        canActivate: [adminGuard],
        data: { kind: OFFICERS },
        loadComponent: () => import('./features/people/people-page').then((m) => m.PeoplePage),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
