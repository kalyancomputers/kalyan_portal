import { HttpClient } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { errorMessage } from '../../core/errors/api-error';
import { DateField } from '../../shared/date-field';
import { nameOf, suggestName } from '../../shared/document-name';
import { PdfField } from '../../shared/pdf-field';
import { todayInIndia } from '../../shared/portal-date-adapter';
import { Toast } from '../../shared/toast';
import { Documents, ProjectDocument } from '../documents/documents';
import { Division } from '../locations/location.models';
import { Person } from '../people/people.models';
import { Project } from './project.models';

/** Creates a project, or edits the one in the address. */
@Component({
  selector: 'app-project-form-page',
  imports: [
    DateField,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    PdfField,
    ReactiveFormsModule,
    RouterLink,
  ],
  templateUrl: './project-form-page.html',
  styleUrl: './project-form-page.scss',
})
export class ProjectFormPage {
  readonly #http = inject(HttpClient);
  readonly #router = inject(Router);
  readonly #toast = inject(Toast);
  readonly #documents = inject(Documents);
  protected readonly id = inject(ActivatedRoute).snapshot.paramMap.get('id');

  protected readonly form = inject(NonNullableFormBuilder).group({
    name: ['', [Validators.required, Validators.maxLength(200)]],
    divisionId: ['', Validators.required],
    subDivisionId: ['', Validators.required],
    talukaId: ['', Validators.required],
    allottedOn: [''],
    engineerId: [''],
    documentName: ['', Validators.maxLength(200)],
  });
  readonly #values = toSignal(this.form.valueChanges, { initialValue: this.form.value });

  protected readonly project = signal<Project | undefined>(undefined);
  protected readonly pdf = signal<File | null>(null);
  readonly #currentPdf = signal<ProjectDocument | undefined>(undefined);
  protected readonly pdfHint = computed(() => {
    const current = this.#currentPdf();
    return current
      ? `Now: ${current.name} (${current.fileName}). A new PDF takes its place, the old one is kept as replaced.`
      : '';
  });
  protected readonly divisions = signal<Division[]>([]);
  protected readonly engineers = signal<Person[]>([]);
  protected readonly loaded = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly today = todayInIndia();

  protected readonly allotted = computed(() => (this.project()?.stagesDone ?? 0) > 0);
  protected readonly subDivisions = computed(
    () =>
      this.divisions().find((entry) => String(entry.id) === this.#values().divisionId)
        ?.subDivisions ?? [],
  );
  protected readonly talukas = computed(
    () =>
      this.subDivisions().find((entry) => String(entry.id) === this.#values().subDivisionId)
        ?.talukas ?? [],
  );

  constructor() {
    void this.#load();
  }

  protected divisionChanged(): void {
    this.form.patchValue({ subDivisionId: '', talukaId: '' });
  }

  protected subDivisionChanged(): void {
    this.form.patchValue({ talukaId: '' });
  }

  /** Suggests the name of the file as the name of the document. */
  protected choosePdf(file: File | null): void {
    this.pdf.set(file);
    suggestName(this.form.controls.documentName, nameOf(file));
  }

  protected async save(): Promise<void> {
    const { name, talukaId, allottedOn, engineerId, documentName } = this.form.getRawValue();
    this.error.set('');
    if (this.busy() || this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    if (!allottedOn !== !engineerId) {
      this.error.set('Enter the date allotted and the engineer together, or neither.');
      return;
    }
    const pdf = this.pdf();
    if (pdf && !allottedOn) {
      this.error.set('A PDF can be added only together with the date allotted and the engineer.');
      return;
    }
    if (pdf && !documentName.trim()) {
      this.error.set('Enter the document name.');
      return;
    }
    this.busy.set(true);
    const body = {
      name,
      talukaId: Number(talukaId),
      allottedOn: allottedOn || null,
      engineerId: engineerId ? Number(engineerId) : null,
    };
    try {
      if (this.id) {
        await firstValueFrom(this.#http.put(`/api/projects/${this.id}`, body));
      }
      const id = this.id ?? (await firstValueFrom(this.#http.post<number>('/api/projects', body)));
      if (pdf && !(await this.#uploaded(id, documentName, pdf))) {
        return;
      }
      await this.#router.navigate(['/projects', id]);
      this.#toast.success(this.id ? 'Project saved.' : `Project "${name.trim()}" created.`);
    } catch (error) {
      this.#toast.error(error);
    } finally {
      this.busy.set(false);
    }
  }

  /** The project is already saved here, so when only the PDF fails, the user continues on the edit page. */
  async #uploaded(id: number | string, documentName: string, pdf: File): Promise<boolean> {
    try {
      await this.#documents.addAllotmentOrder(id, documentName, pdf);
      return true;
    } catch (error) {
      await this.#router.navigate(['/projects', id, 'edit']);
      this.#toast.error(error, 'The project is saved, but the PDF is not. ');
      return false;
    }
  }

  async #load(): Promise<void> {
    try {
      const [divisions, engineers, project, documents] = await Promise.all([
        firstValueFrom(this.#http.get<Division[]>('/api/locations')),
        firstValueFrom(this.#http.get<Person[]>('/api/engineers')),
        this.id
          ? firstValueFrom(this.#http.get<Project>(`/api/projects/${this.id}`))
          : Promise.resolve(undefined),
        this.id ? this.#documents.findByProject(this.id) : Promise.resolve([]),
      ]);
      this.divisions.set(divisions);
      // An inactive engineer stays in the list only where already assigned
      this.engineers.set(engineers.filter((e) => e.active || e.id === project?.engineerId));
      this.project.set(project);
      this.#currentPdf.set(
        documents.find((entry) => entry.kind === 'ALLOTMENT_ORDER' && !entry.replacedAt),
      );
      if (project) {
        this.form.patchValue({
          name: project.name,
          divisionId: String(project.place.divisionId),
          subDivisionId: String(project.place.subDivisionId),
          talukaId: String(project.place.talukaId),
          allottedOn: project.stages[0].doneOn ?? '',
          engineerId: project.engineerId ? String(project.engineerId) : '',
        });
        if (this.allotted()) {
          this.form.controls.allottedOn.disable();
        }
      }
      this.loaded.set(true);
    } catch (error) {
      this.error.set(errorMessage(error));
    }
  }
}
