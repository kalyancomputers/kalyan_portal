import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { errorMessage } from '../../core/errors/api-error';
import { PdfViewer } from '../../shared/pdf-viewer';
import { Project } from '../projects/project.models';
import { Documents, ProjectDocument } from './documents';

/** One PDF of a project, for viewing only. */
@Component({
  selector: 'app-document-page',
  imports: [MatButtonModule, PdfViewer, RouterLink],
  template: `
    <div class="heading">
      <div>
        @if (document(); as document) {
          <h1 class="page-title">
            {{ document.name }} {{ document.orderNumber }}
            @if (document.replacedAt) {
              <span class="chip">Replaced</span>
            }
          </h1>
          <p class="page-subtitle">
            {{ document.fileName }} · {{ project()?.code }} · {{ project()?.name }}
          </p>
        }
      </div>
      <a matButton="outlined" [routerLink]="['/projects', projectId]">Back</a>
    </div>
    @if (error()) {
      <p class="form-error" role="alert">{{ error() }}</p>
    } @else {
      <div class="card">
        @if (content(); as content) {
          <app-pdf-viewer [content]="content" />
        } @else {
          <p class="muted">Loading the PDF...</p>
        }
      </div>
    }
  `,
  styles: `
    .page-subtitle {
      overflow-wrap: anywhere;
    }
    .chip {
      font-size: 0.875rem;
      line-height: 1.25rem;
      vertical-align: middle;
    }
  `,
})
export class DocumentPage {
  readonly #http = inject(HttpClient);
  readonly #documents = inject(Documents);
  readonly #address = inject(ActivatedRoute).snapshot.paramMap;

  protected readonly projectId = this.#address.get('id')!;
  protected readonly project = signal<Project | undefined>(undefined);
  protected readonly document = signal<ProjectDocument | undefined>(undefined);
  protected readonly content = signal<Uint8Array | undefined>(undefined);
  protected readonly error = signal('');

  constructor() {
    void this.#load();
  }

  async #load(): Promise<void> {
    try {
      const [project, documents] = await Promise.all([
        firstValueFrom(this.#http.get<Project>(`/api/projects/${this.projectId}`)),
        this.#documents.findByProject(this.projectId),
      ]);
      const document = documents.find(
        (entry) => String(entry.id) === this.#address.get('documentId'),
      );
      if (!document) {
        this.error.set('This document does not exist or you may not see it.');
        return;
      }
      this.project.set(project);
      this.document.set(document);
      this.content.set(await this.#documents.readPdf(document.id));
    } catch (error) {
      this.error.set(errorMessage(error));
    }
  }
}
