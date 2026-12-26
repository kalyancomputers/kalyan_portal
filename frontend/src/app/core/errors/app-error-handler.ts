import { HttpErrorResponse } from '@angular/common/http';
import { ErrorHandler, Injectable } from '@angular/core';

const MAX_BYTES = 4000;
const MAX_PER_MINUTE = 5;

/** Sends unexpected errors to the server log. The server has its own size and rate limit. */
@Injectable()
export class AppErrorHandler implements ErrorHandler {
  #minute = 0;
  #sent = new Set<string>();

  handleError(error: unknown): void {
    console.error(error);
    // The server has already logged failed API calls
    if (error instanceof HttpErrorResponse) {
      return;
    }
    const report = describe(error);
    if (this.#allows(report)) {
      // Not HttpClient: a problem there must not cause another report
      fetch('/api/client-errors', {
        method: 'POST',
        headers: { 'Content-Type': 'text/plain' },
        body: new TextEncoder().encode(report).slice(0, MAX_BYTES),
        keepalive: true,
      }).catch(() => undefined);
    }
  }

  #allows(report: string): boolean {
    const minute = Math.floor(Date.now() / 60_000);
    if (minute !== this.#minute) {
      this.#minute = minute;
      this.#sent.clear();
    }
    if (this.#sent.size >= MAX_PER_MINUTE || this.#sent.has(report)) {
      return false;
    }
    this.#sent.add(report);
    return true;
  }
}

/** Page path, message and stack. Query strings are removed: they can hold personal data. */
function describe(error: unknown): string {
  const text = error instanceof Error ? (error.stack ?? error.message) : String(error);
  const withoutQueries = text.replace(/(https?:\/\/[^\s?#)]*)[?#][^\s:)]*/g, '$1');
  return `page=${location.pathname} ${withoutQueries}`;
}
