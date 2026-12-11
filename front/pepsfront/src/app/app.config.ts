/**
 * @author BOUNOUA Ilyas and VAZEILLE Clément, Santiago Alexander RODRIGUEZ TRIANA
 * @description Main application configuration.
 * - provideRouter with withComponentInputBinding: allows route params (:id) to be
 *   bound directly as @Input() on components (used by ModuleDetail).
 * - withRouterConfig paramsInheritanceStrategy: child routes inherit parent params.
 * - sessionExpiredInterceptor: sends the user back to /login when the backend answers 401.
 */
import { ApplicationConfig, provideBrowserGlobalErrorListeners, provideZonelessChangeDetection } from '@angular/core';
import { TitleStrategy, provideRouter, withComponentInputBinding, withRouterConfig } from '@angular/router';
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';

import { routes } from './app.routes';
import { sessionExpiredInterceptor } from './interceptors/session-expired.interceptor';
import { PageTitleStrategy } from './page-title.strategy';
import { MatPaginatorIntl } from '@angular/material/paginator';
import { FrenchPaginatorIntl } from './paginator-intl';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideZonelessChangeDetection(),
    provideRouter(
      routes,
      withComponentInputBinding(),
      withRouterConfig({ paramsInheritanceStrategy: 'always' })
    ),
    provideHttpClient(withFetch(), withInterceptors([sessionExpiredInterceptor])),
    { provide: TitleStrategy, useClass: PageTitleStrategy },
    { provide: MatPaginatorIntl, useClass: FrenchPaginatorIntl },
  ],
};
