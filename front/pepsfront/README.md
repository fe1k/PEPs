# PEPs Frontend (`pepsfront`)

Angular web application for monitoring and managing Planète Sauvage environmental enrichment modules, audio catalogs, interactions, users, and audit logs.

**Stack:** Angular 20.3 · Angular Material 20.2 · Angular SSR (`@angular/ssr` + Express 5) · TypeScript 5.9 · Karma / Jasmine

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
        ├── app.routes.ts / app.routes.server.ts
        ├── app.config.ts / app.config.server.ts
        ├── components/         # account, archive, audit-logs, dashboard,
        │                       # interactions, login, modules, sounds, users
        ├── guards/             # admin.guard.ts, auth.guard.ts, role.guard.ts
        ├── models/             # interfaces.ts
        └── services/           # api.ts, audio.ts, auth.ts (+ *.spec.ts)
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
- **Docker / Production:** Nginx reverse-proxies `/api/*` to the backend containers.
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

# Serve SSR build
npm run serve:ssr:pepsfront
```
