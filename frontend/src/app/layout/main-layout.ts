import { BreakpointObserver } from '@angular/cdk/layout';
import { Component, computed, inject, linkedSignal, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatSidenavModule } from '@angular/material/sidenav';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { map } from 'rxjs';
import { ROLE_NAMES, Role } from '../core/auth/auth.models';
import { AuthService } from '../core/auth/auth.service';
import { Toast } from '../shared/toast';

interface MenuEntry {
  label: string;
  path: string;
  roles: Role[];
}

/** Add an entry when its screen is finished. The server decides what each role can really do. */
const MENU: MenuEntry[] = [
  { label: 'Dashboard', path: '/', roles: ['ADMIN'] },
  { label: 'Documents', path: '/', roles: ['OFFICER'] },
  { label: 'Projects', path: '/projects', roles: ['ADMIN'] },
  { label: 'Documents', path: '/documents', roles: ['ADMIN'] },
  { label: 'My projects', path: '/projects', roles: ['ENGINEER'] },
  { label: 'Engineers & Staff', path: '/engineers', roles: ['ADMIN'] },
  { label: 'Divisions & Talukas', path: '/locations', roles: ['ADMIN'] },
  { label: 'Government Officers', path: '/officers', roles: ['ADMIN'] },
  { label: 'Stage timelines', path: '/stage-timelines', roles: ['ADMIN'] },
];

/** The side menu and top bar around every screen that needs a login. */
@Component({
  selector: 'app-main-layout',
  imports: [
    RouterLink,
    RouterLinkActive,
    RouterOutlet,
    MatButtonModule,
    MatIconModule,
    MatMenuModule,
    MatSidenavModule,
  ],
  templateUrl: './main-layout.html',
  styleUrl: './main-layout.scss',
})
export class MainLayout {
  readonly #auth = inject(AuthService);
  readonly #router = inject(Router);
  readonly #toast = inject(Toast);

  protected readonly user = this.#auth.user;
  protected readonly roleName = computed(() => {
    const user = this.user();
    return user ? ROLE_NAMES[user.role] : '';
  });
  protected readonly menu = computed(() => {
    const role = this.user()?.role;
    return MENU.filter((entry) => role && entry.roles.includes(role));
  });
  protected readonly narrow = toSignal(
    inject(BreakpointObserver)
      .observe('(max-width: 60rem)')
      .pipe(map((state) => state.matches)),
    { requireSync: true },
  );
  /** Open beside the page on wide screens, closed until needed on phones. */
  protected readonly menuOpen = linkedSignal(() => !this.narrow());

  protected closeOnPhone(): void {
    if (this.narrow()) {
      this.menuOpen.set(false);
    }
  }

  protected async signOut(): Promise<void> {
    try {
      await this.#auth.logout();
      await this.#router.navigate(['/login']);
    } catch (error) {
      this.#toast.error(error);
    }
  }
}
