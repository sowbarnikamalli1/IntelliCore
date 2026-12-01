# Database Schema

## Tables

### users
| Column | Type | Constraints |
|--------|------|------------|
| id | BIGSERIAL | PRIMARY KEY |
| username | VARCHAR(50) | UNIQUE NOT NULL |
| email | VARCHAR(150) | UNIQUE NOT NULL |
| password_hash | VARCHAR | NOT NULL (BCrypt) |
| full_name | VARCHAR(100) | |
| active | BOOLEAN | NOT NULL DEFAULT true |
| created_at | TIMESTAMP | AUTO |
| updated_at | TIMESTAMP | AUTO |

### roles
| Column | Type | Constraints |
|--------|------|------------|
| id | BIGSERIAL | PRIMARY KEY |
| name | VARCHAR(30) | UNIQUE NOT NULL (ROLE_ADMIN, ROLE_DEVELOPER, ROLE_VIEWER) |

### user_roles (join table)
| Column | Type | Constraints |
|--------|------|------------|
| user_id | BIGINT | FK → users.id |
| role_id | BIGINT | FK → roles.id |

### api_definitions
| Column | Type | Constraints |
|--------|------|------------|
| id | BIGSERIAL | PRIMARY KEY |
| name | VARCHAR(100) | UNIQUE NOT NULL |
| description | VARCHAR(500) | |
| base_url | VARCHAR(500) | NOT NULL |
| version | VARCHAR(20) | |
| active | BOOLEAN | NOT NULL |
| rate_limiting_enabled | BOOLEAN | NOT NULL |
| rate_limit_rpm | INTEGER | |
| created_by_user_id | BIGINT | FK → users.id |
| created_at | TIMESTAMP | AUTO |
| updated_at | TIMESTAMP | AUTO |

### api_keys
| Column | Type | Constraints |
|--------|------|------------|
| id | BIGSERIAL | PRIMARY KEY |
| label | VARCHAR(100) | NOT NULL |
| key_hash | VARCHAR(64) | UNIQUE NOT NULL (SHA-256) |
| key_prefix | VARCHAR(20) | |
| user_id | BIGINT | FK → users.id |
| api_definition_id | BIGINT | FK → api_definitions.id (nullable) |
| active | BOOLEAN | NOT NULL |
| expires_at | TIMESTAMP | nullable |
| last_used_at | TIMESTAMP | |
| created_at | TIMESTAMP | AUTO |

### refresh_tokens
| Column | Type | Constraints |
|--------|------|------------|
| id | BIGSERIAL | PRIMARY KEY |
| token_hash | VARCHAR(64) | UNIQUE NOT NULL (SHA-256) |
| user_id | BIGINT | FK → users.id |
| expires_at | TIMESTAMP | NOT NULL |
| revoked | BOOLEAN | NOT NULL |
| created_at | TIMESTAMP | AUTO |

### api_request_logs
| Column | Type | Constraints |
|--------|------|------------|
| id | BIGSERIAL | PRIMARY KEY |
| api_definition_id | BIGINT | FK → api_definitions.id |
| user_id | BIGINT | FK → users.id (nullable) |
| method | VARCHAR(10) | NOT NULL |
| path | VARCHAR(2000) | NOT NULL |
| status_code | INTEGER | |
| duration_ms | BIGINT | |
| client_ip | VARCHAR(50) | |
| user_agent | VARCHAR(300) | |
| is_suspicious | BOOLEAN | NOT NULL |
| suspicious_reason | VARCHAR(300) | |
| created_at | TIMESTAMP | AUTO |

### audit_logs
| Column | Type | Constraints |
|--------|------|------------|
| id | BIGSERIAL | PRIMARY KEY |
| user_id | BIGINT | FK → users.id (nullable) |
| action | VARCHAR(100) | NOT NULL |
| entity_type | VARCHAR(100) | |
| entity_id | BIGINT | |
| description | VARCHAR(1000) | |
| client_ip | VARCHAR(50) | |
| success | BOOLEAN | NOT NULL |
| created_at | TIMESTAMP | AUTO |

## Notes

- All `password_hash` values are BCrypt with cost factor 12
- All `key_hash` and `token_hash` values are SHA-256 hex digests
- Raw passwords and raw API keys are never stored
- Tables are created automatically by Hibernate (`ddl-auto=update`)
