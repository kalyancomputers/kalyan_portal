import { Location } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { ActivatedRoute, Router } from '@angular/router';
import { errorMessage } from '../../core/errors/api-error';
import { PdfViewer } from '../../shared/pdf-viewer';
import { DocumentWithProject, Documents, ProjectDocument } from './documents';

/** Shows one PDF and lets the user download it. The same page for all roles. */
@Component({
  selector: 'app-document-page',
  imports: [MatButtonModule, PdfViewer],
  template: `
    <div class="heading">
      <div>
        @if (document(); as document) {
          <h1 class="page-title">
            {{ document.name }} {{ document.orderNumber }}
            @if (document.removedAt) {
              <span class="chip">Deleted</span>
            } @else if (document.replacedAt) {
              <span class="chip">Replaced</span>
            }
          </h1>
          <p class="page-subtitle">
            {{ document.fileName }} · {{ project()?.code }} · {{ project()?.name }}
          </p>
        }
      </div>
      <div class="actions">
        @if (content()) {
          <button matButton="filled" (click)="download()">Download</button>
        }
        <button matButton="outlined" (click)="back()">Back</button>
      </div>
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
    .actions {
      display: flex;
      gap: 0.5rem;
      margin-bottom: 1rem;
    }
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
  readonly #documents = inject(Documents);
  readonly #router = inject(Router);
  readonly #location = inject(Location);
  readonly #id = inject(ActivatedRoute).snapshot.paramMap.get('id')!;
  /** False when the page was opened by its address. */
  readonly #cameFromPortal = !!this.#router.currentNavigation()?.previousNavigation;

  protected readonly project = signal<DocumentWithProject['project'] | undefined>(undefined);
  protected readonly document = signal<ProjectDocument | undefined>(undefined);
  protected readonly content = signal<Uint8Array | undefined>(undefined);
  protected readonly error = signal('');

  constructor() {
    void this.#load();
  }

  protected back(): void {
    if (this.#cameFromPortal) {
      this.#location.back();
    } else {
      void this.#router.navigate(['/']);
    }
  }

  /** Saves the PDF that is already loaded, under its own file name. */
  protected download(): void {
    const { fileName } = this.document()!;
    const url = URL.createObjectURL(
      new Blob([this.content()!.slice()], { type: 'application/pdf' }),
    );
    const link = document.createElement('a');
    link.href = url;
    link.download = /\.pdf$/i.test(fileName) ? fileName : `${fileName}.pdf`;
    link.click();
    // Later, because some browsers read the file only after the click
    setTimeout(() => URL.revokeObjectURL(url), 60_000);
  }

  async #load(): Promise<void> {
    try {
      const { document, project } = await this.#documents.findOne(this.#id);
      this.project.set(project);
      this.document.set(document);
      this.content.set(await this.#documents.readPdf(document.id));
    } catch (error) {
      this.error.set(errorMessage(error));
    }
  }
}
