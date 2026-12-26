import { HttpErrorResponse } from '@angular/common/http';
import { PopupBlocked } from './popup-blocked';

/** Says what went wrong with a failed API call. The server's own messages are written for users. */
export function errorMessage(error: unknown): string {
  if (error instanceof PopupBlocked) {
    return error.message;
  }
  if (!(error instanceof HttpErrorResponse)) {
    return 'Something went wrong on this page. Reload it and try again.';
  }
  const body = error.error as {
    message?: unknown;
    requestId?: unknown;
    fieldErrors?: Record<string, string>;
  } | null;
  const fieldErrors = Object.values(body?.fieldErrors ?? {});
  if (fieldErrors.length > 0) {
    return fieldErrors.join(' ');
  }
  if (typeof body?.message === 'string') {
    return error.status >= 500 && body.requestId
      ? `${body.message} Reference for the log files: ${body.requestId}`
      : body.message;
  }
  if (error.status === 0) {
    return navigator.onLine
      ? 'The portal server cannot be reached. It may be stopped, or your network blocks it.'
      : 'This device has no network connection.';
  }
  // The portal server always answers with a message, so this came from something in front of it
  return error.status >= 500
    ? 'The portal server is not running or is still starting. Start it, then try again.'
    : `The server gave an unexpected answer (${error.status}). Reload the page and try again.`;
}
