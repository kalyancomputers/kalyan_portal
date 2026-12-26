import { Injectable } from '@angular/core';
import { MAT_NATIVE_DATE_FORMATS, MatDateFormats, NativeDateAdapter } from '@angular/material/core';

const TYPED_DATE = 'typed date';

export const PORTAL_DATE_FORMATS: MatDateFormats = {
  parse: { ...MAT_NATIVE_DATE_FORMATS.parse, dateInput: TYPED_DATE },
  display: {
    ...MAT_NATIVE_DATE_FORMATS.display,
    dateInput: TYPED_DATE,
    monthYearLabel: { month: 'long', year: 'numeric' },
  },
};

/** Reads and shows dates as dd-mm-yyyy. "Today" is the day in India, as in the backend. */
@Injectable()
export class PortalDateAdapter extends NativeDateAdapter {
  override today(): Date {
    return fromIso(todayInIndia())!;
  }

  override parse(value: unknown): Date | null {
    const text = String(value ?? '').trim();
    if (!text) {
      return null;
    }
    const [, day, month, year] = /^(\d{1,2})[-/. ](\d{1,2})[-/. ](\d{4})$/.exec(text) ?? [];
    const iso = `${year}-${month?.padStart(2, '0')}-${day?.padStart(2, '0')}`;
    const date = fromIso(iso);
    // Refuses 31-02-2026, which would silently become a day in March
    return date && toIso(date) === iso ? date : this.invalid();
  }

  override format(date: Date, displayFormat: object | string): string {
    return displayFormat === TYPED_DATE
      ? toIso(date).split('-').reverse().join('-')
      : super.format(date, displayFormat as object);
  }
}

/** Today as yyyy-mm-dd in India. */
export function todayInIndia(): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Kolkata' }).format(new Date());
}

/** From yyyy-mm-dd, the format of the backend. */
export function fromIso(iso: string): Date | null {
  const [year, month, day] = iso.split('-').map(Number);
  return year && month && day ? new Date(year, month - 1, day) : null;
}

export function toIso(date: Date): string {
  const two = (value: number) => String(value).padStart(2, '0');
  return `${date.getFullYear()}-${two(date.getMonth() + 1)}-${two(date.getDate())}`;
}
