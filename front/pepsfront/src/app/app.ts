/**
 * @author BOUNOUA Ilyas, VAZEILLE Clément, Santiago Alexander RODRIGUEZ TRIANA, María Paz MUÑOZ ESPEJO
 * @description Root application component.
 *
 * Shell layout: sidenav + toolbar + router-outlet.
 * Auth state is managed by AuthService (sessionStorage-persisted).
 *
 * Visibility rules:
 * - The sidenav and toolbar are only shown when authenticated.
 * - /users and /audit-logs menu items are only shown to admins.
 * - Route guards enforce the same rules at the URL level.
 *
 * Layout:
 * - Desktop: the sidenav sits beside the content and can be collapsed.
 * - Small screens (< 768px): the sidenav opens over the content and closes after navigation.
 * - The toolbar shows the title of the current route (route `title`).
 * - Phones also get an "Accueil" menu item (components/home), which is their start page.
 */
import { Component, computed, signal, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { RouterOutlet, RouterLink, RouterLinkActive, Router, NavigationEnd, ActivatedRouteSnapshot } from '@angular/router';
import { BreakpointObserver } from '@angular/cdk/layout';
import { filter, map } from 'rxjs';
import { MatSidenavModule } from '@angular/material/sidenav';
import { MatListModule } from '@angular/material/list';
import { MatToolbarModule } from '@angular/material/toolbar';
import { MatIconModule } from '@angular/material/icon';
import { MatButtonModule } from '@angular/material/button';
import { MatTooltipModule } from '@angular/material/tooltip';
import { AuthService } from './services/auth';
import { MOBILE_QUERY } from './layout';

interface NavItem {
  path: string;
  label: string;
  icon: string;
}

const HOME_ITEM: NavItem = { path: '/home', label: 'Accueil', icon: 'home' };

const MAIN_ITEMS: NavItem[] = [
  { path: '/dashboard', label: 'Tableau de bord', icon: 'dashboard' },
  { path: '/interactions', label: 'Interactions', icon: 'history' },
  { path: '/modules', label: 'Modules', icon: 'developer_board' },
  { path: '/sounds', label: 'Sons', icon: 'music_note' },
  { path: '/exports', label: 'Export', icon: 'download' },
];

const ADMIN_ITEMS: NavItem[] = [
  { path: '/users', label: 'Utilisateurs', icon: 'people' },
  { path: '/audit-logs', label: "Journal d'audit", icon: 'fact_check' },
];

const ACCOUNT_ITEM: NavItem = { path: '/account', label: 'Mon compte', icon: 'account_circle' };

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [
    RouterOutlet,
    RouterLink,
    RouterLinkActive,
    MatSidenavModule,
    MatListModule,
    MatToolbarModule,
    MatIconModule,
    MatButtonModule,
    MatTooltipModule,
  ],
  templateUrl: './app.html',
  styleUrls: ['./app.css'],
})
export class App {
  private authService = inject(AuthService);
  private router = inject(Router);

  /** On a phone the menu starts with the home page. */
  mainItems = computed(() => (this.isMobile() ? [HOME_ITEM, ...MAIN_ITEMS] : MAIN_ITEMS));
  readonly adminItems = ADMIN_ITEMS;
  readonly accountItem = ACCOUNT_ITEM;

  private readonly navigationEnd$ = this.router.events.pipe(
    filter((event): event is NavigationEnd => event instanceof NavigationEnd),
  );

  /** Current URL, used to hide the shell on the login page. */
  currentUrl = toSignal(this.navigationEnd$.pipe(map(event => event.urlAfterRedirects)), { initialValue: '' });

  /** Title of the deepest active route, shown in the toolbar. */
  pageTitle = toSignal(
    this.navigationEnd$.pipe(map(() => this.deepestTitle(this.router.routerState.snapshot.root))),
    { initialValue: '' },
  );

  /** True below 768px: the sidenav then opens over the content. */
  isMobile = toSignal(
    inject(BreakpointObserver).observe(MOBILE_QUERY).pipe(map(state => state.matches)),
    { initialValue: false },
  );

  /** True once the session has been checked against the backend (prevents a login flash on refresh). */
  isInitialized = computed(() => this.authService.isInitialized());

  /** True when a valid session exists. Controls sidenav/toolbar visibility. */
  isLoggedIn = computed(() => this.authService.isAuthenticated());

  /** The shell is shown only to a logged-in user who is not on the login page. */
  showShell = computed(() => this.isLoggedIn() && !this.currentUrl().startsWith('/login'));

  /** True if the current user has the 'admin' role. Controls admin-only menu items. */
  isAdmin = computed(() => this.authService.isAdmin());

  /** Login of the connected user, shown in the toolbar. */
  currentLogin = computed(() => this.authService.currentLogin());

  private desktopOpen = signal(true);
  private mobileOpen = signal(false);

  isSidenavOpen = computed(() => (this.isMobile() ? this.mobileOpen() : this.desktopOpen()));

  constructor() {
    // On small screens the menu covers the page: close it once the user has picked a page.
    this.navigationEnd$.subscribe(() => this.mobileOpen.set(false));
  }

  toggleSidenav() {
    const open = this.isMobile() ? this.mobileOpen : this.desktopOpen;
    open.update(value => !value);
  }

  /** Keeps the state in sync when the sidenav is closed by its backdrop or the Escape key. */
  onSidenavClosed() {
    if (this.isMobile()) {
      this.mobileOpen.set(false);
    }
  }

  /** Logs the user out, clears the session, and navigates to /login. */
  logout() {
    this.authService.logout();
    this.router.navigate(['/login']);
  }

  private deepestTitle(snapshot: ActivatedRouteSnapshot): string {
    let route = snapshot;
    while (route.firstChild) {
      route = route.firstChild;
    }
    return route.title ?? '';
  }
}
