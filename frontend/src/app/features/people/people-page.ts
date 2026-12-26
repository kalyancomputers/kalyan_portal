import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatMenuModule } from '@angular/material/menu';
import { ActivatedRoute } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { errorMessage } from '../../core/errors/api-error';
import { Confirm } from '../../shared/confirm-dialog';
import { Division } from '../locations/location.models';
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
  protected readonly kind = inject(ActivatedRoute).snapshot.data['kind'] as PeopleKind;

  protected readonly people = signal<Person[]>([]);
  protected readonly loaded = signal(false);
  protected readonly error = signal('');

  constructor() {
    void this.#run(() => Promise.resolve());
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
      }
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
    });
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

  /** Does something, then loads the list again. */
  async #run(action: () => Promise<void>): Promise<void> {
    this.error.set('');
    try {
      await action();
      this.people.set(await firstValueFrom(this.#http.get<Person[]>(this.kind.url)));
      this.loaded.set(true);
    } catch (error) {
      this.error.set(errorMessage(error));
    }
  }
}
