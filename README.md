# TestPilot AI

Autonomous API Testing and Quality Engineering Platform

TestPilot AI aims to turn an OpenAPI contract into structured tests, execute approved requests and explain failures using recorded evidence. **AI generates. Code executes and verifies. AI investigates.**

## Current state

Phase 1 includes a Spring Boot backend, a [sample OpenAPI contract](backend/src/test/resources/contracts/items.yaml) and a [test-only HTTP server](backend/src/test/java/io/github/kishoregit07t/testpilot/fixture/ItemsFixture.java) for `GET /items/{id}`. The sample endpoint is available only during fixture tests.

The [manual cases](backend/src/test/java/io/github/kishoregit07t/testpilot/fixture/ItemTestCase.java) describe two GET requests. Item 1 should return 200 and item 2 should return 404. Each immutable case cites its response in the contract. The [fixture runner](backend/src/test/java/io/github/kishoregit07t/testpilot/fixture/FixtureRunner.java) executes each case at most once per run. It records elapsed time and either a complete HTTP response or a problem.

## Getting oriented

1. Read [Project context](PROJECT_CONTEXT.md) for the intended workflow and MVP.
2. Review [Architecture](ARCHITECTURE.md) for proposals and safety boundaries.
3. Follow the [Roadmap](ROADMAP.md) and check [Progress](PROGRESS.md) for evidence.
4. Read [Agent instructions](AGENTS.md) before changing the workspace.

## Run the backend tests

Use JDK 25. The wrapper downloads Maven 3.9.16 and dependencies on first use. Run these commands from the project root in a fresh PowerShell session to keep both caches inside the ignored project directory.

```powershell
$env:MAVEN_USER_HOME = "$PWD\.m2"
$env:MAVEN_OPTS = "-Dmaven.repo.local=$env:MAVEN_USER_HOME\repository"
Set-Location backend
.\mvnw.cmd --version
.\mvnw.cmd test
```

The Spring Boot context test checks application startup without opening a port. Separate integration tests start a JDK HTTP server on a temporary port at `127.0.0.1`. They request item 1 (200, Notebook) and item 2 (404, Item not found), check the JSON responses and verify the listener closes. No separately running service is required.

Later proposals include React, TypeScript and Vite with Node.js and npm for the dashboard, PostgreSQL with Spring Data JPA for storage and Spring Security for identity and access control. Docker is optional for isolation or deployment. The OpenAPI parser, schema validator, AI provider and orchestration approach remain open.
