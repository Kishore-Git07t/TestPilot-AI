# TestPilot AI

Autonomous API Testing and Quality Engineering Platform

TestPilot AI aims to turn an OpenAPI contract into structured tests, execute approved requests and explain failures using recorded evidence. **AI generates. Code executes and verifies. AI investigates.**

## Current state

Phase 1 includes a Spring Boot backend and a [sample OpenAPI contract](backend/src/test/resources/contracts/items.yaml) for `GET /items/{id}`. The tests check application startup and the documented 200 and 404 examples. No live sample endpoint, database or model integration exists yet.

## Getting oriented

1. Read [Project context](PROJECT_CONTEXT.md) for the intended workflow and MVP.
2. Review [Architecture](ARCHITECTURE.md) for proposals and safety boundaries.
3. Follow the [Roadmap](ROADMAP.md) and check [Progress](PROGRESS.md) for evidence.
4. Read [Agent instructions](AGENTS.md) before changing the workspace.

## Run the backend test

Use JDK 25. The wrapper downloads Maven 3.9.16 and dependencies on first use. Run these commands from the project root in a fresh PowerShell session to keep both caches inside the ignored project directory.

```powershell
$env:MAVEN_USER_HOME = "$PWD\.m2"
$env:MAVEN_OPTS = "-Dmaven.repo.local=$env:MAVEN_USER_HOME\repository"
Set-Location backend
.\mvnw.cmd --version
.\mvnw.cmd test
```

Spring Boot 4.2.0 configures Spring MVC for future REST endpoints. The test starter supplies JUnit and Spring's testing support. The test loads the application context without opening a listening port. A successful build confirms that Spring can assemble the application. HTTP behavior will be tested separately.

Later proposals include React, TypeScript and Vite with Node.js and npm for the dashboard, PostgreSQL with Spring Data JPA for storage and Spring Security for identity and access control. Docker is optional for isolation or deployment. The OpenAPI parser, schema validator, AI provider and orchestration approach remain open.
