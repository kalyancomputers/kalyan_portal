import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { firstValueFrom } from 'rxjs';
import { LoginPage } from '../../features/auth/login-page';
import { adminGuard } from './admin.guard';
import { loggedInGuard, readyToWorkGuard } from './auth.guards';
import { authInterceptor } from './auth.interceptor';
import { AuthService } from './auth.service';

@Component({ template: 'page' })
class EmptyPage {}

describe('login', () => {
  let server: HttpTestingController;
  let auth: AuthService;
  let http: HttpClient;
  let router: Router;

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        provideRouter([
          { path: 'login', component: LoginPage },
          { path: 'change-password', canActivate: [loggedInGuard], component: EmptyPage },
          { path: 'projects', canActivate: [readyToWorkGuard], component: EmptyPage },
          { path: 'locations', canActivate: [adminGuard], component: EmptyPage },
          { path: '', canActivate: [readyToWorkGuard], component: EmptyPage },
        ]),
      ],
    });
    server = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthService);
    http = TestBed.inject(HttpClient);
    router = TestBed.inject(Router);
  });

  afterEach(() => server.verify());

  function answer(token: string, mustChangePassword = false) {
    const user = { id: 1, username: 'a', fullName: 'A', role: 'ADMIN', mustChangePassword };
    return { accessToken: token, expiresInSeconds: 900, user };
  }

  /** Waits until the app has sent the request. */
  function request(url: string) {
    return vi.waitFor(() => server.expectOne(url));
  }

  async function logIn(mustChangePassword = false) {
    const done = auth.login('a', 'secret-password');
    (await request('/api/auth/login')).flush(answer('token-1', mustChangePassword));
    await done;
  }

  async function submitForm() {
    const harness = await RouterTestingHarness.create('/login?returnUrl=%2Fprojects');
    const page = harness.routeNativeElement!;
    for (const input of Array.from(page.querySelectorAll('input'))) {
      input.value = 'secret-password';
      input.dispatchEvent(new Event('input'));
    }
    page.querySelector('form')!.dispatchEvent(new Event('submit'));
    return page;
  }

  it('opens the requested page and keeps the token out of browser storage', async () => {
    await submitForm();
    (await request('/api/auth/login')).flush(answer('token-1'));
    await vi.waitFor(() => expect(router.url).toBe('/projects'));
    expect(auth.accessToken).toBe('token-1');
    expect(localStorage.length + sessionStorage.length).toBe(0);
    expect(document.cookie).not.toContain('token-1');
  });

  it('shows why a login was refused', async () => {
    const page = await submitForm();
    (await request('/api/auth/login')).flush(
      { message: 'Wrong username or password.' },
      { status: 401, statusText: 'Unauthorized' },
    );
    await vi.waitFor(() =>
      expect(page.querySelector('[role=alert]')?.textContent).toBe('Wrong username or password.'),
    );
    expect(auth.user()).toBeNull();
    expect(page.querySelector('mat-error')).toBeNull();
  });

  it('renews the token once for several refused requests and repeats them', async () => {
    await logIn();
    const results = ['/api/x', '/api/y'].map((url) => firstValueFrom(http.get(url)));
    for (const url of ['/api/x', '/api/y']) {
      const first = await request(url);
      expect(first.request.headers.get('Authorization')).toBe('Bearer token-1');
      first.flush(null, { status: 401, statusText: 'Unauthorized' });
    }
    // expectOne fails if there is a second refresh
    (await request('/api/auth/refresh')).flush(answer('token-2'));
    for (const url of ['/api/x', '/api/y']) {
      const repeated = await request(url);
      expect(repeated.request.headers.get('Authorization')).toBe('Bearer token-2');
      repeated.flush(url);
    }
    expect(await Promise.all(results)).toEqual(['/api/x', '/api/y']);
  });

  it('goes to the login page when the login has ended', async () => {
    await logIn();
    const result = firstValueFrom(http.get('/api/x')).catch((error) => error.status);
    (await request('/api/x')).flush(null, { status: 401, statusText: 'Unauthorized' });
    (await request('/api/auth/refresh')).flush(null, { status: 401, statusText: 'Unauthorized' });
    expect(await result).toBe(401);
    await vi.waitFor(() => expect(router.url).toMatch(/^\/login/));
    expect(auth.accessToken).toBeNull();
  });

  it('allows only the password change with a temporary password', async () => {
    await logIn(true);
    await router.navigateByUrl('/projects');
    expect(router.url).toBe('/change-password');
  });

  it('says that the server is not running', async () => {
    const page = await submitForm();
    // What the web server in front of the portal answers when nothing runs behind it
    (await request('/api/auth/login')).flush('', { status: 502, statusText: 'Bad Gateway' });
    await vi.waitFor(() =>
      expect(page.querySelector('[role=alert]')?.textContent).toContain('server is not running'),
    );
  });

  it('keeps other roles out of admin screens', async () => {
    const done = auth.login('a', 'secret-password');
    const response = answer('token-1');
    response.user.role = 'ENGINEER';
    (await request('/api/auth/login')).flush(response);
    await done;
    await router.navigateByUrl('/locations');
    expect(router.url).toBe('/');
  });
});
