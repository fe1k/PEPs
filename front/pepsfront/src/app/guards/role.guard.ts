/**
 * @author Santiago Alexander RODRIGUEZ TRIANA
 * @description Parametric role guard. Restricts a route to a specific set of roles.
 * Roles: ROLE_ADMIN, ROLE_SOIGNEUR, ROLE_CHERCHEUR.
 *
 * Usage in routes:
 *   canActivate: [authGuard, roleGuard(['ROLE_ADMIN', 'ROLE_SOIGNEUR'])]
 */
import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { toObservable } from '@angular/core/rxjs-interop';
import { filter, firstValueFrom } from 'rxjs';
import { AuthService } from '../services/auth';

export const roleGuard = (allowedRoles: string[]): CanActivateFn => {
    return async () => {
        const authService = inject(AuthService);
        const router = inject(Router);

        // Wait for the session check against the backend, like authGuard and adminGuard
        if (!authService.isInitialized()) {
            await firstValueFrom(
                toObservable(authService.isInitialized).pipe(filter(init => init === true))
            );
        }

        const currentRole = authService.currentRole();

        if (allowedRoles.includes(currentRole)) {
            return true;
        }

        return router.createUrlTree(['/dashboard']);
    };
};
