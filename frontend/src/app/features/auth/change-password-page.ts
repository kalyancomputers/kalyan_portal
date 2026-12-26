import { Component, inject, signal } from '@angular/core';
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { errorMessage } from '../../core/errors/api-error';

@Component({
  selector: 'app-change-password-page',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    MatButtonModule,
    MatCardModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatInputModule,
  ],
  templateUrl: './change-password-page.html',
  styleUrl: './change-password-page.scss',
})
export class ChangePasswordPage {
  readonly #auth = inject(AuthService);
  readonly #router = inject(Router);

  protected readonly form = inject(NonNullableFormBuilder).group({
    current: ['', Validators.required],
    // The same limits as PasswordRules in the backend
    next: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(72)]],
    repeat: ['', [Validators.required, sameAsNew]],
  });
  protected readonly required = this.#auth.user()?.mustChangePassword ?? false;
  protected readonly show = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  protected async save(): Promise<void> {
    this.form.controls.repeat.updateValueAndValidity();
    if (this.busy() || this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.busy.set(true);
    this.error.set('');
    const { current, next } = this.form.getRawValue();
    try {
      await this.#auth.changePassword(current, next);
      await this.#router.navigate(['/login'], { queryParams: { passwordChanged: '' } });
    } catch (error) {
      this.error.set(errorMessage(error));
    } finally {
      this.busy.set(false);
    }
  }

  protected async logOut(): Promise<void> {
    try {
      await this.#auth.logout();
      await this.#router.navigate(['/login']);
    } catch (error) {
      this.error.set(errorMessage(error));
    }
  }
}

function sameAsNew(control: AbstractControl): ValidationErrors | null {
  return control.parent && control.value !== control.parent.get('next')?.value
    ? { different: true }
    : null;
}
