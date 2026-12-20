# TestPilot AI

Autonomous API Testing and Quality Engineering Platform

TestPilot AI aims to turn an OpenAPI contract into structured tests, execute approved requests and explain failures using recorded evidence. **AI generates. Code executes and verifies. AI investigates.**

## Current state

**Phase 4** supports planning, executing and investigating cases on a built-in loopback service. Run the backend with JDK 25 using `.\mvnw.cmd spring-boot:run` from backend after configuring the cache below. Use only synthetic, credential-free contracts.

Send a raw UTF-8 JSON or YAML file (up to 256 KiB) as `application/octet-stream` to `POST /api/projects?name=Items`. Keep the session cookie, send `X-TestPilot: local`, and POST to `/api/projects/{id}/plan?operation=0&ai=true` for local Qwen or `ai=false` for the fixture template. GET `/api/projects` lists the session's projects. A nonempty review field means the proposal is quarantined.

POST `/api/projects/{id}/runs?target=LOCAL` to run the selected plan, or choose `LOCAL_DEFECT` to reproduce a missing item incorrectly returning 200. GET `/api/projects/{id}/runs` for history and append `/{runId}` for one run. All POSTs require the custom header above. The service has no arbitrary URL option.

## Optional local inference

For the failed negative case in a LOCAL_DEFECT run, POST `/api/projects/{id}/runs/{runId}/investigate?index=1` with the same cookie and header. The two evidence entries come from recorded results. Treat the hypothesis and next check as suggestions. Model output cannot change a verdict or execute commands.

With the already installed Qwen model, start Ollama in a separate PowerShell session. No API key or hosted service is used.

```powershell
$env:OLLAMA_NO_CLOUD = '1'
$env:OLLAMA_HOST = '127.0.0.1:11439'
ollama serve
```

Check the startup log for cloud disabled. To verify inference from backend, run `.\mvnw.cmd "-Dtest=LocalQwenIT" test`. Normal tests require no model.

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

The local parser supports a subset of OpenAPI 3.0/3.1 and Swagger 2.0, including top-level local schema references. External references, YAML aliases, deeply nested documents and oversized inputs are rejected. Only the known items fixture has trusted test data.
