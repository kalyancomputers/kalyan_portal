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
import { suggestName } from '../../shared/document-name';
import { PdfField } from '../../shared/pdf-field';
import { todayInIndia } from '../../shared/portal-date-adapter';
import { Toast } from '../../shared/toast';
import {
  ADDED_KINDS,
  CATEGORY_NAMES,
  Documents,
  OrderKind,
  ProjectDocument,
  isCurrent,
} from '../documents/documents';
import { Project, STAGE_NAMES, STATUS_NAMES, Stage } from './project.models';

const ORDERS: Record<OrderKind, { name: string; prefix: string }> = {
  TS_ORDER: { name: 'TS order', prefix: 'TS_' },
  DTP_ORDER: { name: 'DTP order', prefix: 'DTP_' },
};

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
    PdfField,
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
  readonly #documents = inject(Documents);
  readonly #id = inject(ActivatedRoute).snapshot.paramMap.get('id')!;
  readonly #url = `/api/projects/${this.#id}`;

  protected readonly admin = inject(AuthService).user()?.role === 'ADMIN';
  protected readonly stageNames = STAGE_NAMES;
  protected readonly statusNames = STATUS_NAMES;
  protected readonly categoryNames = CATEGORY_NAMES;
  protected readonly addedKinds = ADDED_KINDS;
  protected readonly isCurrent = isCurrent;
  protected readonly today = todayInIndia();

  protected readonly project = signal<Project | undefined>(undefined);
  protected readonly documents = signal<ProjectDocument[]>([]);
  protected readonly documentsError = signal('');
  protected readonly orderPdf = signal<File | null>(null);
  readonly #orderTried = signal(false);
  protected readonly orderPdfMissing = computed(() => this.#orderTried() && !this.orderPdf());
  /** Set when the next stage is an order, which only the admin submits. */
  protected readonly nextOrder = computed(() => {
    const kind = this.project()?.nextStage;
    return this.admin && (kind === 'TS_ORDER' || kind === 'DTP_ORDER')
      ? { kind, ...ORDERS[kind] }
      : undefined;
  });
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
  protected readonly order = inject(NonNullableFormBuilder).group({
    number: ['', [Validators.required, Validators.maxLength(100), Validators.pattern(/\S/)]],
    date: ['', Validators.required],
    name: ['', [Validators.required, Validators.maxLength(200), Validators.pattern(/\S/)]],
  });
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
    return this.#stagesAfter(stage).map((later) => STAGE_NAMES[later]);
  }

  #stagesAfter(stage: Stage): Stage[] {
    const done = this.done().map((entry) => entry.stage);
    return done.slice(done.indexOf(stage) + 1);
  }

  protected over(days: number | null, expected: number | null): number {
    return days === null || expected === null ? 0 : Math.max(0, days - expected);
  }

  protected submitNext(stage: Stage): Promise<void> {
    if (this.doneOn.invalid) {
      this.doneOn.markAsTouched();
      return Promise.resolve();
    }
    return this.#post(
      `${this.#url}/stages`,
      { stage, doneOn: this.doneOn.value },
      `"${STAGE_NAMES[stage]}" submitted.`,
    );
  }

  protected submitOrder(kind: OrderKind): Promise<void> {
    const file = this.orderPdf();
    this.#orderTried.set(true);
    if (this.order.invalid || !file) {
      this.order.markAllAsTouched();
      return Promise.resolve();
    }
    const order = { ...this.order.getRawValue(), file };
    return this.#run(
      () => this.#documents.submitOrder(this.#id, kind, order),
      `${ORDERS[kind].name} uploaded.`,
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
    return this.#post(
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
      `${removed.join(', ')} will be removed and must be submitted again.${this.#replacedText(this.#stagesAfter(stage))}`,
      `Moved back to "${STAGE_NAMES[stage]}".`,
    );
  }

  protected makePending(): Promise<void> {
    return this.#moveBack(
      null,
      'Make this project pending again?',
      `The allotment date and the engineer will be removed.${this.#replacedText(['ALLOTMENT_ORDER'])}`,
      'The project is pending again.',
    );
  }

  /** Names the current PDFs of these kinds, because moving back marks them as replaced. */
  #replacedText(kinds: string[]): string {
    const names = this.documents()
      .filter((document) => !document.replacedAt && kinds.includes(document.kind))
      .map((document) => `${document.name} ${document.orderNumber ?? ''}`.trim());
    return names.length > 0
      ? ` These PDFs will be marked as replaced, and only the admin can still see them: ${names.join(', ')}.`
      : '';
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
      await this.#post(`${this.#url}/move-back`, { stage, reason }, success);
    }
  }

  #post(url: string, body: object, success: string): Promise<void> {
    return this.#run(() => firstValueFrom(this.#http.post(url, body)), success);
  }

  async #run(action: () => Promise<unknown>, success: string): Promise<void> {
    if (this.busy()) {
      return;
    }
    this.busy.set(true);
    this.correctionError.set('');
    this.#toast.clear();
    try {
      await action();
      this.doneOn.reset();
      this.order.reset();
      this.orderPdf.set(null);
      this.#orderTried.set(false);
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
      const next = this.nextOrder();
      if (next) {
        suggestName(this.order.controls.name, next.prefix + this.project()!.name);
      }
    } catch (error) {
      this.loadError.set(errorMessage(error));
      return;
    }
    this.documentsError.set('');
    try {
      this.documents.set(await this.#documents.findByProject(this.#id));
    } catch (error) {
      this.documentsError.set(errorMessage(error));
    }
  }
}
