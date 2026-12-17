# PEPs API Reference

Quick reference for the API documentation. For full request/response schemas and enums, see [`openapi.yaml`](./openapi.yaml).

## Base URLs

- Docker Compose (Nginx): `http://localhost/api`
- Local Tomcat (direct): `http://localhost:8080` (no `/api` prefix; `/audio/*` requires the `audio-worker` profile)

## Authentication

- **Web (`cookieAuth`)**: `POST /api/auth/login` sets an `HttpOnly`, `SameSite=Strict` cookie named `jwt` (TTL: 30 min). Frontend requests must use `withCredentials: true`.
- **IoT / External (`apiKeyAuth`)**: header `X-API-KEY: <IOT_API_KEY>` (mapped to `ROLE_SYSTEM`). Allowed only on:
    - `POST /api/modules/{id}/heartbeat`
    - `POST /api/interactions`
    - `POST /api/measurements`
    - `POST /api/audio/download/{soundId}`
    - `GET /api/audio/download/status/{jobId}`
- **Errors**: `401` from `JwtFilter` returns `{"error": "..."}`. Errors from Spring MVC controllers return `ErrorDTO` (`timestamp`, `status`, `error`, `message`, `path`). Unknown or non-positive IDs generally return `400`, not `404`.

## Endpoints

### System & Auth

| Method | Path | Auth / Roles | Success | Notes |
| --- | --- | --- | --- | --- |
| `GET` | `/api/health` | Public | `200` | Returns `{"status": "UP", "service": "PEPs_back"}` |
| `POST` | `/api/auth/login` | Public | `200` | Sets `jwt` cookie; returns `AuthResponseDTO` |
| `POST` | `/api/auth/logout` | Public | `200` | Clears `jwt` cookie (`Max-Age=0`) |
| `GET` | `/api/auth/me` | `cookieAuth` | `200` | Active session info |

### Users

All `/users` routes require `cookieAuth` + `ROLE_ADMIN`. Accounts use soft delete (`isActive: false`); there is no `DELETE` endpoint.

| Method | Path | Success | Notes |
| --- | --- | --- | --- |
| `GET` | `/api/users` | `200` | List all users |
| `POST` | `/api/users` | `201` | Create user |
| `GET` | `/api/users/{id}` | `200` | Get user by ID |
| `PUT` | `/api/users/{id}` | `200` | Update profile, role, `isActive`, or `speciesIds` |
| `PUT` | `/api/users/{id}/password` | `200` | Reset password (`minLength: 6`) |
| `PUT` | `/api/users/{id}/species` | `200` | Body: integer array, e.g. `[1, 3]` |

### Modules

| Method | Path | Auth / Roles | Success | Notes |
| --- | --- | --- | --- | --- |
| `GET` | `/api/modules?speciesId=` | `cookieAuth` | `200` | Scoped by supervised species |
| `GET` | `/api/modules/{id}` | `cookieAuth` | `200` | Scoped by supervised species |
| `PUT` | `/api/modules/{id}/config` | `ADMIN`, `SOIGNEUR` | `200` | Updates `volume` (0–100) and `currentMode` |
| `POST` | `/api/modules/{id}/heartbeat` | `X-API-KEY` or `cookieAuth` | `200` | Updates `lastSeenAt`; returns current config |

### Sounds

| Method | Path | Auth / Roles | Success | Notes |
| --- | --- | --- | --- | --- |
| `GET` | `/api/sounds?type=` | `cookieAuth` | `200` | Catalog list |
| `POST` | `/api/sounds` | `ADMIN`, `SOIGNEUR` | `202` | Multipart upload (`file`, max 50 MB); async MinIO via Redis |
| `GET` | `/api/sounds/{id}` | `cookieAuth` | `200` | Metadata only |
| `DELETE` | `/api/sounds/{id}` | `ADMIN`, `SOIGNEUR` | `204` | Deletes MinIO object and DB row |
| `GET` | `/api/sounds/{id}/file` | `cookieAuth` only | `200` | Raw binary stream (`audio/wav`, `mpeg`, `ogg`, `mp4`) |
| `POST` | `/api/sounds/{id}/prepare` | `ADMIN`, `SOIGNEUR` | `202` | Queues ESP32 transcoding (16 kHz Mono WAV) |

### Playlists

| Method | Path | Auth / Roles | Success | Notes |
| --- | --- | --- | --- | --- |
| `GET` | `/api/playlists` | `cookieAuth` | `200` | Returns empty `sounds` array; fetch by ID for tracks |
| `POST` | `/api/playlists` | `ADMIN`, `SOIGNEUR` | `201` | Create playlist (`SEQUENTIAL` or `RANDOM`) |
| `GET` | `/api/playlists/{id}` | `cookieAuth` | `200` | Includes ordered tracks |
| `POST` | `/api/playlists/{id}/sounds` | `ADMIN`, `SOIGNEUR` | `200` | Appends `{"soundId": ...}` |
| `PUT` | `/api/playlists/{playlistId}/modules/{moduleId}` | `ADMIN`, `SOIGNEUR` | `200` | Assigns playlist to module (species-scoped) |

### Interactions & Measurements

| Method | Path | Auth / Roles | Success | Notes |
| --- | --- | --- | --- | --- |
| `GET` | `/api/interactions?page=0&size=20` | `cookieAuth` | `200` | Paginated Spring `Page`, species-scoped |
| `POST` | `/api/interactions` | `X-API-KEY`, `ADMIN`, `SOIGNEUR` | `201` | Records event (`moduleId`, `interactionType`, optional `soundId`) |
| `GET` | `/api/interactions/species/{speciesId}` | `cookieAuth` | `200` | Species-scoped |
| `GET` | `/api/interactions/module/{moduleId}?start=&end=` | `cookieAuth` | `200` | ISO-8601 date-time range, species-scoped |
| `GET` | `/api/measurements?speciesId=` | `cookieAuth` | `200` | `speciesId` required, species-scoped |
| `POST` | `/api/measurements` | `X-API-KEY`, `ADMIN`, `SOIGNEUR` | `201` | `dataSource` defaults to `MANUAL` (JWT) or `IOT_MODULE` (API key); `speciesId` optional if `moduleId` is set |
| `GET` | `/api/measurements/species/{speciesId}` | `cookieAuth` | `200` | Path alias of `GET /api/measurements` |

### Exports, Analytics & Audit

| Method | Path | Auth / Roles | Success | Notes |
| --- | --- | --- | --- | --- |
| `GET` | `/api/exports/csv?speciesId=&start=&end=` | `cookieAuth` | `200` | UTF-8 CSV attachment, species-scoped |
| `GET` | `/api/dashboard?speciesId=&startDate=&endDate=` | `cookieAuth` | `200` | KPI totals, species-scoped |
| `GET` | `/api/daily-stats?speciesId=&startDate=&endDate=` | `cookieAuth` | `200` | Hourly (`8h`–`20h`) or daily buckets |
| `GET` | `/api/audit-logs?userId=` | `ADMIN` | `200` | Optional `userId` filter |

### Audio Worker (`audio-worker` profile)

Served only by `backend-audio`. Redis publish errors return `409`.

| Method | Path | Auth / Roles | Success | Notes |
| --- | --- | --- | --- | --- |
| `POST` | `/api/audio/upload?soundId=` | `cookieAuth` (`ADMIN`, `SOIGNEUR`) | `202` | Multipart `file` (max 50 MB); returns `jobId` and string `soundId` |
| `POST` | `/api/audio/download/{soundId}` | `X-API-KEY` or `cookieAuth` | `202` | Queues ESP32 prep job; returns `jobId` |
| `GET` | `/api/audio/download/status/{jobId}` | `X-API-KEY` or `cookieAuth` | `200` / `202` | `200 READY` (Base64), `202 PROCESSING` (also for unknown/expired IDs), `500 ERROR` |

## Common HTTP Status Codes

| Code | Meaning |
| --- | --- |
| `200` / `201` / `204` | OK / Created / Deleted |
| `202` | Async job queued or still processing |
| `400` | Invalid payload, missing required part/param, or unknown ID |
| `401` | Missing, expired, or invalid JWT cookie / `X-API-KEY` |
| `403` | Insufficient role or unauthorized species |
| `409` | MinIO or Redis state error |
| `413` | Uploaded audio exceeds 50 MB |

## Quick Examples

```bash
# Login and save JWT cookie
curl -c cookies.txt -X POST http://localhost/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"login":"admin","password":"<PASSWORD>"}'

# Upload audio to catalog (authenticated session)
curl -b cookies.txt -X POST http://localhost/api/sounds \
  -F "file=@greeting.wav" \
  -F "name=Macaw Greeting" \
  -F "soundType=AMBIENT"

# ESP32 heartbeat + measurement ingestion (X-API-KEY)
curl -X POST http://localhost/api/modules/1/heartbeat \
  -H "X-API-KEY: <IOT_API_KEY>"

curl -X POST http://localhost/api/measurements \
  -H "X-API-KEY: <IOT_API_KEY>" \
  -H "Content-Type: application/json" \
  -d '{"moduleId":1,"measurementType":"WATER_TEMP","numericValue":21.5}'

# Queue and poll ESP32 audio preparation
curl -X POST http://localhost/api/audio/download/10 \
  -H "X-API-KEY: <IOT_API_KEY>"

curl http://localhost/api/audio/download/status/<JOB_ID> \
  -H "X-API-KEY: <IOT_API_KEY>"