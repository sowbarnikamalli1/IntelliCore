# Security Guide

## Password Security
- BCrypt with strength factor 12
- Passwords are hashed before storage
- Plain-text passwords are never logged or returned in responses

## JWT Security
- Access tokens: 15 minutes (configurable via `JWT_ACCESS_EXPIRY_MS`)
- Refresh tokens: 7 days (configurable via `JWT_REFRESH_EXPIRY_MS`)
- Refresh token rotation: each use issues a new token and revokes the old
- JWT secret: minimum 256-bit, stored as environment variable — never in code

## API Key Security
- Generated using `SecureRandom` (cryptographically secure)
- Only a SHA-256 hash is stored in the database
- Raw key is shown ONCE at creation and cannot be retrieved again
- Keys can be revoked instantly

## SSRF Prevention
The gateway blocks upstream requests to:
- localhost / 127.x.x.x
- Private ranges: 10.x, 172.16-31.x, 192.168.x
- Link-local: 169.254.x
- IPv6 loopback: ::1
- Non-HTTP/HTTPS protocols

## Rate Limiting
- Redis sliding window counter per (API name + client IP)
- Configurable per-API limit (default 60 req/min)
- Returns HTTP 429 when exceeded
- Fails open if Redis is unavailable (logs warning)

## Suspicious Request Detection
Requests are flagged (not blocked) if the path contains:
- Path traversal: `../`, `..\`
- Sensitive file probes: `etc/passwd`, `win.ini`
- XSS patterns: `<script`, `javascript:`
- SQL injection: `union select`, `' or '1'='1`
- Code injection: `exec(`, `base64_decode`

Flagged requests are stored in `api_request_logs.is_suspicious` for review.

## Role-Based Access Control
- `ROLE_VIEWER`: read-only access to APIs and analytics
- `ROLE_DEVELOPER`: can create/edit APIs and API keys
- `ROLE_ADMIN`: full access including user management and deletion

## Production Checklist
- [ ] Change all default passwords in `.env`
- [ ] Generate a strong JWT secret (min 256 bits)
- [ ] Set `spring.jpa.show-sql=false`
- [ ] Configure HTTPS/TLS on the reverse proxy
- [ ] Restrict actuator endpoints: only expose health publicly
- [ ] Review and tighten CORS origins
- [ ] Enable Redis password authentication
- [ ] Review rate limits for your expected traffic
