# TestPilot AI

Autonomous API Testing and Quality Engineering Platform

TestPilot AI turns an OpenAPI contract into structured local test cases, executes approved requests and investigates failures using recorded evidence. **AI generates. Code executes and verifies. AI investigates.**

## Current state

Use the local React dashboard to inspect operations, generate a plan, run it against a controlled items service, investigate failures and export JSON. A fresh workspace loads a sample project. Use only synthetic, credential-free contracts. No billing account or hosted model is required.

**Execution scope** includes two GET cases against the built-in Items fixture and an explicitly approved [Orders demo](#run-the-orders-demo). The **Samples** tab checks synthetic responses without sending requests to imported APIs. Uploaded server URLs are never used as targets.

The [Phase 7 local test suite](docs/BROADER-APIS.md) runs six additional operations on temporary Orders and Reports services. It tests writes, bearer permissions and malformed responses outside the dashboard. Run it without a database, account or cloud model.

[Evaluation and demo](docs/EVALUATION.md) · [Architecture diagram](ARCHITECTURE.md) · [Verification history](PROGRESS.md)

![TestPilot dashboard with the two sample cases ready to run](docs/workspace.png)

## Run the dashboard

Use JDK 25, Node 22.19 and npm 10 or compatible versions. Start in the repository root in a fresh PowerShell session. The first build downloads open-source dependencies. Vite compiles TypeScript and React assets into frontend/dist. Maven packages them with Spring Boot.

```powershell
$env:npm_config_cache = "$PWD\.m2\npm"
$env:MAVEN_USER_HOME = "$PWD\.m2"
$env:MAVEN_OPTS = "-Dmaven.repo.local=$env:MAVEN_USER_HOME\repository"
Set-Location frontend
npm.cmd ci --ignore-scripts --no-audit --no-fund
npm.cmd run build
Set-Location ..\backend
.\mvnw.cmd package
java -jar target\testpilot-ai-0.0.1-SNAPSHOT.jar
```

Open [the local workspace](http://127.0.0.1:8080). Start with **Run tests**, switch to **Simulated defect**, then run again. Expand a row for evidence. History retains the last 100 runs in the browser session. **Generate with Qwen** and **Investigate failure** require the optional local model below. Stop the server with Ctrl+C.

With Chrome installed, run `.\mvnw.cmd "-Dtest=DashboardIT" test` from backend after building the frontend. Set `TESTPILOT_LIVE_QWEN=1` in the test session to include local inference.

## Run the Orders demo

1. Choose **Try CRUD** in the dashboard. This creates or reopens the built-in Orders project. Opening it sends no order requests.
2. Expand any step to inspect its contract reference and request body. Choose **Review & run** to see four changes and five requests that should be rejected. Expand a row in the review to inspect its body. **Cancel** leaves the order and run history untouched.
3. Choose **Approve and run** within two minutes. The server creates a temporary local API for this run only. No model, account, database or external service is needed.
4. Expand a result to inspect the actual response, schema verdict and timing. **History** reopens results and **Export** downloads JSON. **Back to request sequence** lets you start a fresh review.

| Request | Expected status | What this checks |
| --- | --- | --- |
| POST /orders without lines | 400 | The invalid request leaves the ID available |
| POST /orders | 201 | Order 1 has one line |
| POST /orders with the same ID and different lines | 409 | A GET still returns the original line |
| PUT /orders/1 | 200 | A GET shows both replacement lines |
| PATCH /orders/1 | 200 | A GET shows both lines and the shipped state |
| DELETE /orders/1 | 204 | The server returns an empty body |
| PUT, PATCH and DELETE /orders/1 after deletion | 404 each | All three reject the missing order. A final GET also returns 404 |

Each expected error must have the documented JSON body with a string `message`. The runner stops sending requests after a failed step. It closes the temporary API even on failure. The synthetic results remain in project history. The fixed sequence cannot be edited or pointed at a different server. If you have a saved eight-step demo, you can still view its history. Choose **Try CRUD** to open the new plan in a separate project.

## Find gaps in API coverage

After a successful Orders run, open **Coverage**. The 13 steps exercise **5 of 5 operations** and check **11 of 11 documented responses**. Three reads expect the same 200 response, so they count once. This covers every listed operation and status in the local demo. Other inputs and deployments may behave differently.

1. Choose **Untested only**. The completed demo has no gaps. To explore an untested case, import a separate copy of the [Orders contract](backend/src/main/resources/contracts/orders.yaml), open **Coverage**, select **409** under **POST /orders**, then **Try sample**. A synthetic sample never increases coverage.
2. Clear the filter and select a checked status to **Open run**. In the Items project, switch between **Healthy fixture** and **Simulated defect** to compare results. A failed check counts toward coverage of the expected status. The latest completed result shows whether it passed.
3. **Export summary** downloads all operations for the selected environment, even when the list shows only gaps. Match the operation numbers to the dashboard. The file omits paths, project names, IDs and request and response bodies.

Coverage uses the current project's loaded history (up to 100 runs) and explicit status codes from 100 through 599. Older results can drop out. A **Status only** pass means the expected status matched and the contract provided no response schema.

Run the coverage unit tests from `frontend` with `node --experimental-strip-types --test coverage.test.mjs`.

## Check a response sample

1. Choose **Import API** and open the [Orders contract](backend/src/main/resources/contracts/orders.yaml). Select **POST /orders**. Importing the contract opens **Samples**. Only the separate **Try CRUD** project can run the sequence.
2. Choose **201** as the expected status, enter **201** as the sample status and paste `{"id":1,"state":"new","lines":[]}`. Select **Check sample**. The status and schema match.
3. Change the sample status to **409** to see a status failure. Restore **201** and remove `lines` to see a schema failure. Expand **Expected schema** to inspect the contract.

This checks a supplied JSON example, with no target call or AI inference. Use synthetic data only. The local backend receives at most 4,096 bytes of UTF-8 sample data for evaluation and returns the verdict and contract reference. Samples are excluded from plans, exports and run history. A status-only pass provides no schema assurance. Unsupported schema constraints yield **UNVERIFIED** on a matching status. A passing sample says nothing about a running service.

## Optional local database

The default mode needs no database. The single-owner `postgres` profile requires a dedicated database named `testpilot` on 127.0.0.1. Provide `TESTPILOT_PG_USER`, `TESTPILOT_PG_PASSWORD`, an optional `TESTPILOT_PG_PORT` (default 5432) and a random `TESTPILOT_ACCESS_KEY` of at least 32 characters through private process configuration. Start the JAR with `--spring.profiles.active=postgres`. Enter the workspace key when prompted. Keep this service on loopback.

This profile creates tp_projects and tp_runs. It stores the operation catalog, plans and synthetic run evidence. All unlocked sessions share the same owner workspace. Deleting a project deletes its stored runs. Never use a shared or production database for verification. DatabaseIT requires an isolated disposable database and an explicit `TESTPILOT_DB_TEST=disposable` marker.

## Local API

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
2. The [manual case](backend/src/main/java/io/github/kishoregit07t/testpilot/fixture/ItemTestCase.java) selects item 2, which is absent from the fixture, and cites the contract's 404 response.
3. The [fixture runner](backend/src/main/java/io/github/kishoregit07t/testpilot/fixture/FixtureRunner.java) sends the GET once and records an [observation](backend/src/main/java/io/github/kishoregit07t/testpilot/fixture/Observation.java) with elapsed time and the response or problem.
4. The [status check](backend/src/main/java/io/github/kishoregit07t/testpilot/assertion/StatusCheck.java) compares the received status with 404. A 404 passes. A 200 fails. A timeout produces an execution error because there is no completed response to compare.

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

The local parser supports a subset of OpenAPI 3.0/3.1 and Swagger 2.0, including top-level local schema references. External references, YAML aliases, deeply nested documents and oversized inputs are rejected. The Items and Orders fixtures own their synthetic test data.
