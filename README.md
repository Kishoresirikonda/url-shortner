# URL Shortener

Stack: Java 21 + Spring Boot 3.3, Redis, Neon (Postgres), React (Vite + JavaScript).

## Phases

| Phase | Scope | Status |
|---|---|---|
| 1 | Core backend on Neon Postgres: schema, create link (generated code or custom alias, optional expiry), link details, 302 redirect, validation, error handling, unit tests | Done |
| 2 | Redis: cache-aside redirects, TTL tied to expiry, negative caching, cache warming/eviction, Docker Compose, click counters in Redis flushed to Postgres by a scheduled job | Done |
| 3 | React frontend (Vite + JS): create form with copy button, links dashboard, link detail page. Adds `GET /api/links` (list) and `DELETE /api/links/{code}` (must call `LinkCache.evict`) | Done |
| 4 | Hardening: Redis rate limiting per IP, URL blocklist, Testcontainers integration tests, Actuator health, OpenAPI docs, tighter CORS | Done |
| 5 | Deployment and polish: Dockerfile (backend & frontend), full docker-compose deployment, environment configuration, QR code modal & downloads, dashboard filter search | Done |

## Run with Docker Compose (Full Stack)

To run the complete stack (Postgres, Redis, Spring Boot Backend, and React Frontend) with a single command:

```bash
# 1. Copy environment template
cp .env.example .env

# 2. Build and start all services
docker compose up -d --build

# Frontend: http://localhost:3000
# Backend API: http://localhost:8080
# Swagger UI: http://localhost:8080/swagger-ui.html
```

## Run Locally (Development)

Requirements: JDK 21, Maven 3.9+ (or use `./mvnw`), Node.js 18+, Docker (for local Redis/Postgres).

### 1. Start Dependencies
```bash
# Start Redis container
docker compose up -d redis
```

### 2. Backend Setup
```bash
# Database credentials (see backend/.env.example or use local Postgres)
export NEON_JDBC_URL='jdbc:postgresql://localhost:5432/urldb' # or Neon pooled URL
export NEON_DIRECT_JDBC_URL='jdbc:postgresql://localhost:5432/urldb'
export NEON_USER='urluser'
export NEON_PASSWORD='urlsecret'

cd backend
./mvnw test                        # run unit tests
./mvnw spring-boot:run             # runs on http://localhost:8080
```

### 3. Frontend Setup
```bash
cd frontend
cp .env.example .env               # VITE_API_URL defaults to http://localhost:8080
npm install
npm run dev                        # runs on http://localhost:5173
```

## Try it

```bash
# Create a short link
curl -s -X POST localhost:8080/api/links -H 'Content-Type: application/json' \
  -d '{"url":"https://example.com","alias":"my-link"}'

# Access redirect
curl -i localhost:8080/my-link            # 302 + Location
curl -s localhost:8080/api/links/my-link  # clickCount includes clicks still buffered in Redis

# Watch Phase 2 Redis Cache & Click Flushing
docker compose exec redis redis-cli get url:my-link      # cached target
docker compose exec redis redis-cli get clicks:my-link   # buffered clicks (flushed every 30s)
docker compose exec redis redis-cli ttl url:my-link      # <= 24h, or time to expiry if sooner
```

## API Specification

| Method | Path | Result |
|---|---|---|
| POST | `/api/links` | 201 link JSON; 400 invalid URL/body; 409 alias taken |
| GET | `/api/links` | 200 Paginated links list (`items`, `page`, `size`, `totalElements`, `totalPages`) |
| GET | `/api/links/{code}` | 200 link JSON; 404 not found |
| DELETE | `/api/links/{code}` | 204 deleted; 404 not found (also evicts Redis cache) |
| GET | `/{code}` | 302 redirect; 404 not found; 410 expired |

## Phase 5 Features & Polish

- **Containerization**: Multi-stage `Dockerfile` for Backend (JDK build + minimal JRE runtime) and Frontend (Node build + optimized Nginx with SPA routing).
- **QR Code Generation**: Create and view high-resolution QR codes directly from the Home screen, Link Detail view, and Dashboard with one-click PNG download.
- **Client-side Filtering**: Search and filter links on the Dashboard in real-time by code, alias, or destination URL.
- **Health Checks & Monitoring**: Actuator liveness/readiness probes configured in Docker Compose.
- **Production-Ready CORS & Rate Limiting**: Redis-backed IP rate limiter protecting redirect and creation routes.
