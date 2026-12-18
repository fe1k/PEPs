# PEPs Backend (`PEPs_back`)

REST API and asynchronous audio processing backend for Planète Sauvage environmental enrichment modules.

**Stack:** Java 17 · Spring MVC 5.3 · Spring Data JPA 2.7 · EclipseLink 2.7 · Spring Security 5.8 · PostgreSQL 15 · Redis 7 (Lettuce) · MinIO 8.6 · Tomcat 9

For API contracts and endpoints, see [`../../docs/API_REFERENCE.md`](../../docs/API_REFERENCE.md) and [`../../docs/openapi.yaml`](../../docs/openapi.yaml).

## Project Structure

```text
back/PEPs_back/
├── pom.xml
├── Dockerfile
├── healthcheck.sh
└── src/
    ├── main/
    │   ├── java/peps/peps_back/
    │   │   ├── config/         # Spring, JPA, Redis, MinIO, AdminInitializer
    │   │   ├── controllers/    # REST controllers (web + RedisAudioController)
    │   │   ├── domain/         # JPA entities mapped to schema "peps"
    │   │   ├── dto/            # Request/Response DTOs
    │   │   ├── repositories/   # Spring Data JPA repositories
    │   │   ├── security/       # JwtFilter, JwtUtil, SecurityContextHelper
    │   │   ├── services/       # Business logic & storage services
    │   │   └── workers/        # Redis Stream workers (audio-worker profile)
    │   ├── resources/META-INF/persistence.xml
    │   └── webapp/             # WEB-INF / META-INF
    └── test/                   # JUnit 5 + Mockito + H2 tests
```

`persistence.xml` uses persistence unit `peps.peps_back.0PU` with `eclipselink.default-schema=peps`, `ddl-generation=none`, and shared/query caches disabled so SQL changes reflect immediately.

## Spring Profiles

The same WAR (`target/PEPs_back-0.1.war`, deployed as `ROOT.war` in Docker) runs under two profiles via `JAVA_OPTS`:

- `web`: serves REST API and dashboard endpoints; Redis Stream listeners are disabled.
- `audio-worker`: enables `RedisAudioController` (`/audio/*`) and the 4 background workers (`RawAudioWorker`, `StorageWorker`, `StorageReadWorker`, `DevicePrepWorker`).

See [`../../docs/REDIS_PIPELINE_AND_PROFILES.md`](../../docs/REDIS_PIPELINE_AND_PROFILES.md) for the stream pipeline.

## Environment Variables

Required OS/container variables (see root `.env.example` and [`../../docs/SECURITY_ENV.md`](../../docs/SECURITY_ENV.md)):

- **Database:** `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`
- **Bootstrap Admin:** `ADMIN_USERNAME`, `ADMIN_PASSWORD`
- **Security:** `JWT_SECRET` (min 32 chars), `IOT_API_KEY`
- **Redis:** `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD`
- **MinIO:** `MINIO_ENDPOINT`, `MINIO_ACCESS_KEY`, `MINIO_SECRET_KEY`, `MINIO_BUCKET`

## Maven Commands

```bash
# Run unit/integration tests and package WAR
mvn clean test package

# Run tests and generate JaCoCo coverage report (target/site/jacoco/)
mvn verify

# Generate Javadoc HTML (target/site/apidocs/)
mvn javadoc:javadoc

# Run locally on embedded Tomcat (port 8080, context path /)
mvn tomcat7:run-war -DskipTests
```

## Docker Build

`Dockerfile` uses a multi-stage build:

1. `maven:3.9-eclipse-temurin-17-alpine` compiles `PEPs_back-0.1.war`.
2. `tomcat:9.0-jre17-temurin` deploys it as `/usr/local/tomcat/webapps/ROOT.war` under non-root user `tomcat-user` on port `8080` (with TLD/JAR scanning disabled for faster startup and Temurin base image to avoid Cgroup v2 NPEs).