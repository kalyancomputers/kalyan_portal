import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { errorMessage } from '../../core/errors/api-error';
import { Confirm } from '../../shared/confirm-dialog';
import { DateField } from '../../shared/date-field';
import { todayInIndia } from '../../shared/portal-date-adapter';
import { Toast } from '../../shared/toast';
import { Project, STAGE_NAMES, STATUS_NAMES, Stage } from './project.models';

/** Progress and timeline of one project. The admin can also correct submitted stages here. */
@Component({
  selector: 'app-project-page',
  imports: [
    DateField,
    DatePipe,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    ReactiveFormsModule,
    RouterLink,
  ],
  templateUrl: './project-page.html',
  styleUrl: './project-page.scss',
})
export class ProjectPage {
  readonly #http = inject(HttpClient);
  readonly #confirm = inject(Confirm);
  readonly #toast = inject(Toast);
  readonly #url = `/api/projects/${inject(ActivatedRoute).snapshot.paramMap.get('id')}`;

  protected readonly admin = inject(AuthService).user()?.role === 'ADMIN';
  protected readonly stageNames = STAGE_NAMES;
  protected readonly statusNames = STATUS_NAMES;
  protected readonly today = todayInIndia();

  protected readonly project = signal<Project | undefined>(undefined);
  protected readonly busy = signal(false);
  protected readonly loadError = signal('');
  protected readonly correctionError = signal('');

  protected readonly done = computed(() => {
    const project = this.project();
    return project ? project.stages.slice(0, project.stagesDone) : [];
  });
  protected readonly doneNames = computed(() =>
    this.done()
      .map(({ stage }) => STAGE_NAMES[stage])
      .join(', '),
  );
  protected readonly laterNames = computed(() => {
    const project = this.project();
    return project?.stages
      .slice(project.stagesDone + 1)
      .map(({ stage }) => STAGE_NAMES[stage])
      .join(', ');
  });

  protected readonly doneOn = inject(NonNullableFormBuilder).control('', Validators.required);
  protected readonly correction = inject(NonNullableFormBuilder).group({
    stage: '' as Stage | '',
    doneOn: '',
    reason: ['', Validators.maxLength(300)],
  });

  constructor() {
    void this.#load();
  }

  /** The names of the submitted stages after this one. They are removed when moving back to it. */
  protected namesAfter(stage: Stage): string[] {
    const done = this.done().map((entry) => entry.stage);
    return done.slice(done.indexOf(stage) + 1).map((later) => STAGE_NAMES[later]);
  }

  protected over(days: number | null, expected: number | null): number {
    return days === null || expected === null ? 0 : Math.max(0, days - expected);
  }

  protected submitNext(stage: Stage): Promise<void> {
    if (this.doneOn.invalid) {
      this.doneOn.markAsTouched();
      return Promise.resolve();
    }
    return this.#send(
      `${this.#url}/stages`,
      { stage, doneOn: this.doneOn.value },
      `"${STAGE_NAMES[stage]}" submitted.`,
    );
  }

  protected correctionStageChanged(): void {
    const { stage } = this.correction.getRawValue();
    this.correctionError.set('');
    this.correction.controls.doneOn.setValue(
      this.done().find((entry) => entry.stage === stage)?.doneOn ?? '',
    );
  }

  protected correctDate(): Promise<void> {
    const { stage, doneOn, reason } = this.correction.getRawValue();
    if (this.correction.controls.doneOn.invalid) {
      this.correction.controls.doneOn.markAsTouched();
      return Promise.resolve();
    }
    if (!stage || !doneOn || !reason.trim()) {
      this.correctionError.set('Enter the correct date and the reason.');
      return Promise.resolve();
    }
    return this.#send(
      `${this.#url}/correct-date`,
      { stage, doneOn, reason },
      `Date of "${STAGE_NAMES[stage]}" corrected.`,
    );
  }

  protected moveBack(stage: Stage): Promise<void> {
    const removed = this.namesAfter(stage);
    return this.#moveBack(
      stage,
      `Move back to "${STAGE_NAMES[stage]}"?`,
      `${removed.join(', ')} will be removed and must be submitted again.`,
      `Moved back to "${STAGE_NAMES[stage]}".`,
    );
  }

  protected makePending(): Promise<void> {
    return this.#moveBack(
      null,
      'Make this project pending again?',
      'The allotment date and the engineer will be removed.',
      'The project is pending again.',
    );
  }

  async #moveBack(
    stage: Stage | null,
    title: string,
    text: string,
    success: string,
  ): Promise<void> {
    const reason = this.correction.getRawValue().reason;
    if (!reason.trim()) {
      this.correctionError.set('Enter the reason.');
      return;
    }
    if (await this.#confirm.ask({ title, text, action: 'Move back' })) {
      await this.#send(`${this.#url}/move-back`, { stage, reason }, success);
    }
  }

  async #send(url: string, body: object, success: string): Promise<void> {
    if (this.busy()) {
      return;
    }
    this.busy.set(true);
    this.correctionError.set('');
    this.#toast.clear();
    try {
      await firstValueFrom(this.#http.post(url, body));
      this.doneOn.reset();
      this.correction.reset();
      this.#toast.success(success);
      await this.#load();
    } catch (error) {
      this.#toast.error(error);
    } finally {
      this.busy.set(false);
    }
  }

  async #load(): Promise<void> {
    this.loadError.set('');
    try {
      this.project.set(await firstValueFrom(this.#http.get<Project>(this.#url)));
    } catch (error) {
      this.loadError.set(errorMessage(error));
    }
  }
}
