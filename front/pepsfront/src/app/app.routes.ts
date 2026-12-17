/**
 * @author BOUNOUA Ilyas and VAZEILLE Clément, Santiago Alexander RODRIGUEZ TRIANA
 * @description Main application routes.
 *
 * Route access levels:
 * - Public:     /login
 * - Start page: /home on phones, /dashboard otherwise (see layout.ts)
 * - Protected:  all other routes (authGuard)
 * - Admin only: /users, /audit-logs (authGuard + adminGuard)
 *
 * Data scoping by supervised species is enforced by the backend, not at the route
 * level — all authenticated non-admin users see the same routes. Write actions are
 * hidden in the UI for ROLE_CHERCHEUR (read-only) and rejected by the backend.
 */
import { Routes } from '@angular/router';
import { authGuard } from './guards/auth.guard';
import { adminGuard } from './guards/admin.guard';
import { startPage } from './layout';

export const routes: Routes = [
    // Public
    {
        path: 'login',
        title: 'Connexion',
        loadComponent: () => import('./components/login/login').then(m => m.Login),
    },

    // Protected — authenticated users (any role)
    {
        path: 'home',
        title: 'Accueil',
        canActivate: [authGuard],
        loadComponent: () => import('./components/home/home').then(m => m.Home),
    },
    {
        path: 'dashboard',
        title: 'Tableau de bord',
        canActivate: [authGuard],
        loadComponent: () => import('./components/dashboard/dashboard').then(m => m.Dashboard),
    },
    {
        path: 'interactions',
        title: 'Interactions',
        canActivate: [authGuard],
        loadComponent: () => import('./components/interactions/interactions').then(m => m.Interactions),
    },
    {
        path: 'modules',
        title: 'Modules',
        canActivate: [authGuard],
        loadComponent: () => import('./components/modules/modules-list/modules-list').then(m => m.ModulesList),
    },
    {
        path: 'modules/:id',
        title: 'Configuration du module',
        canActivate: [authGuard],
        loadComponent: () => import('./components/modules/module-detail/module-detail').then(m => m.ModuleDetail),
    },
    {
        path: 'sounds',
        title: 'Sons',
        canActivate: [authGuard],
        loadComponent: () => import('./components/sounds/sounds').then(m => m.Sounds),
    },
    {
        path: 'exports',
        title: 'Export',
        canActivate: [authGuard],
        loadComponent: () => import('./components/exports/exports').then(m => m.Exports),
    },
    {
        path: 'account',
        title: 'Mon compte',
        canActivate: [authGuard],
        loadComponent: () => import('./components/account/account').then(m => m.Account),
    },

    // Admin only
    {
        path: 'users',
        title: 'Utilisateurs',
        canActivate: [authGuard, adminGuard],
        loadComponent: () => import('./components/users/users').then(m => m.Users),
    },
    {
        path: 'audit-logs',
        title: 'Journal d\'audit',
        canActivate: [authGuard, adminGuard],
        loadComponent: () => import('./components/audit-logs/audit-logs').then(m => m.AuditLogsComponent),
    },

    // Redirects
    // Start page: /home on a phone, /dashboard on larger screens.
    { path: '', redirectTo: startPage, pathMatch: 'full' },
    { path: '**', redirectTo: 'dashboard' },
];
