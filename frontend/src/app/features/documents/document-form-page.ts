import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { errorMessage } from '../../core/errors/api-error';
import { nameOf, suggestName } from '../../shared/document-name';
import { PdfField } from '../../shared/pdf-field';
import { Toast } from '../../shared/toast';
import { Project } from '../projects/project.models';
import { ADDED_KINDS, CATEGORY_NAMES, DocumentKind, Documents } from './documents';

/** Adds a bill, drawing, report or other PDF to a project. */
@Component({
  selector: 'app-document-form-page',
  imports: [
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    PdfField,
    ReactiveFormsModule,
    RouterLink,
  ],
  template: `
    <h1 class="page-title">Add document</h1>
    <p class="page-subtitle">Only you, the admin, can see it. Engineers and officers cannot.</p>

    @if (error()) {
      <p class="form-error" role="alert">{{ error() }}</p>
    }
    @if (projects(); as projects) {
      <form class="card form" [formGroup]="form" (ngSubmit)="save()">
        <div class="field">
          <span class="label" id="projectId-label">Project *</span>
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-select
              formControlName="projectId"
              aria-labelledby="projectId-label"
              [placeholder]="projects.length ? 'Select project' : 'There is no project yet'"
            >
              @for (project of projects; track project.id) {
                <mat-option [value]="'' + project.id"
                  >{{ project.code }} · {{ project.name }}</mat-option
                >
              }
            </mat-select>
            <mat-error>Select the project.</mat-error>
          </mat-form-field>
        </div>
        <div class="field">
          <span class="label" id="kind-label">Category *</span>
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-select
              formControlName="kind"
              aria-labelledby="kind-label"
              placeholder="Select category"
            >
              @for (kind of kinds; track kind) {
                <mat-option [value]="kind">{{ categoryNames[kind] }}</mat-option>
              }
            </mat-select>
            <mat-error>Select the category.</mat-error>
          </mat-form-field>
        </div>
        <div class="field">
          <label for="name">Document name *</label>
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <input matInput id="name" formControlName="name" autocomplete="off" />
            <mat-error>Enter the document name, at most 200 characters.</mat-error>
          </mat-form-field>
        </div>
        <app-pdf-field
          label="PDF *"
          [missing]="tried() && !pdf() ? 'Choose the PDF.' : ''"
          [file]="pdf()"
          (fileChange)="choosePdf($event)"
        />
        <div class="buttons">
          <a matButton="outlined" routerLink="/documents">Cancel</a>
          <button matButton="filled" type="submit" [disabled]="busy()">
            {{ busy() ? 'Uploading...' : 'Add document' }}
          </button>
        </div>
      </form>
    }
  `,
  styles: `
    .card {
      max-width: 40rem;
    }
    .buttons {
      display: flex;
      justify-content: flex-end;
      gap: 0.75rem;
    }
  `,
})
export class DocumentFormPage {
  readonly #http = inject(HttpClient);
  readonly #documents = inject(Documents);
  readonly #router = inject(Router);
  readonly #toast = inject(Toast);

  protected readonly categoryNames = CATEGORY_NAMES;
  protected readonly kinds = ADDED_KINDS;
  protected readonly form = inject(NonNullableFormBuilder).group({
    projectId: ['', Validators.required],
    kind: ['' as DocumentKind | '', Validators.required],
    name: ['', [Validators.required, Validators.maxLength(200), Validators.pattern(/\S/)]],
  });
  protected readonly pdf = signal<File | null>(null);
  protected readonly projects = signal<Project[] | undefined>(undefined);
  protected readonly tried = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  constructor() {
    void this.#loadProjects();
  }

  /** Suggests the name of the file as the name of the document. */
  protected choosePdf(file: File | null): void {
    this.pdf.set(file);
    suggestName(this.form.controls.name, nameOf(file));
  }

  protected async save(): Promise<void> {
    const pdf = this.pdf();
    const { projectId, kind, name } = this.form.getRawValue();
    this.tried.set(true);
    if (this.busy() || this.form.invalid || !kind || !pdf) {
      this.form.markAllAsTouched();
      return;
    }
    this.busy.set(true);
    this.#toast.clear();
    try {
      await this.#documents.add(projectId, kind, name, pdf);
      await this.#router.navigate(['/documents']);
      this.#toast.success(`"${name.trim()}" added.`);
    } catch (error) {
      this.#toast.error(error);
    } finally {
      this.busy.set(false);
    }
  }

  async #loadProjects(): Promise<void> {
    try {
      const projects = await firstValueFrom(this.#http.get<Project[]>('/api/projects'));
      this.projects.set(projects.filter((project) => !project.archived));
    } catch (error) {
      this.error.set(errorMessage(error));
    }
  }
}
