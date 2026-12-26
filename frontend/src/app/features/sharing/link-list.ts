import { DatePipe } from '@angular/common';
import { Component, computed, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { errorMessage } from '../../core/errors/api-error';
import { Confirm } from '../../shared/confirm-dialog';
import { Toast } from '../../shared/toast';
import { DocumentWithProject, isCurrent } from '../documents/documents';
import { DocumentLink, INDIA, LINK_TIME, Links } from './links';

type LinkStatus = 'Active' | 'Stopped' | 'Expired' | 'Revoked';

/** The temporary links, below the documents: <app-link-list [documents]="all" /> */
@Component({
  selector: 'app-link-list',
  imports: [DatePipe, MatButtonModule],
  template: `
    <section class="card">
      <div class="heading">
        <h2>Temporary links</h2>
        @if (endedCount() || ended()) {
          <button matButton="outlined" (click)="ended.set(!ended())">
            {{ ended() ? 'Back to active links' : 'Show ended links (' + endedCount() + ')' }}
          </button>
        }
      </div>
      @if (error()) {
        <p class="form-error" role="alert">{{ error() }}</p>
      }
      @if (loaded()) {
        <table class="list">
          <thead>
            <tr>
              <th>Document</th>
              <th>For</th>
              <th>Valid until</th>
              <th>Permission</th>
              <th>Opened</th>
              <th>Status</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            @for (row of shown(); track row.link.id) {
              <tr>
                <td>
                  <b>{{ row.entry?.document?.name }} {{ row.entry?.document?.orderNumber }}</b>
                  <div class="muted">{{ row.entry?.project?.code }}</div>
                </td>
                <td data-label="For">{{ row.link.note }}</td>
                <td data-label="Valid until">
                  {{ row.link.validUntil | date: timeFormat : india }}
                </td>
                <td data-label="Permission">
                  {{ row.link.mayDownload ? 'View and download' : 'View only' }}
                </td>
                <td data-label="Opened">{{ row.link.timesOpened }}</td>
                <td data-label="Status">
                  <span class="chip" [class.good]="row.status === 'Active'">{{ row.status }}</span>
                  @if (row.status === 'Stopped') {
                    <div class="muted">{{ whyStopped(row.entry) }}</div>
                  }
                </td>
                <td>
                  @if (row.status === 'Active' || row.status === 'Stopped') {
                    <button
                      class="danger"
                      matButton="outlined"
                      [attr.aria-label]="'Revoke the link for ' + row.link.note"
                      (click)="revoke(row.link)"
                    >
                      Revoke
                    </button>
                  }
                </td>
              </tr>
            } @empty {
              <tr>
                <td class="muted" colspan="7">
                  {{
                    ended() ? 'No ended links.' : 'No active links. Press Share next to a document.'
                  }}
                </td>
              </tr>
            }
          </tbody>
        </table>
      }
    </section>
  `,
  styles: `
    .card {
      margin-top: 1rem;
    }
  `,
})
export class LinkList {
  readonly documents = input.required<DocumentWithProject[]>();

  readonly #links = inject(Links);
  readonly #confirm = inject(Confirm);
  readonly #toast = inject(Toast);

  protected readonly timeFormat = LINK_TIME;
  protected readonly india = INDIA;
  protected readonly loaded = signal(false);
  protected readonly error = signal('');
  /** Shows expired and revoked links instead of the others. */
  protected readonly ended = signal(false);
  readonly #all = signal<DocumentLink[]>([]);

  readonly #rows = computed(() => {
    const documents = new Map(this.documents().map((entry) => [entry.document.id, entry]));
    return this.#all().map((link) => {
      const entry = documents.get(link.documentId);
      return { link, entry, status: statusOf(link, entry) };
    });
  });
  protected readonly shown = computed(() =>
    this.#rows().filter(({ status }) => hasEnded(status) === this.ended()),
  );
  protected readonly endedCount = computed(
    () => this.#rows().filter(({ status }) => hasEnded(status)).length,
  );

  constructor() {
    void this.load();
  }

  async load(): Promise<void> {
    this.error.set('');
    try {
      this.#all.set(await this.#links.findAll());
      this.loaded.set(true);
    } catch (error) {
      this.error.set(errorMessage(error));
    }
  }

  protected whyStopped(entry: DocumentWithProject | undefined): string {
    if (entry && isCurrent(entry.document)) {
      return 'Project archived';
    }
    return entry?.document.removedAt ? 'Document deleted' : 'Document replaced';
  }

  protected async revoke(link: DocumentLink): Promise<void> {
    const sure = await this.#confirm.ask({
      title: `Revoke the link for "${link.note}"?`,
      text: 'It stops working at once and cannot be turned on again. A PDF that was already downloaded stays with the person.',
      action: 'Revoke',
    });
    if (!sure) {
      return;
    }
    this.#toast.clear();
    try {
      await this.#links.revoke(link.id);
      this.#toast.success(`Link for "${link.note}" revoked.`);
    } catch (error) {
      this.#toast.error(error);
    }
    await this.load();
  }
}

/** Only for showing. The server decides at every opening whether a link works. */
function statusOf(link: DocumentLink, entry: DocumentWithProject | undefined): LinkStatus {
  if (link.revokedAt) {
    return 'Revoked';
  }
  if (Date.parse(link.validUntil) <= Date.now()) {
    return 'Expired';
  }
  return entry && isCurrent(entry.document) && !entry.project.archived ? 'Active' : 'Stopped';
}

function hasEnded(status: LinkStatus): boolean {
  return status === 'Expired' || status === 'Revoked';
}
