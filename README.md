# SSE notification POC

Spring Boot + Angular + Spring Cloud Gateway + PostgreSQL — live notifications via **Server-Sent Events (SSE)**.

**Maintainer GitHub:** [mostafamahmoud2015](https://github.com/mostafamahmoud2015)

## Clone

```bash
git clone https://github.com/mostafamahmoud2015/sse-notification-poc.git
cd sse-notification-poc
```

## Prerequisites

- JDK 17+
- Node.js LTS (for the Angular app)
- PostgreSQL on `localhost:5432`, or Docker for `docker compose up` (see `docker-compose.yml`)
- Maven Wrapper is included (`backend/mvnw.cmd`)

## Run

1. **Backend + API Gateway** (from repo root): run `be.cmd` (Windows) or `.\be.ps1` in PowerShell.  
   - Gateway: `http://localhost:8081`  
   - Backend: `http://localhost:8099` (behind the gateway)

2. **Angular** (separate terminal): run `web.cmd` or `cd frontend && npm install && npm start` → `http://localhost:4200`

## Security note

Default JWT and database credentials in `application.yml` are for **local development only**. Change them before any real deployment.

## License

Add a `LICENSE` file if you want an explicit license on the public repo.
