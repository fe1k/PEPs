# Security & Environment Configuration

Never commit `.env` files with real credentials. Copy `.env.example` to `.env`, populate local or production values, and verify with `git status` before committing.

## Application Security Model

### Session Authentication

- `POST /api/auth/login` verifies BCrypt credentials and issues an HS256-signed JWT stored in an `HttpOnly`, `SameSite=Strict` cookie named `jwt` (`Path=/`, `Max-Age=1800` - **30 minutes**).
- `POST /api/auth/logout` overwrites the cookie with `Max-Age=0`. It is public so expired sessions can still clear it.
- Signing secret is read from `JWT_SECRET` (minimum 32 characters / 256 bits for HS256).
- Angular requests must send `withCredentials: true`. In production, terminate TLS at Nginx so cookies only travel over HTTPS.

### Role-Based Access Control & Species Isolation

Roles enforced by `SecurityContextHelper` and controllers:

- `ROLE_ADMIN`: full access across all users, species, audit logs, and endpoints.
- `ROLE_SOIGNEUR`: read/write operations (modules config, playlists, sounds, audio uploads, interactions, measurements) scoped strictly to assigned species (`user_species`).
- `ROLE_CHERCHEUR`: read-only access scoped strictly to assigned species (no writes, no `POST /api/audio/upload`).
- `ROLE_SYSTEM`: machine-to-machine identity assigned by `JwtFilter` for valid `X-API-KEY` calls (global access on allowed IoT routes only).

Cross-species requests return `403 Forbidden` to prevent IDOR.

### IoT API Key Authentication

- `JwtFilter` reads `X-API-KEY` and compares it to `IOT_API_KEY` in constant time (`MessageDigest.isEqual`).
- Only `POST /api/modules/{id}/heartbeat`, `POST /api/interactions`, `POST /api/measurements`, `POST /api/audio/download/{soundId}`, and `GET /api/audio/download/status/{jobId}` accept `X-API-KEY`.
- All other routes require a valid JWT cookie. Public routes are limited to `GET /api/health`, `POST /api/auth/login`, `POST /api/auth/logout`, and `OPTIONS` preflight.

> **Dev-only fallbacks:** If `JWT_SECRET` or `IOT_API_KEY` are unset, `JwtUtil` and `JwtFilter` fall back to placeholder strings (`PEPs_DEV_SECRET_CHANGE_ME_IN_PROD_32chars!!` and `PEPs_DEV_IOT_API_KEY_CHANGE_ME`). **Always override both in production `.env`.**

## Environment Variables

Refer to `.env.example` for the exact template. Core groups used by Docker Compose and Spring:

| Group | Variables |
| --- | --- |
| Proxy & Frontend | `PROXY_PORT`, `PROXY_SSL_PORT`, `API_URL` |
| Database (PostgreSQL 15) | `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` |
| Bootstrap Admin | `ADMIN_USERNAME`, `ADMIN_PASSWORD` |
| Security Secrets | `JWT_SECRET`, `IOT_API_KEY` |
| Redis Streams | `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD` |
| MinIO Storage | `MINIO_ENDPOINT`, `MINIO_ACCESS_KEY`, `MINIO_SECRET_KEY`, `MINIO_BUCKET` |

*(Docker network hostnames inside Compose are `database`, `peps-redis`, and `http://minio:9000` — not `localhost`.)*

## Secret Generation & Rotation (VPS)

Generate strong independent secrets for production:

```bash
openssl rand -hex 32
```

Use distinct values for `JWT_SECRET`, `IOT_API_KEY`, `DB_PASSWORD`, `REDIS_PASSWORD`, `MINIO_SECRET_KEY` and `ADMIN_PASSWORD`. Never reuse development credentials on the VPS.

## Git Hygiene
```bash
cp .env.example .env
# Edit .env with local or production values
git status                      # Confirm .env does not appear
git ls-files | grep '\.env'     # Should only list committed *.example templates
git diff --cached | grep -iE 'password|secret|api_key'
```

If a `.env` file is accidentally committed:

1. Immediately rotate **all** exposed credentials in production.
2. Untrack the file:
   ```bash
   git rm --cached .env
   git commit -m "chore: stop tracking .env"
   ```
3. Rewrite history if needed (git filter-repo) and force-push only after coordinating with the team.

For deployment instructions, see 0 seconds; unknown or expired job IDs return 202 PROCESSING. For pipeline details, see [`QUCKSTART.md`](./QUICKSTART.md) and [`DEFINITIVE_GUIDE.md`](./DEFINITIVE_GUIDE.md).