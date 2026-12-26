import { httpResource } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import { AuthService } from '../../core/auth/auth.service';
import { errorMessage } from '../../core/errors/api-error';
import { NamedArea } from '../people/people.models';

/** Placeholder until the dashboard and the officers' documents are built. */
@Component({
  selector: 'app-home-page',
  template: `
    <h1 class="page-title">Dashboard</h1>
    <p class="page-subtitle">Welcome, {{ user()?.fullName }}</p>
    @if (user()?.role === 'OFFICER') {
      <div class="card">
        <b>Your access</b>
        @if (areas.error(); as error) {
          <p class="form-error" role="alert">{{ message(error) }}</p>
        } @else {
          <ul>
            @for (area of areas.value(); track area.level + area.id) {
              <li>{{ area.label }}</li>
            }
          </ul>
        }
        Documents of these areas will appear here once that part of the portal is ready.
      </div>
    } @else {
      <div class="card">The dashboard will appear here once that part of the portal is ready.</div>
    }
  `,
})
export class HomePage {
  protected readonly user = inject(AuthService).user;
  protected readonly areas = httpResource<NamedArea[]>(() =>
    this.user()?.role === 'OFFICER' ? '/api/my-areas' : undefined,
  );
  protected readonly message = errorMessage;
}
