import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { firstValueFrom } from 'rxjs';
import { errorMessage } from '../../core/errors/api-error';
import { Division } from '../locations/location.models';
import { AreaPicker } from './area-picker';
import { AreaRef, PeopleKind, Person, TemporaryPassword } from './people.models';

export interface PersonDialogData {
  kind: PeopleKind;
  /** Missing when a new person is added. */
  person?: Person;
  divisions: Division[];
}

/** Closes with the temporary password of a new person, with true after a change, or empty when cancelled. */
export type PersonDialogResult = TemporaryPassword | true | undefined;

@Component({
  imports: [
    AreaPicker,
    ReactiveFormsModule,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
  ],
  templateUrl: './person-dialog.html',
  styleUrl: './person-dialog.scss',
})
export class PersonDialog {
  readonly #http = inject(HttpClient);
  readonly #dialog = inject<MatDialogRef<PersonDialog, PersonDialogResult>>(MatDialogRef);
  protected readonly data = inject<PersonDialogData>(MAT_DIALOG_DATA);

  // The same limits as in the backend
  protected readonly form = inject(NonNullableFormBuilder).group({
    fullName: [this.data.person?.fullName ?? '', [Validators.required, Validators.maxLength(150)]],
    username: [
      { value: this.data.person?.username ?? '', disabled: !!this.data.person },
      [Validators.required, Validators.pattern(/^[A-Za-z0-9._-]{3,50}$/)],
    ],
    designation: [this.data.person?.designation ?? '', Validators.maxLength(100)],
    email: [this.data.person?.email ?? '', [Validators.email, Validators.maxLength(254)]],
    phone: [this.data.person?.phone ?? '', Validators.pattern(/^\+?[0-9][0-9 ]{8,14}[0-9]$/)],
  });
  protected readonly areas = signal<AreaRef[]>(
    (this.data.person?.areas ?? []).map(({ level, id }) => ({ level, id })),
  );
  protected readonly submitted = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  protected get areaMissing(): boolean {
    return this.data.kind.withAreas && this.areas().length === 0;
  }

  protected async save(): Promise<void> {
    this.submitted.set(true);
    if (this.busy() || this.form.invalid || this.areaMissing) {
      this.form.markAllAsTouched();
      return;
    }
    this.busy.set(true);
    this.error.set('');
    const { username, ...fields } = this.form.getRawValue();
    const details = { ...fields, areas: this.data.kind.withAreas ? this.areas() : [] };
    const { url } = this.data.kind;
    try {
      if (this.data.person) {
        await firstValueFrom(this.#http.put(`${url}/${this.data.person.id}`, details));
        this.#dialog.close(true);
      } else {
        this.#dialog.close(
          await firstValueFrom(this.#http.post<TemporaryPassword>(url, { username, details })),
        );
      }
    } catch (error) {
      this.error.set(errorMessage(error));
    } finally {
      this.busy.set(false);
    }
  }
}
