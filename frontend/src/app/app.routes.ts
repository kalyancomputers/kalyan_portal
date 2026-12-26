import { Routes } from '@angular/router';
import { adminGuard } from './core/auth/admin.guard';
import { loggedInGuard, loggedOutGuard, readyToWorkGuard } from './core/auth/auth.guards';
import { dashboardGuard, projectsGuard } from './core/auth/project.guards';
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
    // For people without a login who have a temporary link. The secret is in the part after #
    path: 'shared',
    title: 'Shared document - Kalyan Computers',
    loadComponent: () => import('./features/sharing/shared-page').then((m) => m.SharedPage),
  },
  {
    // Every other screen goes here, as a child of the page with the top bar
    path: '',
    canActivate: [readyToWorkGuard],
    loadComponent: () => import('./layout/main-layout').then((m) => m.MainLayout),
    children: [
      {
        path: '',
        title: 'Kalyan Computers Portal',
        canActivate: [dashboardGuard],
        loadComponent: () => import('./features/home/home-page').then((m) => m.HomePage),
      },
      {
        path: 'projects',
        title: 'Projects - Kalyan Computers Portal',
        canActivate: [projectsGuard],
        loadComponent: () =>
          import('./features/projects/projects-page').then((m) => m.ProjectsPage),
      },
      {
        path: 'projects/new',
        title: 'Create project - Kalyan Computers Portal',
        canActivate: [adminGuard],
        loadComponent: () =>
          import('./features/projects/project-form-page').then((m) => m.ProjectFormPage),
      },
      {
        path: 'projects/:id',
        title: 'Project - Kalyan Computers Portal',
        canActivate: [projectsGuard],
        loadComponent: () => import('./features/projects/project-page').then((m) => m.ProjectPage),
      },
      {
        path: 'projects/:id/edit',
        title: 'Edit project - Kalyan Computers Portal',
        canActivate: [adminGuard],
        loadComponent: () =>
          import('./features/projects/project-form-page').then((m) => m.ProjectFormPage),
      },
      {
        path: 'documents',
        title: 'Documents - Kalyan Computers Portal',
        canActivate: [adminGuard],
        loadComponent: () =>
          import('./features/documents/documents-page').then((m) => m.DocumentsPage),
      },
      {
        path: 'documents/new',
        title: 'Add document - Kalyan Computers Portal',
        canActivate: [adminGuard],
        loadComponent: () =>
          import('./features/documents/document-form-page').then((m) => m.DocumentFormPage),
      },
      {
        // For every role. The server decides who may see the document
        path: 'documents/:id',
        title: 'Document - Kalyan Computers Portal',
        loadComponent: () =>
          import('./features/documents/document-page').then((m) => m.DocumentPage),
      },
      {
        path: 'stage-timelines',
        title: 'Stage timelines - Kalyan Computers Portal',
        canActivate: [adminGuard],
        loadComponent: () =>
          import('./features/projects/stage-timelines-page').then((m) => m.StageTimelinesPage),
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
