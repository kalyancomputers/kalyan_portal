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
import { todayInIndia } from '../../shared/portal-date-adapter';
import { Toast } from '../../shared/toast';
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
  protected readonly id = inject(ActivatedRoute).snapshot.paramMap.get('id');

  protected readonly form = inject(NonNullableFormBuilder).group({
    name: ['', [Validators.required, Validators.maxLength(200)]],
    divisionId: ['', Validators.required],
    subDivisionId: ['', Validators.required],
    talukaId: ['', Validators.required],
    allottedOn: [''],
    engineerId: [''],
  });
  readonly #values = toSignal(this.form.valueChanges, { initialValue: this.form.value });

  protected readonly project = signal<Project | undefined>(undefined);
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

  protected async save(): Promise<void> {
    const { name, talukaId, allottedOn, engineerId } = this.form.getRawValue();
    this.error.set('');
    if (this.busy() || this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    if (!allottedOn !== !engineerId) {
      this.error.set('Enter the date allotted and the engineer together, or neither.');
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
      await this.#router.navigate(['/projects', id]);
      this.#toast.success(this.id ? 'Project saved.' : `Project "${name.trim()}" created.`);
    } catch (error) {
      this.#toast.error(error);
    } finally {
      this.busy.set(false);
    }
  }

  async #load(): Promise<void> {
    try {
      const [divisions, engineers, project] = await Promise.all([
        firstValueFrom(this.#http.get<Division[]>('/api/locations')),
        firstValueFrom(this.#http.get<Person[]>('/api/engineers')),
        this.id
          ? firstValueFrom(this.#http.get<Project>(`/api/projects/${this.id}`))
          : Promise.resolve(undefined),
      ]);
      this.divisions.set(divisions);
      // An inactive engineer stays in the list only where already assigned
      this.engineers.set(engineers.filter((e) => e.active || e.id === project?.engineerId));
      this.project.set(project);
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
