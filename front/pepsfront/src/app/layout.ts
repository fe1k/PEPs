/**
 * @author María Paz MUÑOZ ESPEJO
 * @description Screen-size helpers shared by the shell and the routes.
 */
import { inject } from '@angular/core';
import { BreakpointObserver } from '@angular/cdk/layout';

/** Below this width the app uses its phone layout. */
export const MOBILE_QUERY = '(max-width: 767.98px)';

/** Start page: the home page on a phone, the dashboard everywhere else. */
export function startPage(): string {
  return inject(BreakpointObserver).isMatched(MOBILE_QUERY) ? 'home' : 'dashboard';
}
