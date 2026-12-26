import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { errorMessage } from '../errors/api-error';
import { LoginResponse, User } from './auth.models';

const LOCK = 'portal-login';

/**
 * Holds the current login. The access token stays in memory and is never written to browser storage. The refresh
 * token is in an HttpOnly cookie that this code cannot read.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  readonly #http = inject(HttpClient);
  readonly #user = signal<User | null>(null);
  #accessToken: string | null = null;
  #refreshing: Promise<boolean> | null = null;

  readonly user = this.#user.asReadonly();

  /** Why an earlier login could not be restored, if the reason is a fault and not simply a missing login. */
  readonly startProblem = signal('');

  get accessToken(): string | null {
    return this.#accessToken;
  }

  login(username: string, password: string): Promise<void> {
    return this.#withLock(async () => {
      this.#start(
        await firstValueFrom(
          this.#http.post<LoginResponse>('/api/auth/login', { username, password }),
        ),
      );
    });
  }

  /** Called once when the page loads. Without a valid cookie the user simply sees the login page. */
  async restoreLogin(): Promise<void> {
    try {
      await this.#refresh();
    } catch (error) {
      this.startProblem.set(errorMessage(error));
    }
  }

  /**
   * Gets a new access token after the server refused `refusedToken`. Requests that fail together share one refresh.
   * Returns false if the login has ended.
   */
  async renew(refusedToken: string | null): Promise<boolean> {
    if (this.#accessToken && this.#accessToken !== refusedToken) {
      return true;
    }
    return this.#refresh();
  }

  logout(): Promise<void> {
    return this.#withLock(async () => {
      await firstValueFrom(this.#http.post('/api/auth/logout', null));
      this.#end();
    });
  }

  /** The server ends every login of the user, so they have to log in again. */
  async changePassword(currentPassword: string, newPassword: string): Promise<void> {
    await firstValueFrom(
      this.#http.post('/api/auth/change-password', { currentPassword, newPassword }),
    );
    this.#end();
  }

  #refresh(): Promise<boolean> {
    this.#refreshing ??= this.#withLock(() => this.#requestNewToken()).finally(
      () => (this.#refreshing = null),
    );
    return this.#refreshing;
  }

  async #requestNewToken(): Promise<boolean> {
    const before = this.#user();
    try {
      const response = await firstValueFrom(
        this.#http.post<LoginResponse>('/api/auth/refresh', null),
      );
      this.#start(response);
      // Someone else logged in from another tab: do not repeat this user's request under the other name
      return before === null || before.id === response.user.id;
    } catch (error) {
      if (error instanceof HttpErrorResponse && error.status === 401) {
        this.#end();
        return false;
      }
      throw error;
    }
  }

  /**
   * One tab at a time. All tabs share the refresh cookie, and the server ends the login if a refresh token is
   * used twice.
   */
  async #withLock<T>(action: () => Promise<T>): Promise<T> {
    // Browsers offer locks only on HTTPS and localhost, which the Secure cookie needs as well
    return navigator.locks ? await navigator.locks.request(LOCK, action) : action();
  }

  #start(response: LoginResponse): void {
    this.#accessToken = response.accessToken;
    this.#user.set(response.user);
  }

  #end(): void {
    this.#accessToken = null;
    this.#user.set(null);
  }
}
