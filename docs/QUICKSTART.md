# PEPs - Quick Start

Monitoring and enrichment management system for animal enclosures (Macaws, Saimiris, Dolphins), featuring role-based access, real-time stats, sensor ingestion, and asynchronous audio delivery for ESP32 modules.

**Stack:** Java 17 · Spring MVC · Tomcat 9 · Angular 20.3 · PostgreSQL 15 · Redis 7 · MinIO · Nginx

> For native Windows debugging, VPS deployment, production hardening, and troubleshooting, see [`DEFINITIVE_GUIDE.md`](./DEFINITIVE_GUIDE.md).

## Start with Docker Compose (Recommended)

### 1. Create `.env`

```bash
cp .env.example .env
```

Fill in all 19 variables in `.env` (never commit it). For Docker networking, keep the service hostnames:

- `DB_HOST=database`
- `REDIS_HOST=peps-redis`
- `MINIO_ENDPOINT=http://minio:9000`
- `API_URL=http://localhost/api`

Generate strong values for `JWT_SECRET` (at least 32 characters) and `IOT_API_KEY`:

```bash
openssl rand -hex 32
```

### 2. Start the stack

- **Linux / macOS:**
  ```bash
  docker compose up -d --build
  ```
- **Windows** (overrides system-level env vars that shadow `.env`):
  ```powershell
  docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d --build
  ```

PostgreSQL initializes automatically on an empty volume from the scripts mounted in `./sql` (`/docker-entrypoint-initdb.d`). MinIO creates `MINIO_BUCKET` (default `peps-sounds`) on backend startup. `AdminInitializer` creates or updates the admin user using `ADMIN_USERNAME` and `ADMIN_PASSWORD` from `.env`.

### 3. Access the services

| Service | URL |
| --- | --- |
| Web App (via Nginx) | `http://localhost` |
| API Base URL (via Nginx) | `http://localhost/api` |
| Backend Web (direct Tomcat, `web` profile) | `http://localhost:8080` |
| Backend Audio (direct Tomcat, `audio-worker` profile) | `http://localhost:8081` |
| Frontend container | `http://localhost:4200` |
| MinIO Console | `http://localhost:9001` |

Sign in at `http://localhost` using `ADMIN_USERNAME` and `ADMIN_PASSWORD` from your `.env`.

## Quick Validation

1. Verify containers are healthy: `docker ps --format "table {{.Names}}\t{{.Status}}"`
2. Check health endpoint: `curl http://localhost/api/health`
3. Log in via the UI (or `POST /api/auth/login` with cookie jar) - session JWT cookie expires after 30 minutes.
4. Create a sound entry, upload an audio file (`mp3`, `wav`, `ogg`, or `m4a`), confirm it appears in MinIO (`http://localhost:9001`), and play it back in the UI.
5. For ESP32 audio preparation (`X-API-KEY`), follow [`IoT.md`](./IoT.md) and [`REDIS_PIPELINE_AND_PROFILES.md`](./REDIS_PIPELINE_AND_PROFILES.md).

## Documentation Map

- [`DEFINITIVE_GUIDE.md`](./DEFINITIVE_GUIDE.md): Native dev, Docker Windows, VPS deployment and troubleshooting
- [`API_REFERENCE.md`](./API_REFERENCE.md) & [`openapi.yaml`](./openapi.yaml): Full REST contract, DTOs and enums
- [`SECURITY_ENV.md`](./SECURITY_ENV.md): JWT cookies, RBAC & species isolation, `X-API-KEY` and `.env` hygiene
- [`REDIS_PIPELINE_AND_PROFILES.md`](./REDIS_PIPELINE_AND_PROFILES.md): Dual-profile architecture, Redis Streams, MinIO, Nginx cache rules
- [`IoT.md`](./IoT.md): ESP32 integration, cURL tests and Arduino example