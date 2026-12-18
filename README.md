# PEPs - Intelligent Module Monitoring System

**Version:** 2.0 (December 2026)

PEPs is a web-based monitoring and management system for Planète Sauvage environmental enrichment modules (Macaws, Saimiris, Dolphins). It provides role-based access control, real-time statistics, sensor/observation tracking, asynchronous audio management via Redis Streams and MinIO, and ESP32 IoT integration.

## Features

- **Multi-species Monitoring**: Dashboard KPIs, interactions, measurements/observations (`JSONB`), and module configuration isolated per species
- **Authentication & RBAC**: `HttpOnly` JWT cookies with 30-minute TTL and roles `ROLE_ADMIN`, `ROLE_SOIGNEUR`, and `ROLE_CHERCHEUR`
- **Async Audio Pipeline**: Upload, store, and prepare ESP32-ready audio via MinIO S3 storage and Redis Streams across dual Spring profiles (`web` and `audio-worker`)
- **IoT Integration**: ESP32 heartbeat, event ingestion, measurements, and audio polling authenticated via `X-API-KEY`
- **Audit & Archiving**: Admin audit trail and retention/archiving workflow for historical logs and interactions
- **Containerized Deployment**: Docker Compose setup behind Nginx for local development, Windows overrides, and VPS production

## Technology Stack

### Backend
- **Java**: 17
- **Frameworks**: Spring MVC 5.3, Spring Data JPA 2.7, EclipseLink 2.7, Spring Security 5.8
- **Server**: Apache Tomcat 9 (deployed as `ROOT.war` in Docker)
- **Database**: PostgreSQL 15
- **Messaging / Cache**: Redis 7 (Lettuce)
- **Object Storage**: MinIO 8.6 (S3-compatible)

### Frontend
- **Framework**: Angular 20.3, client-side rendered (static build served by Nginx)
- **UI Library**: Angular Material 20.2
- **Tooling**: TypeScript 5.9, Angular CLI 20.3, Karma / Jasmine

### Infrastructure
- **Containerization**: Docker & Docker Compose
- **Reverse Proxy**: Nginx (routing & audio cache rules)
- **Database Scripts**: PostgreSQL initialization scripts (`sql/`)

## Prerequisites

- **Docker Engine** 20.10+ and **Docker Compose** v2 *(recommended)*

For native local development without full containerization:
- **Java**: JDK 17+ (`JAVA_HOME` configured) and **Maven** 3.8+
- **Node.js** & **npm**
- **PostgreSQL** 15, **Redis** 7, and **MinIO** (or run Redis/MinIO via Docker)

## Installation & Setup

### Quick Start (Docker Compose - Recommended)

1. **Clone the repository**:
   ```bash
   git clone [https://github.com/ilyasbounoua/PEPs.git](https://github.com/ilyasbounoua/PEPs.git)
   cd PEPs
   ```

2. **Create and configure `.env`**:
   ```bash
   cp .env.example .env
   ```
   Fill in all 19 variables (never commit `.env`). Keep Docker service hostnames (`DB_HOST=database`, `REDIS_HOST=peps-redis`, `MINIO_ENDPOINT=http://minio:9000`) and generate strong secrets for `JWT_SECRET` (min 32 chars) and `IOT_API_KEY`:
   ```bash
   openssl rand -hex 32
   ```

3. **Start the stack**:
   ```bash
   # Linux / macOS
   docker compose up -d --build

   # Windows (overrides system env vars that shadow .env)
   docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d --build

   # VPS / Production (resource limits, log rotation, proxy hardening)
   docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
   ```

4. **Access the application**:
   - Web App (via Nginx): `http://localhost` (API base URL: `http://localhost/api`)
   - MinIO Console: `http://localhost:9001`
   - Admin login: `ADMIN_USERNAME` / `ADMIN_PASSWORD` from `.env` (managed automatically on startup by `AdminInitializer`). Seeded demo accounts (`admin`, `dauphin`, `aras`) are documented in [`sql/README.md`](sql/README.md).

### Manual / Native Setup

See [`docs/QUICKSTART.md`](docs/QUICKSTART.md) and [`docs/DEFINITIVE_GUIDE.md`](docs/DEFINITIVE_GUIDE.md) for full steps.

#### Database
```bash
psql -U postgres -d peps_db -f "sql/00_schema.sql"
psql -U postgres -d peps_db -f "sql/01_create_tables.sql"
psql -U postgres -d peps_db -f "sql/10_seed_data.sql"
# Optional archive test data (not idempotent):
psql -U postgres -d peps_db -f "sql/20_seed_archive_test.sql"
```

#### Backend
```bash
cd back/PEPs_back
mvn clean package
# Local embedded Tomcat (http://localhost:8080, context path /)
mvn tomcat7:run-war -DskipTests
```

#### Frontend
```bash
cd front/pepsfront
npm install
npm start  # http://localhost:4200 (proxies /api via proxy.conf.json)
```

To test on a phone connected to the same network, run `npx ng serve --host 0.0.0.0` and open `http://<computer-ip>:4200`. With the full Docker stack, open the Nginx address (`http://<computer-ip>`) instead, because the frontend container does not proxy `/api`.

## Usage

### Web Interface
- **Home (phones)**: Start page on small screens (below 768px), with module alerts, a card per species and shortcuts to the other pages
- **Dashboard**: Global statistics and active modules per species
- **Modules**: Monitor statuses and update config (volume, mode, assigned playlist)
- **Interactions**: Browse historical module interactions
- **Sounds**: Manage audio files and playlists backed by MinIO
- **Export**: Download interactions for a species and date range as CSV
- **Audit Logs**: Review the audit trail (`ROLE_ADMIN`)
- **Users & Account**: Manage user accounts, roles, and assigned species

### IoT Integration & API Reference
ESP32 clients authenticate with `X-API-KEY` on heartbeat, interactions, measurements, and async audio retrieval routes (see [`docs/IoT.md`](docs/IoT.md)).

For the complete REST contract, DTOs, enums, and authentication rules, refer to:
- [`docs/API_REFERENCE.md`](docs/API_REFERENCE.md)
- [`docs/openapi.yaml`](docs/openapi.yaml)

## Development

### Project Structure
```text
PEPs/
├── back/PEPs_back/          # Java 17 Spring MVC backend (see README.md)
├── front/pepsfront/         # Angular 20.3 frontend (see README.md)
├── nginx/                   # Reverse proxy & audio cache config
├── sql/                     # PostgreSQL schema & seed scripts (see README.md)
├── scripts/                 # Deployment scripts
├── docs/                    # API, deployment, IoT, Redis & security docs
├── docker-compose.yml       # Base Compose stack
├── docker-compose.dev.yml   # Windows env-override Compose file
├── docker-compose.prod.yml  # Production limits & hardening
└── .env.example             # Environment variable template
```

### Testing
```bash
# Backend unit/integration tests
cd back/PEPs_back
mvn test

# Backend tests + JaCoCo coverage report (target/site/jacoco/)
mvn verify

# Generate backend Javadoc (target/site/apidocs/)
mvn javadoc:javadoc

# Frontend unit tests (Karma + Jasmine + Chrome)
cd front/pepsfront
npm test

# Frontend unit tests, headless (CI or no desktop browser)
CI=true npx ng test --watch=false --browsers=ChromeHeadlessCI
```

### Code Quality
- **SonarCloud**: Configured in `back/PEPs_back/pom.xml`
- **JaCoCo**: Backend test coverage reporting
- **Prettier**: Frontend formatting (configured in `front/pepsfront/package.json`)

## Contributing

1. Fork the repository
2. Create a feature branch (`git checkout -b feature/amazing-feature`)
3. Commit your changes (`git commit -m 'Add amazing feature'`)
4. Push to the branch (`git push origin feature/amazing-feature`)
5. Open a Pull Request

Keep changes aligned with existing conventions, add tests for new features, update documentation under `docs/` as needed, and maintain Docker compatibility.

## Documentation

- [Quick Start Guide](docs/QUICKSTART.md)
- [Definitive Deployment Guide](docs/DEFINITIVE_GUIDE.md)
- [API Reference](docs/API_REFERENCE.md) & [OpenAPI 3.0 Spec](docs/openapi.yaml)
- [IoT Integration Guide](docs/IoT.md)
- [Redis Pipeline & Spring Profiles](docs/REDIS_PIPELINE_AND_PROFILES.md)
- [Security & Environment Configuration](docs/SECURITY_ENV.md)

## License

This project is licensed under the MIT License. See the [LICENSE](LICENSE) file for details.

## Authors

### Version 2.0 (2026)
- **Franco Valdebenito**
- **Maria Paz Muñoz**

### Version 1.x (Initial Team)
- **Ilyas BOUNOUA**
- **Santiago Alexander Rodriguez**
- **Haytam BEN**
- **Anas EL HOUDI**
- **Mohamadou DIA**
- **Clément VAZEILLE**

---

**Repository**: [ilyasbounoua/PEPs](https://github.com/ilyasbounoua/PEPs)