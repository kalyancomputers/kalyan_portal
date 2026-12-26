import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { DateField } from '../../shared/date-field';
import { fromIso, toIso, todayInIndia } from '../../shared/portal-date-adapter';
import { Toast } from '../../shared/toast';
import { DocumentWithProject } from '../documents/documents';
import { Links } from './links';

const LONGEST_DAYS = 7;
const HALF_HOURS = Array.from(
  { length: 48 },
  (_, index) => `${String(index >> 1).padStart(2, '0')}:${index % 2 ? '30' : '00'}`,
);

/** Creates a temporary link and shows it, the only time it can be seen. Closes with true after creating one. */
@Component({
  imports: [
    DateField,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    ReactiveFormsModule,
  ],
  template: `
    @if (link(); as link) {
      <h2 mat-dialog-title>Link created</h2>
      <mat-dialog-content>
        <p>Anyone who has this link can open the document until it ends. No login is needed.</p>
        <p class="link">{{ link }}</p>
        <p><b>It is shown only once.</b> If it gets lost, revoke it and create a new one.</p>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button matButton="outlined" [mat-dialog-close]="true">Close</button>
        <button matButton="filled" (click)="copy(link)">{{ copyLabel() }}</button>
      </mat-dialog-actions>
    } @else {
      <h2 mat-dialog-title>Share "{{ data.document.name }}"</h2>
      <mat-dialog-content>
        <form class="form" id="share" [formGroup]="form" (ngSubmit)="create()">
          <p>
            {{ data.project.code }} · {{ data.document.fileName }}. The link works without a login,
            for {{ longestDays }} days at most.
          </p>
          <div class="field">
            <label for="note">Who is it for? *</label>
            <mat-form-field appearance="outline" subscriptSizing="dynamic">
              <input
                matInput
                id="note"
                formControlName="note"
                autocomplete="off"
                placeholder="For example: bridge contractor"
              />
              <mat-error>Enter who the link is for, at most 200 characters.</mat-error>
            </mat-form-field>
          </div>
          <div class="until">
            <div class="field">
              <label for="date">Valid until *</label>
              <app-date-field inputId="date" formControlName="date" [min]="today" [max]="lastDay" />
            </div>
            <div class="field">
              <span class="label" id="time-label">Time (India) *</span>
              <mat-form-field appearance="outline" subscriptSizing="dynamic">
                <mat-select formControlName="time" aria-labelledby="time-label">
                  @for (time of times; track time) {
                    <mat-option [value]="time">{{ time }}</mat-option>
                  }
                </mat-select>
              </mat-form-field>
            </div>
          </div>
          @if (timeProblem()) {
            <p class="form-error" role="alert">{{ timeProblem() }}</p>
          }
          <div class="field">
            <span class="label" id="permission-label">Permission *</span>
            <mat-form-field appearance="outline" subscriptSizing="dynamic">
              <mat-select formControlName="mayDownload" aria-labelledby="permission-label">
                <mat-option [value]="false">View only</mat-option>
                <mat-option [value]="true">View and download</mat-option>
              </mat-select>
            </mat-form-field>
          </div>
        </form>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button matButton="outlined" type="button" mat-dialog-close>Cancel</button>
        <button matButton="filled" type="submit" form="share" [disabled]="busy()">
          {{ busy() ? 'Creating...' : 'Create link' }}
        </button>
      </mat-dialog-actions>
    }
  `,
  styles: `
    label,
    .label {
      color: var(--mat-sys-on-surface);
    }
    .until {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(11rem, 100%), 1fr));
      gap: 0.75rem;
    }
    .link {
      padding: 0.75rem;
      border: 1px solid var(--portal-field-line);
      border-radius: 6px;
      background: var(--portal-page);
      color: var(--mat-sys-on-surface);
      overflow-wrap: anywhere;
      user-select: all;
    }
  `,
})
export class ShareDialog {
  readonly #links = inject(Links);
  readonly #toast = inject(Toast);
  readonly #dialog = inject<MatDialogRef<ShareDialog, true>>(MatDialogRef);
  protected readonly data = inject<DocumentWithProject>(MAT_DIALOG_DATA);

  protected readonly longestDays = LONGEST_DAYS;
  protected readonly times = HALF_HOURS;
  protected readonly today = todayInIndia();
  protected readonly lastDay = daysLater(this.today, LONGEST_DAYS);
  protected readonly form = inject(NonNullableFormBuilder).group({
    note: ['', [Validators.required, Validators.maxLength(200), Validators.pattern(/\S/)]],
    date: [daysLater(this.today, 1), Validators.required],
    time: '18:00',
    mayDownload: false,
  });
  protected readonly timeProblem = signal('');
  protected readonly busy = signal(false);
  protected readonly link = signal('');
  protected readonly copyLabel = signal('Copy link');

  protected async create(): Promise<void> {
    const { note, date, time, mayDownload } = this.form.getRawValue();
    this.timeProblem.set(date ? findTimeProblem(date, time) : '');
    if (this.busy() || this.form.invalid || this.timeProblem()) {
      this.form.markAllAsTouched();
      return;
    }
    this.busy.set(true);
    this.#toast.clear();
    // A click next to the dialog must not lose the link
    this.#dialog.disableClose = true;
    try {
      this.link.set(
        await this.#links.create({
          documentId: this.data.document.id,
          note,
          validUntil: `${date}T${time}`,
          mayDownload,
        }),
      );
    } catch (error) {
      this.#dialog.disableClose = false;
      this.#toast.error(error);
    } finally {
      this.busy.set(false);
    }
  }

  protected async copy(link: string): Promise<void> {
    try {
      await navigator.clipboard.writeText(link);
      this.copyLabel.set('Copied');
    } catch {
      this.copyLabel.set('Copy failed, select the link');
    }
  }
}

function daysLater(iso: string, days: number): string {
  const date = fromIso(iso)!;
  date.setDate(date.getDate() + days);
  return toIso(date);
}

/** The server checks the same. */
function findTimeProblem(date: string, time: string): string {
  const left = Date.parse(`${date}T${time}:00+05:30`) - Date.now();
  if (left <= 0) {
    return 'This time is already over.';
  }
  return left > LONGEST_DAYS * 24 * 60 * 60 * 1000
    ? `A link can be valid for ${LONGEST_DAYS} days at most. Choose an earlier time.`
    : '';
}
