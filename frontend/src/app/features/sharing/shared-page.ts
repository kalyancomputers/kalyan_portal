import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { ActivatedRoute } from '@angular/router';
import { errorMessage } from '../../core/errors/api-error';
import { PdfViewer } from '../../shared/pdf-viewer';
import { savePdf } from '../../shared/save-pdf';
import { INDIA, LINK_TIME, Links, SharedDocument } from './links';

/** What someone without a login sees after opening a temporary link: /shared#secret */
@Component({
  selector: 'app-shared-page',
  imports: [DatePipe, MatButtonModule, PdfViewer],
  template: `
    <header>Kalyan Computers · Shared document</header>
    <main>
      <div class="heading">
        <div>
          @if (document(); as document) {
            <h1 class="page-title">{{ document.name }}</h1>
            <p class="page-subtitle">
              Shared link, valid until {{ document.validUntil | date: timeFormat : india }}
            </p>
          }
        </div>
        @if (document()?.mayDownload && content()) {
          <button matButton="filled" (click)="download()">Download</button>
        }
      </div>
      <div class="card">
        @if (error()) {
          <p class="form-error" role="alert">{{ error() }}</p>
        } @else if (content(); as content) {
          <app-pdf-viewer [content]="content" />
        } @else {
          <p class="muted">Loading the PDF...</p>
        }
      </div>
    </main>
  `,
  styles: `
    header {
      padding: 1rem 1.5rem;
      background: var(--portal-navy-dark);
      color: #ffffff;
      font-weight: 600;
    }
    main {
      max-width: 64rem;
      margin: 0 auto;
      padding: 1.5rem 1rem;
    }
    .page-title {
      overflow-wrap: anywhere;
    }
  `,
})
export class SharedPage {
  readonly #links = inject(Links);
  #token = '';

  protected readonly timeFormat = LINK_TIME;
  protected readonly india = INDIA;
  protected readonly document = signal<SharedDocument | undefined>(undefined);
  protected readonly content = signal<Uint8Array | undefined>(undefined);
  protected readonly error = signal('');

  constructor() {
    // Also when another link is opened in the same tab, because then only the part after # changes
    inject(ActivatedRoute)
      .fragment.pipe(takeUntilDestroyed())
      .subscribe((token) => void this.#load(token ?? ''));
  }

  protected download(): void {
    savePdf(this.content()!, this.document()!.fileName ?? 'document.pdf');
  }

  async #load(token: string): Promise<void> {
    this.#token = token;
    this.document.set(undefined);
    this.content.set(undefined);
    this.error.set(token ? '' : 'This link is not complete. Check that you copied all of it.');
    if (!token) {
      return;
    }
    try {
      const document = await this.#links.open(token);
      const content = await this.#links.readPdf(token);
      if (token === this.#token) {
        this.document.set(document);
        this.content.set(content);
      }
    } catch (error) {
      if (token === this.#token) {
        this.error.set(errorMessage(error));
      }
    }
  }
}
