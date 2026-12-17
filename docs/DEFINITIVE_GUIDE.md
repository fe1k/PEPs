# PEPs - Definitive Deployment Guide

**Version:** 2.0 (Dec 2026) | Java 17 · Spring MVC · Tomcat 9 · Angular 20.3 · PostgreSQL 15 · Redis 7 · MinIO · Nginx

> Replaces legacy deployment guides (`DEPLOYMENT_GUIDE.md`, `DOCKER_DEPLOYMENT.md`, `VPS_STABILIZATION_REPORT.md`, and the old v1.1 `CHANGELOG.md`). For a fast Docker start, see [`QUICKSTART.md`](./QUICKSTART.md).

---

## Environment Configuration (`.env`)

Copy `.env.example` to `.env` in the repository root. Never commit `.env` (it is ignored by Git).

```ini
# Proxy
PROXY_PORT=80
PROXY_SSL_PORT=443

# PostgreSQL 15 ('database' in Docker, 'localhost' in native dev)
DB_HOST=database
DB_PORT=5432
DB_NAME=peps_db
DB_USER=<DB_USER>
DB_PASSWORD=<DB_PASSWORD>

# Bootstrap admin account (managed by AdminInitializer on startup)
ADMIN_USERNAME=admin
ADMIN_PASSWORD=<ADMIN_PASSWORD>

# Security secrets (generate with: openssl rand -hex 32)
JWT_SECRET=<MIN_32_CHAR_SECRET>
IOT_API_KEY=<STRONG_IOT_API_KEY>

# Redis 7 ('peps-redis' in Docker, 'localhost' in native dev)
REDIS_HOST=peps-redis
REDIS_PORT=6379
REDIS_PASSWORD=<REDIS_PASSWORD>

# MinIO ('http://minio:9000' in Docker, 'http://localhost:9000' in native dev)
MINIO_ENDPOINT=http://minio:9000
MINIO_ACCESS_KEY=<MINIO_ACCESS_KEY>
MINIO_SECRET_KEY=<MINIO_SECRET_KEY>
MINIO_BUCKET=peps-sounds

# Frontend
API_URL=http://localhost/api
```

For secret generation, rotation, and RBAC details, see [`SECURITY_ENV.md`](./SECURITY_ENV.md).

---

## Architecture & Compose Files

The backend builds once into `peps-backend:latest` and runs as two replicas controlled by `JAVA_OPTS`:

- `peps-backend-web` (`-Dspring.profiles.active=web`, host `:8080`): REST API and dashboard traffic. Stream listeners are disabled.
- `peps-backend-audio` (`-Dspring.profiles.active=audio-worker`, host `:8081`): `RedisAudioController` and the 4 Redis Stream workers.

| File | Purpose |
| --- | --- |
| `docker-compose.yml` | Base stack (`database`, `minio`, `redis`, `backend-web`, `backend-audio`, `frontend`, `proxy`) |
| `docker-compose.dev.yml` | Windows override forcing `DB_HOST=database`, `REDIS_HOST=peps-redis`, and `MINIO_ENDPOINT=http://minio:9000` |
| `docker-compose.prod.yml` | Production resource limits, `json-file` log rotation (`10m` x 3), `restart: always`, `nginx_cache` volume, and container hardening (`no-new-privileges`, `cap_drop: ALL` / `cap_add: NET_BIND_SERVICE` on `proxy`) |

Nginx routes `/api/audio/download/status/` to `backend-audio` with `proxy_cache off` (prevents serving stale `200 READY` payloads after Redis's 60 s TTL expires), `/api/audio/*` to `backend-audio`, and `/api/*` to `backend-web`. See [`REDIS_PIPELINE_AND_PROFILES.md`](./REDIS_PIPELINE_AND_PROFILES.md) for the full stream topology.

---

## Scenario A: Native Local Development (Windows)

Use this when debugging Java or Angular directly without rebuilding Docker images.

### Requirements

- Java 17+ (`JAVA_HOME` configured) and Maven 3.8+
- Node.js 18+ and npm
- PostgreSQL 15 running locally (initialized using the scripts in `./sql`)

### 1. Set Windows user environment variables (one-time)

Spring reads OS environment variables directly, not `.env`. Run in PowerShell and restart your terminal afterward:

```powershell
[Environment]::SetEnvironmentVariable('DB_HOST', 'localhost', 'User')
[Environment]::SetEnvironmentVariable('DB_PORT', '5432', 'User')
[Environment]::SetEnvironmentVariable('DB_NAME', 'peps_db', 'User')
[Environment]::SetEnvironmentVariable('DB_USER', '<DB_USER>', 'User')
[Environment]::SetEnvironmentVariable('DB_PASSWORD', '<DB_PASSWORD>', 'User')
[Environment]::SetEnvironmentVariable('REDIS_HOST', 'localhost', 'User')
[Environment]::SetEnvironmentVariable('REDIS_PORT', '6379', 'User')
[Environment]::SetEnvironmentVariable('REDIS_PASSWORD', '<REDIS_PASSWORD>', 'User')
[Environment]::SetEnvironmentVariable('MINIO_ENDPOINT', 'http://localhost:9000', 'User')
[Environment]::SetEnvironmentVariable('MINIO_ACCESS_KEY', '<MINIO_ACCESS_KEY>', 'User')
[Environment]::SetEnvironmentVariable('MINIO_SECRET_KEY', '<MINIO_SECRET_KEY>', 'User')
[Environment]::SetEnvironmentVariable('MINIO_BUCKET', 'peps-sounds', 'User')
[Environment]::SetEnvironmentVariable('ADMIN_USERNAME', 'admin', 'User')
[Environment]::SetEnvironmentVariable('ADMIN_PASSWORD', '<ADMIN_PASSWORD>', 'User')
[Environment]::SetEnvironmentVariable('JWT_SECRET', '<MIN_32_CHAR_SECRET>', 'User')
[Environment]::SetEnvironmentVariable('IOT_API_KEY', '<STRONG_IOT_API_KEY>', 'User')
```

### 2. Start Redis and MinIO

```powershell
docker compose up -d redis minio
```

### 3. Run the backend

```powershell
cd back/PEPs_back
mvn tomcat7:run-war -DskipTests
```

Note: Redis Stream workers only register when `-Dspring.profiles.active=audio-worker` is active. Without it, `/audio/*` worker endpoints will not consume queued jobs.

### 4. Run the frontend

```powershell
cd front/pepsfront
npm install && npm start
```

Open `http://localhost:4200`.

---

## Scenario B: Docker Compose on Windows

Docker Compose gives priority to Windows system/user environment variables over `.env`. If `DB_HOST=localhost` is set for native dev, it overrides `.env` inside containers. Always pass `docker-compose.dev.yml` on Windows:

```powershell
# Start / rebuild
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d --build

# Stop (keeps volumes)
docker compose -f docker-compose.yml -f docker-compose.dev.yml stop

# Stop and remove containers
docker compose -f docker-compose.yml -f docker-compose.dev.yml down

# Full reset (WARNING: destroys postgres_data, redis_data, minio_data)
docker compose -f docker-compose.yml -f docker-compose.dev.yml down -v
```

| Service | URL |
| --- | --- |
| Application (Nginx proxy) | `http://localhost` |
| Backend Web (`web`, direct) | `http://localhost:8080` |
| Backend Audio (`audio-worker`, direct) | `http://localhost:8081` |
| MinIO Console | `http://localhost:9001` |

---

## Scenario C: VPS / Production

### Requirements

- Docker Engine 20.10+ and Docker Compose v2
- Public firewall open on ports `80` and `443` only (keep `5432`, `6379`, `8080`, `8081`, `9000`, and `9001` closed to the public internet)
- TLS terminated at Nginx so `HttpOnly`, `SameSite=Strict` JWT cookies and `X-API-KEY` headers travel over HTTPS

### Initial deployment

```bash
git clone <repo-url> && cd PEPs
cp .env.example .env
nano .env   # Set strong unique secrets; keep DB_HOST=database, REDIS_HOST=peps-redis, MINIO_ENDPOINT=http://minio:9000

docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
docker ps --format "table {{.Names}}\t{{.Status}}"
```

### Updates

```bash
git pull
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
```

### Runtime & Stabilization Notes (VPS)

- **JDK base image:** Backend uses **Eclipse Temurin (OpenJDK 17)** to avoid a `NullPointerException` in `CgroupSubsystemFactory` observed on some VPS kernels.
- **Tomcat startup:** `-Dorg.apache.catalina.startup.TldConfig.jarsToSkip=*.jar` disables unnecessary TLD scanning for faster boot.
- **Redis serialization:** `RedisConfig` and `RedisWorkerConfig` enforce `StringRedisSerializer` (with the generic type erasure fix required by Spring Data Redis) so stream payloads stay plain text and avoid binary decoding/timeout errors.
- **Logging:** Standardized on SLF4J/Logback (replaced `System.out.println` and `printStackTrace`), rotated by Docker's `json-file` driver (`10m` max, 3 files).

---

## Admin Initialization

The admin account is **not** seeded in SQL. `AdminInitializer` runs on startup:

- If `ADMIN_USERNAME` does not exist -> creates it with `ADMIN_PASSWORD` (BCrypt-hashed).
- If it exists and `ADMIN_PASSWORD` changed in `.env` -> updates the hash automatically.
- If it exists and matches -> no change.

To rotate the admin password, update `ADMIN_PASSWORD` in `.env` and restart `backend-web` / `backend-audio`.

---

## Troubleshooting

| Symptom | Likely Cause | Fix |
| --- | --- | --- |
| Backend container `unhealthy` | DB or Redis not ready during startup | Check `docker logs peps-backend-web --tail 100`; restart once dependencies report `healthy` |
| `DB_HOST=localhost` inside container | Windows env var shadowing `.env` | Run with `-f docker-compose.dev.yml` |
| `404` on `/api/...` | Spring context failed to load, or missing `/api` prefix | Inspect `docker logs peps-backend-web` for JPA/startup errors; direct Tomcat `:8080`/`:8081` uses no `/api` prefix |
| `401 Unauthorized` | Expired JWT (30 min TTL), missing `withCredentials: true`, or invalid/missing `X-API-KEY` | Re-authenticate on web; verify `IOT_API_KEY` is passed into backend containers and matches `X-API-KEY` header |
| `403 Forbidden` | Role restriction or cross-species access | Check user role (`ROLE_ADMIN` / `ROLE_SOIGNEUR` / `ROLE_CHERCHEUR`) and assigned species |
| `Login incorrect` on fresh DB | `AdminInitializer` did not run because startup failed | Fix startup error in `peps-backend-web` logs first |
| Audio polling stuck at `202 PROCESSING` | Expired 60 s Redis TTL, worker stopped, or cached response | Check `peps-backend-audio` logs, confirm `JAVA_OPTS` includes `audio-worker`, and verify `proxy_cache off` on `/api/audio/download/status/` |
| Port `8080` already in use | Native `mvn tomcat7:run-war` still running | Stop the local Maven process before starting Docker |

Useful inspection commands:

```bash
docker logs peps-backend-web --tail 100
docker logs peps-backend-audio --tail 100
docker exec peps-backend-web env | grep -E "DB_HOST|JAVA_OPTS|JWT_SECRET|IOT_API_KEY"
docker exec peps-backend-audio env | grep -E "DB_HOST|JAVA_OPTS|JWT_SECRET|IOT_API_KEY"
```

---

## API & Integration Docs

- [`API_REFERENCE.md`](./API_REFERENCE.md) & [`openapi.yaml`](./openapi.yaml): Endpoint reference, payloads, and schemas
- [`IoT.md`](./IoT.md): ESP32 integration (`X-API-KEY` routes and examples)
- [`REDIS_PIPELINE_AND_PROFILES.md`](./REDIS_PIPELINE_AND_PROFILES.md): Async audio upload/download streams
- [`SECURITY_ENV.md`](./SECURITY_ENV.md): Security requirements and secret hygiene