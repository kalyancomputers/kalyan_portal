import { Component, inject } from '@angular/core';
import { AuthService } from '../../core/auth/auth.service';
import { OfficerDocuments } from '../documents/officer-documents';

/** Officers start on their documents. For the admin a placeholder until the dashboard is built. */
@Component({
  selector: 'app-home-page',
  imports: [OfficerDocuments],
  template: `
    @if (user()?.role === 'OFFICER') {
      <app-officer-documents />
    } @else {
      <h1 class="page-title">Dashboard</h1>
      <p class="page-subtitle">Welcome, {{ user()?.fullName }}</p>
      <div class="card">The dashboard will appear here once that part of the portal is ready.</div>
    }
  `,
})
export class HomePage {
  protected readonly user = inject(AuthService).user;
}
