import { httpResource } from '@angular/common/http';
import { Component, computed } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { errorMessage } from '../../core/errors/api-error';
import { NamedArea } from '../people/people.models';
import { STATUS_NAMES } from '../projects/project.models';
import { DocumentWithProject } from './documents';

/** The start page of an officer: the allotment, TS and DTP orders of the own areas, chosen by the server. */
@Component({
  selector: 'app-officer-documents',
  imports: [MatButtonModule, RouterLink],
  template: `
    <h1 class="page-title">Documents</h1>
    <p class="page-subtitle">
      View only
      @if (areaNames()) {
        · your access: {{ areaNames() }}
      }
    </p>
    @if (documents.error() ?? areas.error(); as error) {
      <p class="form-error" role="alert">{{ message(error) }}</p>
    }
    @if (documents.hasValue()) {
      <div class="card">
        <table class="list">
          <thead>
            <tr>
              <th>Document</th>
              <th>Project</th>
              <th>Division / taluka</th>
              <th>Status</th>
              <th>View</th>
            </tr>
          </thead>
          <tbody>
            @for (entry of documents.value(); track entry.document.id) {
              <tr>
                <td>
                  <b>{{ entry.document.name }} {{ entry.document.orderNumber }}</b>
                  <div class="muted">{{ entry.document.fileName }}</div>
                </td>
                <td data-label="Project">{{ entry.project.code }} · {{ entry.project.name }}</td>
                <td data-label="Division / taluka">
                  {{ entry.project.division }} / {{ entry.project.taluka }}
                </td>
                <td data-label="Status">{{ statusNames[entry.project.status] }}</td>
                <td>
                  <a
                    matButton="filled"
                    [routerLink]="['/documents', entry.document.id]"
                    [attr.aria-label]="'View ' + entry.document.name + ' of ' + entry.project.code"
                    >View</a
                  >
                </td>
              </tr>
            } @empty {
              <tr>
                <td class="muted" colspan="5">There are no documents for your areas yet.</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    }
  `,
})
export class OfficerDocuments {
  protected readonly documents = httpResource<DocumentWithProject[]>(() => '/api/documents');
  protected readonly areas = httpResource<NamedArea[]>(() => '/api/my-areas');
  protected readonly areaNames = computed(() =>
    this.areas.hasValue()
      ? this.areas
          .value()
          .map((area) => area.label)
          .join(', ')
      : '',
  );
  protected readonly statusNames = STATUS_NAMES;
  protected readonly message = errorMessage;
}
