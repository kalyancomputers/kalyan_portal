import { FormControl } from '@angular/forms';

/** The same limit as in the backend. */
const MAX_LENGTH = 200;

/** Fills the box of a document name, but never replaces what the user has typed. */
export function suggestName(box: FormControl<string>, name: string): void {
  if (box.pristine || !box.value.trim()) {
    box.setValue(name.slice(0, MAX_LENGTH));
    box.markAsPristine();
  }
}

/** The name of the chosen file without ".pdf". The server adds that again. */
export function nameOf(file: File | null): string {
  return file?.name.replace(/\.pdf$/i, '') ?? '';
}
