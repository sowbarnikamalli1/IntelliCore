# IntelliCore – Enterprise API Management & Security Platform

![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.4-brightgreen)
![React](https://img.shields.io/badge/React-18-blue)
![PostgreSQL](https://img.shields.io/badge/Database-PostgreSQL-blue)
![Redis](https://img.shields.io/badge/Redis-7-red)
![License](https://img.shields.io/badge/License-Not%20Specified-lightgrey)

IntelliCore is an enterprise-oriented API management and security platform designed to manage APIs, secure access, monitor traffic, and analyze application performance through a centralized dashboard.

The platform combines a Spring Boot backend with a React frontend and integrates PostgreSQL and Redis for data persistence and performance-oriented operations.

## Key Features

### Authentication and Authorization
- JWT-based authentication.
- Access and refresh token support.
- Role-based access control (RBAC).
- User registration and login.
- Password management.

### API Management
- Centralized API registration and management.
- API configuration and activation.
- API registry and gateway endpoints.
- API lifecycle management.

### API Key Management
- API key generation and management.
- API key revocation.
- Secure API access management.

### Rate Limiting
- Redis-backed rate-limiting integration.
- Request control and traffic protection.

### Monitoring and Analytics
- API request monitoring.
- Traffic analytics and visualizations.
- Error-rate and response-time metrics.
- Top API usage statistics.
- Security event monitoring.
- Audit logging.

## Technology Stack

| Layer | Technologies |
|---|---|
| Backend | Java 21, Spring Boot 3.3.4 |
| Frontend | React, JavaScript, Vite |
| UI | Material UI |
| Database | PostgreSQL |
| Caching / Rate Limiting | Redis |
| Authentication | Spring Security, JWT |
| API Documentation | Swagger / OpenAPI |
| Build Tool | Maven |
| Charts | Recharts |
| Testing | JUnit, Spring Boot Test |
| Containerization | Docker |

## Architecture

```text
                 React Frontend
                       |
                       | REST API
                       |
                Spring Boot Backend
                       |
          +------------+-------------+
          |            |             |
     Spring Security  API Gateway  Analytics
          |            |             |
          +------------+-------------+
                       |
             +---------+---------+
             |                   |
         PostgreSQL            Redis
         Persistent Data      Rate Limiting
```

## Project Structure

```text
IntelliCore/
│
├── src/
│   ├── main/
│   │   ├── java/com/intellicore/
│   │   │   ├── config/
│   │   │   ├── controller/
│   │   │   ├── service/
│   │   │   ├── repository/
│   │   │   ├── entity/
│   │   │   ├── dto/
│   │   │   └── security/
│   │   └── resources/
│   │       └── application.properties
│   │
│   └── test/
│
├── frontend/
│   ├── src/
│   │   ├── components/
│   │   ├── pages/
│   │   ├── services/
│   │   └── context/
│   └── package.json
│
├── .env.example
├── .gitignore
├── pom.xml
└── README.md
```

## Prerequisites

Install the following before running the application:

- Java 21
- Maven 3.9+
- Node.js and npm
- PostgreSQL
- Docker Desktop
- Redis 7

## Getting Started

### 1. Clone the Repository

```bash
git clone https://github.com/YOUR_USERNAME/IntelliCore.git
cd IntelliCore
```

### 2. Configure Environment Variables

Create a `.env` file in the project root using `.env.example` as a reference.

Configure your local PostgreSQL connection and JWT secret.

**Never commit `.env` or expose database credentials, API keys, or JWT secrets.**

### 3. Start Redis

```bash
docker run -d \
  --name intellicore-redis \
  --restart unless-stopped \
  -p 6379:6379 \
  redis:7-alpine
```

### 4. Start the Backend

From the project root:

```bash
mvn spring-boot:run
```

Backend URL:

```text
http://localhost:8081
```

### 5. Access API Documentation

Swagger UI:

```text
http://localhost:8081/swagger-ui.html
```

OpenAPI documentation:

```text
http://localhost:8081/api-docs
```

### 6. Start the Frontend

Open another terminal:

```bash
cd frontend
npm install
npm run dev
```

Open the frontend URL printed by Vite, typically:

```text
http://localhost:5173
```

## Testing

Run backend tests:

```bash
mvn clean test
```

The current backend test suite has passed **18 tests with zero failures** in the development environment.

## Security Notes

- Keep environment variables outside version control.
- Use strong JWT secrets.
- Never share access tokens or API keys.
- Apply role-based access control to protected endpoints.
- Use HTTPS in production deployments.
- Configure production database credentials securely.

## Future Enhancements

- Advanced API gateway policies.
- Enhanced threat detection and anomaly analysis.
- Production-ready Docker Compose deployment.
- Prometheus and Grafana monitoring.
- Automated CI/CD pipeline.
- Comprehensive integration and load testing.

## Author

Developed as a software engineering project to explore enterprise backend development, API security, distributed caching, and full-stack application architecture.

## Project Status

Active development.

