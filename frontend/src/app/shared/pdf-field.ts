import { Component, ElementRef, input, model, signal, viewChild } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';

const MAX_BYTES = 25 * 1024 * 1024;

/**
 * Chooses one PDF of at most 25 MB:
 *   <app-pdf-field label="Upload PDF" [(file)]="file" [missing]="..." />
 * The server checks the file again, including its content.
 */
@Component({
  selector: 'app-pdf-field',
  imports: [MatButtonModule],
  template: `
    <span class="label">{{ label() }}</span>
    <div class="box" [class.invalid]="problem() || missing()">
      <button
        matButton="outlined"
        type="button"
        [attr.aria-label]="label() + ': choose file'"
        (click)="picker.click()"
      >
        Choose file
      </button>
      <span class="name">{{ file()?.name ?? 'No file chosen' }}</span>
      @if (file()) {
        <button matButton type="button" (click)="choose(null)">Remove</button>
      }
    </div>
    <input
      #picker
      hidden
      type="file"
      accept="application/pdf,.pdf"
      (change)="choose(picker.files?.item(0) ?? null)"
    />
    @if (problem() || missing()) {
      <small class="form-error" role="alert">{{ problem() || missing() }}</small>
    } @else {
      <small class="muted">{{ hint() || 'PDF, at most 25 MB' }}</small>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: 0.25rem;
    }
    .label {
      font-weight: 500;
    }
    .box {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      min-height: 2.5rem;
      padding: 0.25rem 0.5rem;
      border: 1px solid var(--portal-field-line);
      border-radius: 6px;
      box-sizing: border-box;
    }
    .invalid {
      border-color: var(--mat-sys-error);
    }
    .name {
      flex: 1;
      min-width: 0;
      overflow-wrap: anywhere;
    }
    button {
      flex: none;
      --mat-button-outlined-container-height: 2rem;
      --mat-button-text-container-height: 2rem;
    }
  `,
})
export class PdfField {
  readonly label = input.required<string>();
  readonly hint = input('');
  /** Shown when a file is needed and none was chosen. */
  readonly missing = input('');
  readonly file = model<File | null>(null);

  protected readonly problem = signal('');
  protected readonly pickerElement = viewChild.required<ElementRef<HTMLInputElement>>('picker');

  protected choose(file: File | null): void {
    const problem = file ? problemOf(file) : '';
    this.problem.set(problem);
    this.file.set(problem ? null : file);
    // Otherwise choosing the same file again would do nothing
    this.pickerElement().nativeElement.value = '';
  }
}

function problemOf(file: File): string {
  if (!file.name.toLowerCase().endsWith('.pdf')) {
    return `"${file.name}" is not a PDF.`;
  }
  if (file.size > MAX_BYTES) {
    return `"${file.name}" has ${(file.size / 1024 / 1024).toFixed(1)} MB. At most 25 MB are possible.`;
  }
  return '';
}
