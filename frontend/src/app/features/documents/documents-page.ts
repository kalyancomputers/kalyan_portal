import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal, viewChild } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { errorMessage } from '../../core/errors/api-error';
import { Confirm } from '../../shared/confirm-dialog';
import { Toast } from '../../shared/toast';
import { LinkList } from '../sharing/link-list';
import { ShareDialog } from '../sharing/share-dialog';
import {
  ADDED_KINDS,
  CATEGORY_NAMES,
  DocumentKind,
  DocumentWithProject,
  Documents,
  isCurrent,
} from './documents';

/** All documents of all projects, for the admin. */
@Component({
  selector: 'app-documents-page',
  imports: [
    DatePipe,
    LinkList,
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatSelectModule,
    RouterLink,
  ],
  templateUrl: './documents-page.html',
  styleUrl: './documents-page.scss',
})
export class DocumentsPage {
  readonly #documents = inject(Documents);
  readonly #confirm = inject(Confirm);
  readonly #toast = inject(Toast);
  readonly #dialog = inject(MatDialog);

  protected readonly categoryNames = CATEGORY_NAMES;
  protected readonly categories = Object.entries(CATEGORY_NAMES) as [DocumentKind, string][];
  protected readonly loaded = signal(false);
  protected readonly error = signal('');
  protected readonly all = signal<DocumentWithProject[]>([]);
  protected readonly links = viewChild(LinkList);

  protected readonly search = signal('');
  protected readonly category = signal('');
  protected readonly project = signal('');
  /** Shows replaced and removed documents instead of the current ones. */
  protected readonly old = signal(false);

  readonly #listed = computed(() =>
    this.all().filter(({ document }) => isCurrent(document) !== this.old()),
  );
  protected readonly total = computed(() => this.#listed().length);
  protected readonly oldCount = computed(
    () => this.all().filter(({ document }) => !isCurrent(document)).length,
  );
  protected readonly projects = computed(() =>
    [...new Map(this.all().map(({ project }) => [project.id, project])).values()].sort((a, b) =>
      a.code.localeCompare(b.code),
    ),
  );
  protected readonly shown = computed(() => {
    const text = this.search().trim().toLowerCase();
    return this.#listed().filter(
      ({ document, project }) =>
        `${document.name} ${document.orderNumber ?? ''} ${document.fileName} ${project.code} ${project.name}`
          .toLowerCase()
          .includes(text) &&
        (!this.category() || document.kind === this.category()) &&
        (!this.project() || String(project.id) === this.project()),
    );
  });

  constructor() {
    void this.#load();
  }

  protected canShare({ document, project }: DocumentWithProject): boolean {
    return isCurrent(document) && !project.archived;
  }

  protected async share(entry: DocumentWithProject): Promise<void> {
    const dialog = this.#dialog.open(ShareDialog, { data: entry, width: '32rem' });
    if (await firstValueFrom(dialog.afterClosed())) {
      await this.links()?.load();
    }
  }

  protected canDelete({ document, project }: DocumentWithProject): boolean {
    return ADDED_KINDS.includes(document.kind) && this.canShare({ document, project });
  }

  protected async remove({ document, project }: DocumentWithProject): Promise<void> {
    const sure = await this.#confirm.ask({
      title: `Delete "${document.name}"?`,
      text: `It is taken off the documents of ${project.code}. The PDF stays in Google Drive, and you find it under "Show replaced and deleted".`,
      action: 'Delete',
    });
    if (!sure) {
      return;
    }
    this.#toast.clear();
    try {
      await this.#documents.remove(document.id);
      this.#toast.success(`"${document.name}" deleted.`);
    } catch (error) {
      this.#toast.error(error);
      return;
    }
    await this.#load();
  }

  async #load(): Promise<void> {
    this.error.set('');
    try {
      this.all.set(await this.#documents.findAll());
      this.loaded.set(true);
    } catch (error) {
      this.error.set(errorMessage(error));
    }
  }
}
