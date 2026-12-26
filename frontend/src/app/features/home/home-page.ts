import { Component, inject } from '@angular/core';
import { AuthService } from '../../core/auth/auth.service';

/** Placeholder until the dashboard is built. */
@Component({
  selector: 'app-home-page',
  template: `
    <h1 class="page-title">Dashboard</h1>
    <p class="page-subtitle">Welcome, {{ user()?.fullName }}</p>
    <div class="card">Projects will appear here once that part of the portal is ready.</div>
  `,
})
export class HomePage {
  protected readonly user = inject(AuthService).user;
}
