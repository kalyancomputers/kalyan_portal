import { Component, Injectable, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MAT_SNACK_BAR_DATA, MatSnackBar, MatSnackBarRef } from '@angular/material/snack-bar';
import { NavigationStart, Router } from '@angular/router';
import { errorMessage } from '../core/errors/api-error';

interface Message {
  kind: 'success' | 'error';
  text: string;
}

@Component({
  imports: [MatButtonModule, MatIconModule],
  template: `
    <mat-icon [class]="message.kind">{{
      message.kind === 'success' ? 'check_circle' : 'error'
    }}</mat-icon>
    <span>{{ message.text }}</span>
    <button matIconButton aria-label="Close message" (click)="bar.dismiss()">
      <mat-icon>close</mat-icon>
    </button>
  `,
  styles: `
    :host {
      display: flex;
      align-items: center;
      gap: 0.75rem;
    }
    span {
      flex: 1;
      overflow-wrap: anywhere;
    }
    mat-icon {
      flex: none;
    }
    .success {
      color: #1f7a43;
    }
    .error {
      color: #a3271d;
    }
  `,
})
class ToastMessage {
  protected readonly message = inject<Message>(MAT_SNACK_BAR_DATA);
  protected readonly bar = inject(MatSnackBarRef);
}

/**
 * Short messages at the top of the screen about something the user has just done.
 * Problems with one field stay next to that field, and a page that cannot load says so in the page.
 */
@Injectable({ providedIn: 'root' })
export class Toast {
  readonly #bar = inject(MatSnackBar);
  #showsError = false;

  constructor() {
    inject(Router).events.subscribe((event) => {
      if (event instanceof NavigationStart && this.#showsError) {
        this.clear();
      }
    });
  }

  success(text: string): void {
    this.#show({ kind: 'success', text }, 4000);
  }

  /** Stays until it is closed, so that nobody misses it. */
  error(error: unknown, before = ''): void {
    this.#show({ kind: 'error', text: before + errorMessage(error) }, 0);
  }

  clear(): void {
    this.#showsError = false;
    this.#bar.dismiss();
  }

  #show(data: Message, duration: number): void {
    this.#showsError = data.kind === 'error';
    this.#bar.openFromComponent(ToastMessage, {
      data,
      duration,
      politeness: data.kind === 'error' ? 'assertive' : 'polite',
      horizontalPosition: 'end',
      verticalPosition: 'top',
      panelClass: ['portal-toast', data.kind],
    });
  }
}
