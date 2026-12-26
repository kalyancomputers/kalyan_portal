import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { TemporaryPassword } from './people.models';

/** The only time the temporary password can be seen. */
@Component({
  imports: [MatButtonModule, MatDialogModule],
  template: `
    <h2 mat-dialog-title>Temporary password</h2>
    <mat-dialog-content>
      <p>Give these to the person. The password must be changed at the first sign-in.</p>
      <dl>
        <dt>Username</dt>
        <dd>{{ data.username }}</dd>
        <dt>Password</dt>
        <dd>
          <code>{{ data.temporaryPassword }}</code>
          <button matButton="outlined" (click)="copy()">{{ copyLabel() }}</button>
        </dd>
      </dl>
      <p><b>It is shown only once.</b> If it gets lost, use "Reset password".</p>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button matButton="filled" mat-dialog-close>I have noted it</button>
    </mat-dialog-actions>
  `,
  styles: `
    dl {
      display: grid;
      grid-template-columns: auto 1fr;
      align-items: center;
      gap: 0.5rem 1rem;
      color: var(--mat-sys-on-surface);
    }
    dd {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.75rem;
      margin: 0;
      font-weight: 600;
    }
    code {
      font-size: 1.125rem;
    }
  `,
})
export class PasswordDialog {
  protected readonly data = inject<TemporaryPassword>(MAT_DIALOG_DATA);
  protected readonly copyLabel = signal('Copy');

  protected async copy(): Promise<void> {
    try {
      await navigator.clipboard.writeText(this.data.temporaryPassword);
      this.copyLabel.set('Copied');
    } catch {
      this.copyLabel.set('Copy failed, please write it down');
    }
  }
}
