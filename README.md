# TestPilot AI

Autonomous API Testing and Quality Engineering Platform

TestPilot AI aims to turn an OpenAPI contract into structured tests, execute approved requests and explain failures using recorded evidence. **AI generates. Code executes and verifies. AI investigates.**

## Current state

**Phase 1 is complete.** The prototype runs two manual cases against a [test-only HTTP server](backend/src/test/java/io/github/kishoregit07t/testpilot/fixture/ItemsFixture.java) for `GET /items/{id}`. The server exists only during the tests. The current verdict checks HTTP status. AI generation, schema assertions and user-configured targets are future work.

## Follow one case

1. The [OpenAPI contract](backend/src/test/resources/contracts/items.yaml) documents a 404 for a missing item.
2. The [manual case](backend/src/test/java/io/github/kishoregit07t/testpilot/fixture/ItemTestCase.java) selects item 2, which is absent from the fixture, and cites the contract's 404 response.
3. The [fixture runner](backend/src/test/java/io/github/kishoregit07t/testpilot/fixture/FixtureRunner.java) sends the GET once and records an [observation](backend/src/test/java/io/github/kishoregit07t/testpilot/fixture/Observation.java) with elapsed time and the response or problem.
4. The [status check](backend/src/test/java/io/github/kishoregit07t/testpilot/assertion/StatusCheck.java) compares the received status with 404. A 404 passes. A 200 fails. A timeout produces an execution error because there is no completed response to compare.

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

To replay just the [Phase 1 demo](backend/src/test/java/io/github/kishoregit07t/testpilot/PhaseOneTests.java), run this from `backend` in the same session.

```powershell
.\mvnw.cmd -o -B -ntp "-Dtest=PhaseOneTests" test
```

Expected output from the two requests

```text
item-found expected=200 actual=200 verdict=PASS
item-missing expected=404 actual=404 verdict=PASS
```

The Spring Boot context test checks application startup without opening a port. Separate integration tests start a JDK HTTP server on a temporary port at `127.0.0.1`. They also verify the JSON examples, response limits, blocked requests and listener shutdown. No separately running service is required.

Later proposals include React, TypeScript and Vite with Node.js and npm for the dashboard, PostgreSQL with Spring Data JPA for storage and Spring Security for identity and access control. Docker is optional for isolation or deployment. The OpenAPI parser, schema validator, AI provider and orchestration approach remain open.
