# IoT Integration Guide (ESP32 & External Systems)

Integration reference for ESP32 modules (Macaws, Saimiris, Dolphins) and external ingestion clients. For full schemas and enums, see [`openapi.yaml`](./openapi.yaml) and [`API_REFERENCE.md`](./API_REFERENCE.md).

## Authentication (`X-API-KEY`)

All IoT endpoints require the `X-API-KEY` header, validated in constant time by `JwtFilter` against `IOT_API_KEY` (mapped to `ROLE_SYSTEM`). Unauthenticated requests are rejected with `401`.

Allowed routes for `X-API-KEY`:

| Method | Path | Purpose |
| --- | --- | --- |
| `POST` | `/api/modules/{id}/heartbeat` | Update `lastSeenAt` and fetch current module config |
| `POST` | `/api/interactions` | Record an enrichment interaction event |
| `POST` | `/api/measurements` | Ingest a sensor or external measurement (supports JSONB `jsonData`) |
| `POST` | `/api/audio/download/{soundId}` | Queue ESP32 audio preparation (`202` + `jobId`) |
| `GET` | `/api/audio/download/status/{jobId}` | Poll prepared audio (`202 PROCESSING`, `200 READY` Base64, `500 ERROR`) |

> `GET /api/sounds/{id}/file` is web-only (`cookieAuth`) and rejects `X-API-KEY` with `401`. ESP32 clients must use `/api/audio/download/*`.

## Base URLs

- **Docker Compose (Nginx proxy):** `http://<HOST_IP>/api` (ESP32 cannot reach `localhost`; use the host LAN IP or VPS address).
- **Direct Tomcat (no proxy):** `http://<HOST_IP>:8080` without the `/api` prefix (`/audio/*` is only active on the `audio-worker` instance on port `8081`).

## cURL Tests

Set `IOT_API_KEY` before running:

```bash
# 1. Heartbeat (returns current IoTModuleDTO for config sync)
curl -X POST http://localhost/api/modules/1/heartbeat \
  -H "X-API-KEY: <IOT_API_KEY>"

# 2. Record an interaction (soundId is optional/nullable)
curl -X POST http://localhost/api/interactions \
  -H "X-API-KEY: <IOT_API_KEY>" \
  -H "Content-Type: application/json" \
  -d '{
    "moduleId": 1,
    "soundId": 10,
    "interactionType": "SENSOR_TRIGGER"
  }'

# 3. Ingest a measurement
# speciesId is optional when moduleId is provided (inferred from the module).
# dataSource defaults to IOT_MODULE for X-API-KEY callers (valid: MANUAL, EXTERNAL_API, IOT_MODULE).
# jsonData must be a serialized JSON string.
curl -X POST http://localhost/api/measurements \
  -H "X-API-KEY: <IOT_API_KEY>" \
  -H "Content-Type: application/json" \
  -d '{
    "moduleId": 1,
    "measurementType": "WATER_TEMP",
    "numericValue": 21.5,
    "jsonData": "{\"unit\":\"C\",\"sensor\":\"DS18B20\"}"
  }'

# 4. Queue and poll ESP32 audio preparation (16 kHz Mono WAV or MP3 passthrough)
curl -X POST http://localhost/api/audio/download/10 \
  -H "X-API-KEY: <IOT_API_KEY>"

curl http://localhost/api/audio/download/status/<JOB_ID> \
  -H "X-API-KEY: <IOT_API_KEY>"
```

Prepared audio is stored in Redis for 60 seconds; unknown or expired job IDs return 202 PROCESSING. For pipeline details, see [`REDIS_PIPELINE_AND_PROFILES.md`](./REDIS_PIPELINE_AND_PROFILES.md).

## ESP32 Example (Arduino C++)

```C++
#include <WiFi.h>
#include <HTTPClient.h>

const char* SSID = "YOUR_SSID";
const char* PASSWORD = "YOUR_WIFI_PASSWORD";

// Use the host LAN IP or VPS URL (not localhost).
// For HTTPS with a self-signed cert in dev, switch to WiFiClientSecure + setInsecure().
const char* BASE_URL = "[http://192.168.1.50/api](http://192.168.1.50/api)";
const char* API_KEY = "YOUR_IOT_API_KEY";
const int MODULE_ID = 1;

int postJson(const String& path, const String& payload) {
  HTTPClient http;
  String url = String(BASE_URL) + path;
  if (!http.begin(url)) return -1;

  http.addHeader("Content-Type", "application/json");
  http.addHeader("X-API-KEY", API_KEY);

  int code = http.POST(payload);
  if (code > 0) {
    Serial.printf("POST %s -> %d: %s\n", path.c_str(), code, http.getString().c_str());
  } else {
    Serial.printf("POST %s failed: %s\n", path.c_str(), http.errorToString(code).c_str());
  }
  http.end();
  return code;
}

void setup() {
  Serial.begin(115200);
  WiFi.begin(SSID, PASSWORD);
  while (WiFi.status() != WL_CONNECTED) {
    delay(500);
    Serial.print(".");
  }
  Serial.println("\nWiFi connected.");
}

void loop() {
  if (WiFi.status() == WL_CONNECTED) {
    // Heartbeat returns current volume, currentMode, and assigned playlistId
    postJson("/modules/" + String(MODULE_ID) + "/heartbeat", "");

    // Example interaction event
    String interaction = "{\"moduleId\":" + String(MODULE_ID) +
                         ",\"soundId\":10,\"interactionType\":\"SENSOR_TRIGGER\"}";
    postJson("/interactions", interaction);

    // Example measurement
    String measurement = "{\"moduleId\":" + String(MODULE_ID) +
                         ",\"measurementType\":\"WATER_TEMP\",\"numericValue\":21.5}";
    postJson("/measurements", measurement);
  }
  delay(60000);
}
```

## Troubleshooting

- 401 Unauthorized: Missing, wrong, or mismatched X-API-KEY, or calling a JWT-only route such as GET /api/sounds/{id}/file. JwtFilter returns {"error": "..."}. 


- 400 Bad Request: Unknown/non-positive moduleId or soundId, invalid JSON, or jsonData sent as a raw object instead of a string. Controller errors return ErrorDTO (timestamp, status, error, message, path).


- 404 Not Found: Missing /api prefix when going through Nginx, or /audio/* called directly against backend-web (:8080) instead of backend-audio (:8081).


- 409 Conflict: Redis publish failure when queueing /api/audio/download/{soundId}.