# Redis Streams, MinIO, and Dual-Role Architecture

The backend compiles to a single `.war` image (`peps-backend:latest`) and runs as two containers using Spring profiles:

- `backend-web` (host port `8080`, profile `web`): REST API and dashboard traffic. Redis Stream listeners are disabled.
- `backend-audio` (host port `8081`, profile `audio-worker`): hosts `RedisAudioController` and the four background workers.

## Nginx Routing

In `nginx/conf.d/default.conf`:

- `/api/audio/download/status/` -> `backend_audio:8080` with `proxy_cache off` (avoids serving cached `200 READY` Base64 payloads for 60 min after Redis expires them at 60 s).
- `/api/audio/*` -> `backend_audio:8080`.
- `/api/*` -> `backend_web:8080`.

The `X-Cache-Status` header reports cache hits/misses on cached routes.

## Pipeline Overview

### Pipeline 1: Audio Upload (`POST /api/audio/upload?soundId={id}`)

1. `RedisAudioController` checks `cookieAuth` + `ROLE_ADMIN` or `ROLE_SOIGNEUR` (`X-API-KEY` is rejected with `401`, `ROLE_CHERCHEUR` with `403`), Base64-encodes the file (max 50 MB), and pushes a job to `upload-audio-stream`. Returns `202` with `jobId` and string `soundId`.
2. `RawAudioWorker` (group `audio-processors`) validates magic bytes (MP3, WAV, OGG `OggS`, M4A/MP4 `ftyp`), forwards to `storage-upload-stream`, and calls `XACK`.
3. `StorageWorker` (group `storage-handlers`) uploads the bytes to MinIO (`MINIO_BUCKET`, default `peps-sounds`), updates the sound record in PostgreSQL, and calls `XACK`.

> Note: upload validation and MinIO persistence are fire-and-forget. Failures are logged and still acknowledged (`XACK`); there is no upload status polling endpoint.

### Pipeline 2: Audio Retrieval for ESP32 (`POST /api/audio/download/{soundId}`)

1. `RedisAudioController` accepts `X-API-KEY` or `cookieAuth`, verifies the sound exists (`400` if invalid/missing), pushes to `retrieval-request-stream`, and returns `202` with `jobId`.
2. `StorageReadWorker` (group `storage-readers`) looks up the MinIO key in PostgreSQL, reads the object, forwards bytes to `device-delivery-stream`, and calls `XACK`.
3. `DevicePrepWorker` (group `device-formatters`) transcodes WAV inputs to **16 kHz, Mono, 16-bit signed PCM WAV** using `javax.sound.sampled`. MP3 and formats the JDK cannot convert are passed through unchanged (ESP32 decodes MP3 natively). The Base64 output is saved in Redis at `ready-audio:{jobId}` with a **60 s TTL**, then acknowledged (`XACK`).
4. Client polls `GET /api/audio/download/status/{jobId}` (`X-API-KEY` or `cookieAuth`):
    - `202` `{ "status": "PROCESSING", "jobId": "..." }` (also returned for unknown or expired job IDs)
    - `200` `{ "status": "READY", "jobId": "...", "audioBase64": "..." }`
    - `500` `{ "status": "ERROR", "detail": "..." }` on worker error (`ErrorDTO` on Redis failure)

Redis publish failures on `POST` endpoints return `409 Conflict`.

## Streams and Workers

| Stream Key | Consumer Group | Producer | Consumer |
| --- | --- | --- | --- |
| `upload-audio-stream` | `audio-processors` | `RedisAudioController` | `RawAudioWorker` |
| `storage-upload-stream` | `storage-handlers` | `RawAudioWorker` | `StorageWorker` |
| `retrieval-request-stream` | `storage-readers` | `RedisAudioController` | `StorageReadWorker` |
| `device-delivery-stream` | `device-formatters` | `StorageReadWorker` | `DevicePrepWorker` |

`RedisConfig` and `RedisWorkerConfig` use `StringRedisSerializer` across the pipeline so stream payloads remain plain text (including `soundName` for log traceability).

## Services & Environment Variables

| Container | Role |
| --- | --- |
| `peps-backend-audio` | `audio-worker` profile (`RedisAudioController` + 4 workers) |
| `peps-redis` | Redis 7 Streams backbone and 60 s result cache |
| `peps-minio` | S3-compatible storage (API `:9000`, Console `:9001`) |
| `peps-database` | PostgreSQL 15 (`peps.sound` stores metadata and MinIO key) |

Required `.env` variables (see `.env.example` for defaults):

```bash
MINIO_ENDPOINT=http://minio:9000
MINIO_ACCESS_KEY=<MINIO_ACCESS_KEY>
MINIO_SECRET_KEY=<MINIO_SECRET_KEY>
MINIO_BUCKET=peps-sounds

REDIS_HOST=peps-redis
REDIS_PORT=6379
REDIS_PASSWORD=<REDIS_PASSWORD>
```

MinIO Console runs at http://localhost:9001. The bucket is created automatically on startup.

## Verification
Check active Spring profile per replica:

```bash
docker exec peps-backend-audio env | grep JAVA_OPTS
docker exec peps-backend-web env | grep JAVA_OPTS
```

Quick end-to-end-test:

```bash
# 1. Start local stack
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d --build

# 2. Authenticate as ADMIN or SOIGNEUR
curl -c cookies.txt -X POST http://localhost/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"login":"admin","password":"<ADMIN_PASSWORD>"}'

# 3. Queue upload for an existing soundId
curl -b cookies.txt -X POST "http://localhost/api/audio/upload?soundId=1" \
  -F "file=@/path/to/audio.mp3"

# 4. Check DB row (and inspect bucket in http://localhost:9001)
docker exec peps-database psql -U <DB_USER> -d <DB_NAME> \
  -c "SELECT * FROM peps.sound WHERE sound_id = 1;"

# 5. Queue and poll ESP32 download (X-API-KEY or cookieAuth)
curl -X POST http://localhost/api/audio/download/1 \
  -H "X-API-KEY: <IOT_API_KEY>"

curl http://localhost/api/audio/download/status/<JOB_ID> \
  -H "X-API-KEY: <IOT_API_KEY>"
```
