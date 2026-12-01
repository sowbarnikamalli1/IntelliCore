# IntelliCore — Architecture Document

## Overview

IntelliCore follows a classic **three-tier layered architecture**:

```
Browser / API Client
       │
       ▼
  React Frontend (Vite + MUI)
       │  HTTPS / JSON
       ▼
  Spring Boot Backend
  ┌──────────────────────────────────┐
  │  Controller Layer (REST)         │
  │  ↓                               │
  │  Service Layer (Business Logic)  │
  │  ↓                               │
  │  Repository Layer (Spring Data)  │
  └──────────────────────────────────┘
       │               │
       ▼               ▼
  PostgreSQL         Redis
  (Persistent)     (Cache/Rate Limit)
```

---

## Backend Package Structure

```
com.intellicore
├── config/               # Spring Beans (Security, Redis, OpenAPI, DataInit)
├── controller/           # @RestController — HTTP layer only, no business logic
├── service/              # Business logic, transactions (@Transactional)
├── repository/           # Spring Data JPA interfaces
├── entity/               # @Entity classes (JPA / Hibernate)
├── dto/
│   ├── request/          # Input validation objects (@Valid)
│   └── response/         # Output objects (never expose entities directly)
├── security/             # JWT, UserDetails, filters
├── gateway/              # Gateway service + SSRF + suspicious request detection
├── ratelimit/            # Redis sliding-window rate limiter
├── exception/            # Custom exceptions + @RestControllerAdvice handler
└── IntelliCoreApplication.java
```

## Key Design Decisions

### 1. Layered Architecture + DTOs
Controllers receive/return DTOs. Entities never leave the service layer. This protects the data model and allows independent evolution.

### 2. Stateless Authentication (JWT)
No server-side sessions. Every request must carry a valid JWT access token. Refresh tokens enable transparent token renewal without re-login.

### 3. Redis Rate Limiting
Per-API, per-IP sliding window counters. Stored in Redis with 60s TTL. Atomic `INCR` operations ensure correctness under concurrency.

### 4. Gateway SSRF Protection
Before proxying any request, the upstream URL is validated against a blocklist of private/internal IP ranges. Path traversal sequences are sanitized.

### 5. Audit Trail
All significant actions (login, API creation, key revocation) are written to `audit_logs` table. Audit writes never block the main operation.

### 6. Constructor Injection
All Spring beans use constructor injection via Lombok `@RequiredArgsConstructor`. This makes dependencies explicit and enables easy unit testing.

---

## Security Architecture

```
Request → JwtAuthenticationFilter
           ├── Extract Bearer token
           ├── Validate signature + expiry
           ├── Load UserDetails from DB
           └── Set SecurityContext

SecurityContext → Controllers → @PreAuthorize checks
                               ├── hasRole('ADMIN')
                               ├── hasAnyRole('ADMIN','DEVELOPER')
                               └── authenticated()
```

## Frontend Architecture

```
App.jsx (ThemeProvider + AuthProvider + Router)
├── Public Routes
│   ├── /login     → LoginPage.jsx
│   └── /register  → RegisterPage.jsx
│
└── Protected Routes (ProtectedRoute → AppLayout)
    ├── /dashboard     → DashboardPage.jsx
    ├── /apis          → ApiManagementPage.jsx
    ├── /keys          → ApiKeysPage.jsx
    ├── /analytics     → AnalyticsPage.jsx
    ├── /audit-logs    → AuditLogsPage.jsx
    ├── /users         → UserManagementPage.jsx
    └── /profile       → ProfilePage.jsx

services/api.js       → Centralized Axios instance + interceptors
contexts/AuthContext  → Global auth state (user, login, logout)
```
