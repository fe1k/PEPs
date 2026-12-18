# PEPs Frontend (`pepsfront`)

Angular web application for monitoring and managing Planète Sauvage environmental enrichment modules, audio catalogs, interactions, users, and audit logs.

**Stack:** Angular 20.3, Angular Material 20.2, TypeScript 5.9, Karma / Jasmine

## Project Structure

```text
front/pepsfront/
├── angular.json
├── package.json
├── proxy.conf.json
└── src/
    ├── environments/
    │   ├── environment.ts
    │   └── environment.development.ts
    └── app/
        ├── app.ts / app.html   # shell: sidenav, toolbar, router outlet
        ├── app.routes.ts       # routes, titles and guards
        ├── app.config.ts       # providers (router, HTTP + interceptor, title strategy)
        ├── layout.ts           # phone breakpoint and start page (/home or /dashboard)
        ├── page-title.strategy.ts
        ├── paginator-intl.ts   # French labels for mat-paginator
        ├── components/         # account, audit-logs, dashboard, exports, home,
        │                       # interactions, login, modules, sounds, users,
        │                       # shared/page-state (loading / empty / error)
        ├── guards/             # admin.guard.ts, auth.guard.ts, role.guard.ts
        ├── interceptors/       # session-expired.interceptor.ts (redirects to /login on 401)
        ├── models/             # interfaces.ts
        ├── services/           # api.ts, audio.ts, auth.ts (+ *.spec.ts)
        └── testing/            # test helpers (auth mock)
```

## Environment & Auth Configuration

Both `src/environments/environment.ts` and `src/environments/environment.development.ts` point to:

```ts
export const environment = {
  production: false,
  apiUrl: '/api'
};
```

- **Local dev:** `ng serve` uses `proxy.conf.json` to forward `/api` requests to the backend.
- **Docker / Production:** the app is a client-side build (`dist/pepsfront/browser`) served as static files by Nginx, which also reverse-proxies `/api/*` to the backend containers.
- **Phones:** below 768px the menu opens over the page and the app starts on `/home`. On bigger screens it starts on `/dashboard`.
- **JWT Cookie Auth (ENF08):** authentication uses an `HttpOnly`, `SameSite=Strict` cookie named `jwt` (30-minute TTL). All authenticated `HttpClient` calls must include `withCredentials: true`.

For API endpoints and roles, see [`../../docs/API_REFERENCE.md`](../../docs/API_REFERENCE.md) and [`../../docs/openapi.yaml`](../../docs/openapi.yaml).

## Commands

```bash
# Install dependencies
npm install

# Start dev server (http://localhost:4200 with proxy.conf.json)
npm start

# Production build (outputs to dist/)
npm run build

# Watch build in development mode
npm run watch

# Run unit tests (Karma + Chrome)
npm test

# Run unit tests once, headless (CI or no desktop browser)
CI=true npx ng test --watch=false --browsers=ChromeHeadlessCI
```
