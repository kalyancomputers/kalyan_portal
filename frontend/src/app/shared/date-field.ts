import {
  AfterContentInit,
  ChangeDetectorRef,
  Component,
  DestroyRef,
  computed,
  inject,
  input,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ControlValueAccessor, FormControl, NgControl, ReactiveFormsModule } from '@angular/forms';
import { DateAdapter, ErrorStateMatcher, MAT_DATE_FORMATS } from '@angular/material/core';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { PORTAL_DATE_FORMATS, PortalDateAdapter, fromIso, toIso } from './portal-date-adapter';

/**
 * A date input with the portal's calendar. Use it like an input in a form:
 *   <app-date-field inputId="x" formControlName="x" [max]="today" />
 * Its value is yyyy-mm-dd, or an empty text. A date can also be typed as dd-mm-yyyy.
 */
@Component({
  selector: 'app-date-field',
  imports: [MatDatepickerModule, MatFormFieldModule, MatInputModule, ReactiveFormsModule],
  providers: [
    { provide: DateAdapter, useClass: PortalDateAdapter },
    { provide: MAT_DATE_FORMATS, useValue: PORTAL_DATE_FORMATS },
  ],
  template: `
    <mat-form-field appearance="outline" subscriptSizing="dynamic">
      <input
        matInput
        placeholder="dd-mm-yyyy"
        autocomplete="off"
        [id]="inputId()"
        [matDatepicker]="calendar"
        [min]="minDate()"
        [max]="maxDate()"
        [formControl]="inner"
        [errorStateMatcher]="matcher"
        (click)="calendar.open()"
        (blur)="touched()"
      />
      <mat-datepicker-toggle matIconSuffix [for]="calendar" />
      <mat-datepicker #calendar panelClass="portal-calendar" (closed)="touched()" />
      @if (hint()) {
        <mat-hint>{{ hint() }}</mat-hint>
      }
      <mat-error>{{ problem() }}</mat-error>
    </mat-form-field>
  `,
  styles: `
    mat-form-field {
      width: 100%;
    }
    mat-datepicker-toggle {
      margin-right: 0.25rem;
    }
  `,
})
export class DateField implements ControlValueAccessor, AfterContentInit {
  readonly inputId = input.required<string>();
  /** The earliest and latest allowed day, as yyyy-mm-dd. */
  readonly min = input('');
  readonly max = input('');
  readonly hint = input('');

  protected readonly minDate = computed(() => fromIso(this.min()));
  protected readonly maxDate = computed(() => fromIso(this.max()));
  protected readonly inner = new FormControl<Date | null>(null);
  protected readonly matcher: ErrorStateMatcher = {
    isErrorState: () => !!this.#outer.invalid && !!this.#outer.touched,
  };

  readonly #outer = inject(NgControl, { self: true });
  readonly #changes = inject(ChangeDetectorRef);
  readonly #destroyed = inject(DestroyRef);
  #onChange: (value: string) => void = () => undefined;
  protected touched: () => void = () => undefined;

  constructor() {
    this.#outer.valueAccessor = this;
    this.inner.valueChanges
      .pipe(takeUntilDestroyed())
      .subscribe((date) => this.#onChange(date ? toIso(date) : ''));
  }

  ngAfterContentInit(): void {
    const control = this.#outer.control!;
    // A date that cannot be read, or is out of range, makes the whole form invalid
    control.addValidators(() => this.inner.errors);
    control.updateValueAndValidity({ emitEvent: false });
    control.events
      .pipe(takeUntilDestroyed(this.#destroyed))
      .subscribe(() => this.#changes.markForCheck());
  }

  writeValue(value: string | null): void {
    this.inner.setValue(fromIso(value ?? ''), { emitEvent: false });
    this.#changes.markForCheck();
  }

  registerOnChange(onChange: (value: string) => void): void {
    this.#onChange = onChange;
  }

  registerOnTouched(onTouched: () => void): void {
    this.touched = onTouched;
  }

  setDisabledState(disabled: boolean): void {
    if (disabled) {
      this.inner.disable({ emitEvent: false });
    } else {
      this.inner.enable({ emitEvent: false });
    }
  }

  protected problem(): string {
    if (this.inner.hasError('matDatepickerParse')) {
      return 'Enter a real date as dd-mm-yyyy, for example 05-10-2026.';
    }
    if (this.inner.hasError('matDatepickerMax')) {
      return this.max() ? `The latest possible date is ${indian(this.max())}.` : '';
    }
    if (this.inner.hasError('matDatepickerMin')) {
      return `The earliest possible date is ${indian(this.min())}.`;
    }
    return 'Enter the date.';
  }
}

function indian(iso: string): string {
  return iso.split('-').reverse().join('-');
}
