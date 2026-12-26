import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatMenuModule } from '@angular/material/menu';
import { ActivatedRoute } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { errorMessage } from '../../core/errors/api-error';
import { Confirm } from '../../shared/confirm-dialog';
import { Toast } from '../../shared/toast';
import { Division } from '../locations/location.models';
import { Project, isOpen } from '../projects/project.models';
import { PasswordDialog } from './password-dialog';
import { PeopleKind, Person, TemporaryPassword } from './people.models';
import { PersonDialog, PersonDialogData, PersonDialogResult } from './person-dialog';

/** Engineers & Staff and Government Officers. The route says which of the two. */
@Component({
  selector: 'app-people-page',
  imports: [MatButtonModule, MatMenuModule],
  templateUrl: './people-page.html',
  styleUrl: './people-page.scss',
})
export class PeoplePage {
  readonly #http = inject(HttpClient);
  readonly #dialog = inject(MatDialog);
  readonly #confirm = inject(Confirm);
  readonly #toast = inject(Toast);
  protected readonly kind = inject(ActivatedRoute).snapshot.data['kind'] as PeopleKind;

  protected readonly people = signal<Person[]>([]);
  readonly #projects = signal<Project[]>([]);
  protected readonly loaded = signal(false);
  protected readonly error = signal('');

  constructor() {
    void this.#load();
  }

  protected edit(person?: Person): Promise<void> {
    return this.#run(async () => {
      const divisions = this.kind.withAreas
        ? await firstValueFrom(this.#http.get<Division[]>('/api/locations'))
        : [];
      const data: PersonDialogData = { kind: this.kind, person, divisions };
      const dialog = this.#dialog.open<PersonDialog, PersonDialogData, PersonDialogResult>(
        PersonDialog,
        { data, width: '40rem', maxWidth: '95vw', disableClose: true },
      );
      const result = await firstValueFrom(dialog.afterClosed());
      if (result && result !== true) {
        await this.#showPassword(result);
        return `${result.username} added.`;
      }
      return !!result && `${person?.fullName} saved.`;
    });
  }

  protected resetPassword(person: Person): Promise<void> {
    return this.#run(async () => {
      const sure = await this.#confirm.ask({
        title: `Reset the password of ${person.fullName}?`,
        text: 'They are signed out everywhere and get a new temporary password.',
        action: 'Reset password',
      });
      if (sure) {
        await this.#showPassword(
          await firstValueFrom(
            this.#http.post<TemporaryPassword>(`${this.#url(person)}/reset-password`, null),
          ),
        );
      }
      return sure && `Password of ${person.fullName} reset.`;
    });
  }

  protected setActive(person: Person, active: boolean): Promise<void> {
    return this.#run(async () => {
      const sure =
        active ||
        (await this.#confirm.ask({
          title: `Set ${person.fullName} inactive?`,
          text: 'They are signed out at once and cannot sign in until you set them active again.',
          action: 'Set inactive',
        }));
      if (sure) {
        await firstValueFrom(this.#http.put(`${this.#url(person)}/active`, { active }));
      }
      return sure && `${person.fullName} is now ${active ? 'active' : 'inactive'}.`;
    });
  }

  protected remove(person: Person): Promise<void> {
    return this.#run(async () => {
      const sure = await this.#confirm.ask({
        title: `Delete ${person.fullName}?`,
        text: 'This cannot be undone. It is only possible if they have never tried to sign in.',
        action: 'Delete',
      });
      if (sure) {
        await firstValueFrom(this.#http.delete(this.#url(person)));
      }
      return sure && `${person.fullName} deleted.`;
    });
  }

  protected allProjects(person: Person): number {
    return this.#projectsOf(person).length;
  }

  protected openProjects(person: Person): number {
    return this.#projectsOf(person).filter(isOpen).length;
  }

  /** Assigned to an engineer, or in the areas of an officer. */
  #projectsOf(person: Person): Project[] {
    if (!this.kind.withAreas) {
      return this.#projects().filter((project) => project.engineerId === person.id);
    }
    return this.#projects().filter(
      ({ archived, place }) =>
        !archived &&
        person.areas.some(
          ({ level, id }) =>
            id ===
            {
              DIVISION: place.divisionId,
              SUB_DIVISION: place.subDivisionId,
              TALUKA: place.talukaId,
            }[level],
        ),
    );
  }

  #url(person: Person): string {
    return `${this.kind.url}/${person.id}`;
  }

  async #showPassword(data: TemporaryPassword): Promise<void> {
    const dialog = this.#dialog.open(PasswordDialog, {
      data,
      width: '28rem',
      maxWidth: '95vw',
      disableClose: true,
    });
    await firstValueFrom(dialog.afterClosed());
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
      const [people, projects] = await Promise.all([
        firstValueFrom(this.#http.get<Person[]>(this.kind.url)),
        firstValueFrom(this.#http.get<Project[]>('/api/projects')),
      ]);
      this.people.set(people);
      this.#projects.set(projects);
      this.loaded.set(true);
    } catch (error) {
      this.error.set(errorMessage(error));
    }
  }
}
