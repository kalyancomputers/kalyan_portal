import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { errorMessage } from '../../core/errors/api-error';
import { Confirm } from '../../shared/confirm-dialog';
import { Toast } from '../../shared/toast';
import { Project, ProjectStatus, STATUS_NAMES } from './project.models';

/** All projects for the admin, their own for an engineer. The server decides which ones it sends. */
@Component({
  selector: 'app-projects-page',
  imports: [
    DatePipe,
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatSelectModule,
    RouterLink,
  ],
  templateUrl: './projects-page.html',
  styleUrl: './projects-page.scss',
})
export class ProjectsPage {
  readonly #http = inject(HttpClient);
  readonly #confirm = inject(Confirm);
  readonly #toast = inject(Toast);

  protected readonly admin = inject(AuthService).user()?.role === 'ADMIN';
  protected readonly statusNames = STATUS_NAMES;
  protected readonly statuses = Object.entries(STATUS_NAMES) as [ProjectStatus, string][];

  protected readonly projects = signal<Project[]>([]);
  protected readonly loaded = signal(false);
  protected readonly error = signal('');

  protected readonly search = signal('');
  protected readonly status = signal('');
  protected readonly division = signal('');
  protected readonly subDivision = signal('');
  protected readonly engineer = signal('');
  protected readonly archived = signal(false);

  protected readonly archivedCount = computed(
    () => this.projects().filter((project) => project.archived).length,
  );
  readonly #current = computed(() =>
    this.projects().filter((project) => project.archived === this.archived()),
  );
  protected readonly total = computed(() => this.#current().length);
  protected readonly divisions = computed(() =>
    choices(this.projects().map(({ place }) => [place.divisionId, place.division])),
  );
  protected readonly subDivisions = computed(() =>
    choices(
      this.projects()
        .filter(({ place }) => !this.division() || String(place.divisionId) === this.division())
        .map(({ place }) => [
          place.subDivisionId,
          this.division() ? place.subDivision : `${place.subDivision} (${place.division})`,
        ]),
    ),
  );
  protected readonly engineers = computed(() =>
    choices(this.projects().map((project) => [project.engineerId, project.engineer])),
  );
  protected readonly shown = computed(() => {
    const text = this.search().trim().toLowerCase();
    return this.#current().filter(
      (project) =>
        `${project.code} ${project.name}`.toLowerCase().includes(text) &&
        matches(this.status(), project.status) &&
        matches(this.division(), project.place.divisionId) &&
        matches(this.subDivision(), project.place.subDivisionId) &&
        matches(this.engineer(), project.engineerId),
    );
  });

  constructor() {
    void this.#load();
  }

  protected selectDivision(id: string): void {
    this.division.set(id);
    this.subDivision.set('');
  }

  protected percent(project: Project): number {
    return Math.round((project.stagesDone / project.stages.length) * 100);
  }

  protected setArchived(project: Project, archived: boolean): Promise<void> {
    return this.#run(async () => {
      const sure =
        !archived ||
        (await this.#confirm.ask({
          title: `Archive ${project.code}?`,
          text: 'The engineer no longer sees it and nobody can change it. You can restore it later.',
          action: 'Archive',
        }));
      if (sure) {
        await firstValueFrom(this.#http.put(`/api/projects/${project.id}/archived`, { archived }));
      }
      return sure && `${project.code} ${archived ? 'archived' : 'restored'}.`;
    });
  }

  protected remove(project: Project): Promise<void> {
    return this.#run(async () => {
      const sure = await this.#confirm.ask({
        title: `Delete ${project.code}?`,
        text: `"${project.name}" is removed. This cannot be undone.`,
        action: 'Delete',
      });
      if (sure) {
        await firstValueFrom(this.#http.delete(`/api/projects/${project.id}`));
      }
      return sure && `${project.code} deleted.`;
    });
  }

  /** Shows the returned message when something was done, then loads the list again. */
  async #run(action: () => Promise<string | false>): Promise<void> {
    this.#toast.clear();
    try {
      const done = await action();
      if (!done) {
        return;
      }
      this.#toast.success(done);
    } catch (error) {
      this.#toast.error(error);
      return;
    }
    await this.#load();
  }

  async #load(): Promise<void> {
    this.error.set('');
    try {
      this.projects.set(await firstValueFrom(this.#http.get<Project[]>('/api/projects')));
      this.loaded.set(true);
    } catch (error) {
      this.error.set(errorMessage(error));
    }
  }
}

function matches(chosen: string, value: unknown): boolean {
  return !chosen || String(value) === chosen;
}

/** Each entry once, sorted by name. */
function choices(entries: [number | null, string | null][]): { id: string; name: string }[] {
  const byId = new Map(entries.filter(([id]) => id !== null));
  return [...byId]
    .map(([id, name]) => ({ id: String(id), name: name ?? '' }))
    .sort((a, b) => a.name.localeCompare(b.name));
}
