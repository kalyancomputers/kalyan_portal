import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import { errorMessage } from '../../core/errors/api-error';
import { Toast } from '../../shared/toast';
import { STAGE_NAMES, Stage } from './project.models';

interface ExpectedDays {
  stage: Stage;
  days: number;
}

const ORDER = Object.keys(STAGE_NAMES) as Stage[];

/** How many days each stage may take before a project counts as delayed. */
@Component({
  selector: 'app-stage-timelines-page',
  imports: [MatButtonModule],
  template: `
    <h1 class="page-title">Stage timelines</h1>
    <p class="page-subtitle">
      Expected days for each stage. A project past this is shown as delayed.
    </p>
    @if (timelines(); as timelines) {
      <form class="card" (submit)="$event.preventDefault(); save()">
        <table class="list">
          <thead>
            <tr>
              <th>Stage</th>
              <th>Counted from</th>
              <th>Days</th>
            </tr>
          </thead>
          <tbody>
            @for (entry of timelines; track entry.stage) {
              <tr>
                <td>
                  <b>{{ names[entry.stage] }}</b>
                </td>
                <td data-label="Counted from">{{ before(entry.stage) }}</td>
                <td data-label="Days">
                  <input
                    #box
                    type="number"
                    min="1"
                    max="999"
                    required
                    [value]="entry.days"
                    [attr.aria-label]="'Days for ' + names[entry.stage]"
                    (input)="change(entry.stage, box.valueAsNumber)"
                  />
                </td>
              </tr>
            }
          </tbody>
        </table>
        <div class="buttons">
          <button matButton="filled" type="submit" [disabled]="busy()">Save</button>
        </div>
      </form>
    }
    @if (error()) {
      <p class="form-error" role="alert">{{ error() }}</p>
    }
  `,
  styles: `
    input {
      box-sizing: border-box;
      width: 8rem;
      height: 2.5rem;
      padding: 0 0.75rem;
      border: 1px solid var(--portal-field-line);
      border-radius: 6px;
      font: inherit;
    }
    .buttons {
      display: flex;
      align-items: center;
      justify-content: flex-end;
      gap: 1rem;
      margin-top: 1rem;
    }
  `,
})
export class StageTimelinesPage {
  readonly #http = inject(HttpClient);
  readonly #toast = inject(Toast);
  protected readonly names = STAGE_NAMES;
  protected readonly timelines = signal<ExpectedDays[] | undefined>(undefined);
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  constructor() {
    void this.#load();
  }

  protected before(stage: Stage): string {
    return STAGE_NAMES[ORDER[ORDER.indexOf(stage) - 1]];
  }

  protected change(stage: Stage, days: number): void {
    this.timelines.update((all) =>
      all?.map((entry) => (entry.stage === stage ? { stage, days } : entry)),
    );
  }

  protected async save(): Promise<void> {
    this.busy.set(true);
    this.#toast.clear();
    try {
      await firstValueFrom(this.#http.put('/api/stage-timelines', { timelines: this.timelines() }));
      this.#toast.success('Expected days saved.');
    } catch (error) {
      this.#toast.error(error);
    } finally {
      this.busy.set(false);
    }
  }

  async #load(): Promise<void> {
    try {
      this.timelines.set(
        await firstValueFrom(this.#http.get<ExpectedDays[]>('/api/stage-timelines')),
      );
    } catch (error) {
      this.error.set(errorMessage(error));
    }
  }
}
