# IntelliCore — Enterprise API Management & Security Platform

> A production-grade platform for registering, securing, rate-limiting, and monitoring APIs — built with Spring Boot 3, React 18, PostgreSQL, Redis, and Docker.

---

## 🚀 Quick Start (Local Development)

### Prerequisites

| Tool | Required Version | Download |
|------|-----------------|---------|
| JDK | 21+ | [adoptium.net](https://adoptium.net) |
| Maven | 3.9+ | bundled (use `mvnw`) |
| Node.js | 20+ | [nodejs.org](https://nodejs.org) |
| npm | 10+ | bundled with Node |
| PostgreSQL | 16+ | [postgresql.org](https://postgresql.org) |
| Redis | 7+ | [redis.io](https://redis.io) |
| Docker Desktop | latest | [docker.com](https://docker.com) |

---

## Option A: Run with Docker Compose (Recommended)

```bash
# 1. Clone the repo
git clone <repo-url>
cd intellicore

# 2. Copy environment template
copy .env.example .env
# Edit .env and set your secrets

# 3. Start everything
docker-compose up -d

# Backend:   http://localhost:8080
# Frontend:  http://localhost:3000
# Swagger:   http://localhost:8080/swagger-ui.html
# Prometheus:http://localhost:9090
# Grafana:   http://localhost:3001  (admin/admin)
```

---

## Option B: Run Locally (IntelliJ IDEA)

### 1. Set up PostgreSQL

```sql
-- Run in psql or pgAdmin
CREATE DATABASE intellicore;
CREATE USER intellicore_user WITH PASSWORD 'your_password';
GRANT ALL PRIVILEGES ON DATABASE intellicore TO intellicore_user;
```

### 2. Configure environment variables in IntelliJ IDEA

Go to: **Run > Edit Configurations > IntelliCoreApplication > Environment variables**

Add these variables:
```
DB_HOST=localhost
DB_PORT=5432
DB_NAME=intellicore
DB_USERNAME=intellicore_user
DB_PASSWORD=your_password
REDIS_HOST=localhost
REDIS_PORT=6379
REDIS_PASSWORD=
JWT_SECRET=GenerateASecure256BitRandomStringHere
```

### 3. Start the backend

In IntelliJ IDEA:
- Open the project (`intellicore/` directory)
- Wait for Maven to download dependencies (bottom progress bar)
- Run `IntelliCoreApplication.java` → Right-click → **Run**

Backend starts at: **http://localhost:8080**  
Swagger UI at: **http://localhost:8080/swagger-ui.html**

### 4. Start the frontend

```bash
cd frontend
npm install
npm run dev
```

Frontend starts at: **http://localhost:5173**

---

## 🔑 First Steps After Startup

1. Open **http://localhost:5173** (or 3000 with Docker)
2. Click **Register** to create your first account (gets DEVELOPER role)
3. Log in and explore the dashboard
4. Register an API definition in **API Management**
5. Generate an API key in **API Keys**
6. Route requests through the gateway: `GET /gateway/{apiName}/your/path`

---

## 📐 Project Structure

```
intellicore/
├── src/main/java/com/intellicore/
│   ├── IntelliCoreApplication.java   # Entry point
│   ├── config/                        # Security, Redis, OpenAPI, DataInit
│   ├── controller/                    # REST controllers
│   ├── service/                       # Business logic
│   ├── repository/                    # Spring Data JPA repos
│   ├── entity/                        # JPA entities
│   ├── dto/request/                   # Request DTOs
│   ├── dto/response/                  # Response DTOs
│   ├── security/                      # JWT, UserDetails, filters
│   ├── gateway/                       # API gateway + SSRF protection
│   ├── ratelimit/                     # Redis rate limiter
│   ├── analytics/                     # (see AnalyticsService)
│   ├── audit/                         # (see AuditService)
│   └── exception/                     # Global error handling
├── frontend/
│   ├── src/
│   │   ├── pages/                     # React page components
│   │   ├── components/                # Shared UI components
│   │   ├── services/api.js            # Axios API client
│   │   └── contexts/AuthContext.jsx   # Auth state
│   └── vite.config.js
├── docker/
│   ├── Dockerfile.backend
│   ├── Dockerfile.frontend
│   ├── nginx.conf
│   └── prometheus.yml
├── docker-compose.yml
├── .env.example
└── docs/
```

---

## 🧪 Running Tests

```bash
# Backend unit + integration tests (uses H2 in-memory DB)
mvn test

# Frontend lint
cd frontend && npm run lint
```

---

## 📊 API Endpoints Summary

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| POST | `/api/auth/register` | Public | Register new user |
| POST | `/api/auth/login` | Public | Login, get tokens |
| POST | `/api/auth/refresh` | Public | Refresh access token |
| POST | `/api/auth/logout` | JWT | Logout |
| GET | `/api/users/me` | JWT | Current user profile |
| GET | `/api/users` | ADMIN | List all users |
| GET/POST | `/api/apis` | JWT | API management |
| GET/POST | `/api/keys` | JWT | API key management |
| `*` | `/gateway/{name}/**` | JWT | Proxy to upstream API |
| GET | `/api/analytics/overview` | JWT | Dashboard metrics |
| GET | `/api/audit-logs` | ADMIN/DEV | Audit trail |
| GET | `/actuator/health` | Public | Health check |
| GET | `/swagger-ui.html` | Public | API docs |

---

## 🔒 Security Model

- **Passwords**: BCrypt (strength 12) — never stored in plain text
- **API Keys**: SHA-256 hashed — raw key shown once only
- **JWT**: HS256, 15-minute access tokens + 7-day refresh tokens with rotation
- **SSRF**: Gateway blocks requests to private IP ranges
- **Rate Limiting**: Redis sliding window counter per API + IP
- **RBAC**: ADMIN > DEVELOPER > VIEWER role hierarchy

---

## 🛠 Tech Stack

| Layer | Technology |
|-------|-----------|
| Backend | Java 21, Spring Boot 3.3, Spring Security, Spring Data JPA |
| Database | PostgreSQL 16, Hibernate ORM |
| Cache/Rate Limit | Redis 7 |
| Auth | JWT (JJWT 0.12), BCrypt |
| API Docs | SpringDoc OpenAPI 3 |
| Metrics | Micrometer + Prometheus + Grafana |
| Frontend | React 18, Vite 5, Material UI 6 |
| Charts | Recharts |
| HTTP Client | Axios |
| Routing | React Router 6 |
| Container | Docker, Docker Compose |
| CI/CD | GitHub Actions |
"# IntelliCore" 
