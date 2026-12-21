# Architecture

## Established requirements

The project brief fixes the separation of responsibilities. **AI generates. Code executes and verifies. AI investigates.** The model can propose tool calls and explain evidence. Trusted code owns parsing, permissions, HTTP, captured observations, verdicts, persistence and audit.

```mermaid
flowchart LR
    UI[React workspace] -->|upload| C[ContractParser]
    C --> P[Planner]
    P <-->|structured proposals| Q[Local Qwen]
    P -->|reviewed cases| E[ExecutionService]
    E <-->|two bounded GETs| F[Loopback fixture]
    UI -->|review and approve| O[OrderReviews]
    O --> E
    E <-->|13 fixed steps| D[Disposable Orders API]
    E --> A[ResponseCheck]
    A --> R[(Session or PostgreSQL)]
    R --> UI
    R -->|failed Items result| I[Investigator]
    I <-->|two read-only tools| Q
    I -->|evidence and hypothesis| UI
```

## Implemented foundation

Milestone 1.1 uses JDK 25, Spring Boot 4.2.0, Spring MVC and Maven 3.9.16 via the wrapper. The base package is `io.github.kishoregit07t.testpilot`. See [Boot requirements](https://docs.spring.io/spring-boot/system-requirements.html) for compatibility.

## Phase 1 execution boundary

The original test prototype became the shared runner in Phase 3. A new FixtureRunner owns a temporary ItemsFixture bound to 127.0.0.1. It accepts only the two immutable ItemTestCase values, runs them serially and removes each from its remaining budget before sending. Only the fixture builds the URI. An altered or repeated case yields BLOCKED without a request.

The JDK HTTP client uses GET with proxies and redirects disabled. A three-second connection limit and five-second request deadline bound the normal run, including reading the body. The client limits each body to 4,096 bytes during transfer. An Observation carries the case and elapsed time. A complete Response contains the status, headers and UTF-8 body. A timeout yields TIMEOUT. Other I/O failures, including an oversized body, yield IO_ERROR without retaining partial data or exception messages. Closing the runner stops the fixture and client.

## Phase 1 status verification

StatusCheck derives the expected status from the case attached to the observation. It performs no network or model calls. Only a complete response supplies an actual status. PhaseOneTests runs the two cases end to end and prints the case ID, expected and actual statuses and verdict. Response bodies and headers stay out of that summary.

| Evidence | Verdict | Example |
| --- | --- | --- |
| Response matches the expected status | PASS | Missing item returns 404 |
| Response differs from the expected status | FAIL | Missing item returns 200 |
| TIMEOUT or IO_ERROR | EXECUTION_ERROR | The server sends headers but stalls during the body |
| BLOCKED | BLOCKED | A changed item ID is rejected before sending |

The fixture tests separately check JSON examples. The prototype does not validate arbitrary responses against OpenAPI schemas.

## Phase 2 catalog and planning

ContractParser uses Jackson for JSON and SnakeYAML's safe constructor for YAML. It limits input, traversal and operation counts. No resolver opens network or file references. Projects keeps up to 12 projects per browser session. Planner validates structured output against the operation and fixture preconditions. Only a method and numeric status codes from the upload enter the Qwen prompt. LocalModel uses a fixed loopback Ollama endpoint, one active inference and a deadline. The user approved this model for local use with cloud disabled. There is no paid fallback or agent framework.

## Phase 3 controlled runs

The tested fixture, runner and assertion classes now live in main sources. Each run owns a loopback server. LOCAL_DEFECT changes only the missing item's status. ExecutionService rechecks the operation, case input, expected status and source before dispatch. A single shared permit limits runs to one at a time. SessionRuns keeps the last 100 runs per session. Only synthetic bodies and the content type are retained. Host and origin checks plus a required custom write header protect the local API. Do not expose it to a shared network.

SchemaCheck covers object fields, required keys, additional property flags, arrays, primitive types, enums and nullable values. Unknown constraints yield UNVERIFIED on matching statuses. An absent schema permits a clearly labeled status-only check. A mismatched status is always a failure for a completed response.

## Phase 4 investigation

The investigator accepts a failed result in the current session. Qwen chooses the order of inspect_status and inspect_schema through schema-constrained tool calls. Java removes each tool after use and rejects unknown tools, repeated calls and extra arguments. Only derived facts enter the next prompt. A third and final generation can suggest a cause and next check. This read-only loop cannot issue requests to test targets or alter stored observations.

## Phase 5 dashboard and storage

Spring Boot serves a Vite-built React and TypeScript dashboard from the same origin. Lucide supplies bundled icons. Playwright Core drives installed Chrome for the opt-in browser test. The browser imports synthetic contracts, selects a project and an operation, and requests planning or execution. History remembers the operation that ran. Switching projects resets the simulation to the healthy target. Exported reports contain synthetic observations.

Session mode isolates projects and results by browser session. A local access key is optional here. The opt-in PostgreSQL profile uses JDBC and a single shared owner key. It validates the key before API access and rotates the session ID when unlocking. The Projects and RunRepository implementations save JSON records with prepared statements. A project deletion cascades to its runs. The database returns the newest 100 runs per project and does not automatically purge older rows. This local profile does not provide separate accounts or team roles.

## Phase 7 local test boundary

ExecutionService and the [broader API tests](docs/BROADER-APIS.md) share ResponseCheck for completed HTTP responses. It compares the status with a documented expectation and applies SchemaCheck to strict JSON. With a JSON schema, an empty body, wrong media type, duplicate keys, trailing data or malformed JSON produces a failure. Schema mismatches omit the body from stored findings. A 204 must be empty. A missing schema still permits a status-only verdict. A transport error has no completed response and stays outside this check.

The Phase 7 Orders and Reports evaluation server lives under test sources. LocalApis binds a fresh loopback port, owns an in-memory record and ephemeral reader and guest identities, and stops on close. Its client issues at most 24 sequential calls per instance from a closed list, without redirects or proxies. Connection, request and overall waits are bounded at 2, 3 and 4 seconds respectively. Responses are capped at 4,096 bytes. Only the content type and a boolean indicating a Bearer challenge reach the checks from the response headers.

ApiExamples owns the preconditions and labels. BroaderQwenIT sends only fixed scenario descriptions, the HTTP method and documented status numbers to LocalModel. The model cannot choose a host, request body, credential, method or path. Each accepted proposal replays a predeclared example against fresh state. Planner retains the original two-case Items policy.

### Phase 7.1 JWT verification

The Reports test server supports two mutually exclusive bearer modes. The original examples use opaque identities. The JWT tests use a fresh RSA key pair per server and a fixed test clock. Only a predefined sample can be sent. The signed mode checks the signature using the local public key, enforces the RS256 header and validates the local issuer, audience, subject and time window before checking the reader role. It never looks up a key supplied by a token or contract.

The HTTP client records only whether the expected Bearer challenge was present alongside the existing synthetic response evidence. Signing keys and tokens remain in memory. This narrow test profile uses Java's signature implementation and the existing JSON parser. It does not implement login, token issuance for users or a general JWT verifier in the application.

### Dashboard sample checks

ProjectView derives the fixture operation index from Planner policy and documented statuses without changing the stored project. The index is a display hint. ExecutionService still checks authorization independently. An operation without a runnable fixture opens Samples in the dashboard.

The session-scoped project lookup protects `POST /api/projects/{id}/sample?operation=0&expected=201&actual=201`. Send synthetic UTF-8 JSON as `application/octet-stream` with the local write header. ProjectApi bounds the read to 4,097 bytes so ResponseSamples can reject data over 4,096 bytes. It requires a valid operation, an explicit expected response code and a sample status between 100 and 599. ResponseCheck evaluates the supplied body assuming JSON. The endpoint returns a contract pointer and a verdict without echoing the body. This path has no target client, model or run repository.

## Phase 8 controlled Orders workflow

OrderApi creates a dedicated demo project from the bundled [Orders contract](backend/src/main/resources/contracts/orders.yaml) and the fixed OrderPlan. Importing the same YAML cannot create the server-owned scenarios. The Items planner and investigator cannot edit or investigate this workflow. ProjectView supplies the exact steps for review.

OrderReviews keeps one pending review per session. A new review supersedes the previous one. The dashboard displays all attempted writes and requests a separate approval. The server rechecks the project ID, catalog and complete plan before consuming the one-use ticket. It expires after two minutes. The service accepts no destination, custom request fields or URL parameters. The local API guard and optional workspace key still apply. These controls assume a trusted user on the local computer.

ExecutionService shares one permit across Items and Orders. Each approved run creates a new loopback OrderFixture with a random port and a private per-run header. The HTTP client disables redirects and proxies, caps response bodies at 4,096 bytes and bounds connection, request and overall wait per step at 2, 3 and 4 seconds. Steps run serially. OrderRunner checks status and schema, compares the stored values to the intended synthetic state and verifies a final 404. A non-pass blocks subsequent steps. Closing the fixture clears its order and shuts down the listener.

Run history stores the project, run ID, start time, LOCAL_ORDERS target and per-step synthetic evidence. History and export exclude review tickets and the private fixture header. Approval is required again for every run. This workflow cannot execute arbitrary CRUD operations.

## Phase 9 coverage

The dashboard computes coverage from the project catalog and loaded run history. It checks project identity before displaying history and offers a retry when history is unavailable. The calculation filters by environment and matches each finding's contract reference and expected status to a method, path and numeric response. This allows one Orders run to exercise several operations.

Each distinct expectation counts once. The most recent completed finding supplies the verdict, with the last matching finding taking precedence within a run. A 200 received while testing a 404 counts against the 404 expectation. Failed and unverified results remain visible. Blocked, incomplete, quarantined and unmatched findings, execution errors and synthetic samples cannot fill gaps.

The browser exports only the environment, counts, scope, operation numbers, methods, statuses and verdicts. Coverage introduces no new storage, model calls, target permissions or execution routes.

## Phase 10 Orders error responses

The fixed `orders-v2` plan allows at most 13 requests per approval. Only the specific POST that omits required lines must fail request schema validation. All other request bodies must match. At startup, OrderPlan checks that the bundled contract documents every expected status. OrderRunner uses the expected order stored on each successful write or read step to check state independently of the step number.

The fixture rejects the incomplete POST with 400. A valid create follows. A second valid POST uses the same ID with different lines and must return 409. The next GET must still match the original order. After deletion, PUT, PATCH, DELETE and a final GET must return 404. ResponseCheck verifies each expected error against the documented status and Error schema. These results count toward coverage only when the runner receives a response.

Saved `orders-v1` projects retain their original history. Their scenarios cannot authorize the longer plan. The dashboard renders earlier findings from their recorded scenarios and opens the current demo as a separate project through **Try CRUD**.

## Proposed extensions

Keep the six Markdown documents at the root. Add directories only as needed.

```text
backend/
  pom.xml, mvnw, mvnw.cmd, .mvn/
  src/main/java/<base-package>/
    project/       spec/        planning/    workflow/
    safety/        execution/   assertion/   investigation/   reporting/
  src/main/resources/
  src/test/java/<base-package>/fixture/
  src/test/resources/contracts/
frontend/
  src/
```

- Start with one Spring Boot application organized by feature. In-process calls simplify debugging and testing. Shared process privileges limit isolation, so revisit a separate restricted runner before accepting untrusted network workloads.
- Keep Phase 1 observations in memory. They expire with the test run. Use only packages required by each milestone.
- Review stronger isolation and identity requirements before any shared deployment. No hosted provider or cloud deployment is configured.

## Proposed flow

1. The dashboard calls Spring REST controllers. Project owns the environment and permissions. Spec converts uploads into an operation catalog with source locations.
2. Planning produces candidate cases. Workflow coordinates validation, review and bounded tool calls. Safety resolves authorized destinations independently and binds permission to a specific case and environment.
3. Execution rechecks policy and sends only authorized requests. It returns observations. Assertion checks status and schema against sourced expectations. Keep policy blocks, transport errors and unsupported expectations distinct from assertion failures.
4. Investigation reads redacted failures and returns facts linked to evidence, hypotheses and recommendations. Reporting combines them with read-only verdicts. A proposed retry goes through the same controls. No model output changes a recorded result.

## Risks and controls to implement with each capability

| Risk | Boundary and verification |
| --- | --- |
| Malicious uploads or prompt injection | Limit input size, nesting and reference expansion. Disable external file and network references. Treat specification and response text as data. Test that embedded instructions cannot authorize tools. |
| SSRF and unauthorized internal access | Allow only configured scheme, host, port and path. Reject unsafe addresses, verify all DNS answers and bind the connection to a checked address. Disable redirects. Test rejected destinations with a fake transport and zero sends. Only the test harness may target its own fixed loopback fixture. |
| Destructive requests or stale approvals | Restrict methods and operation semantics. Require explicit high-risk approval, invalidate it on edits and enforce test data isolation and cleanup. Test that changed cases are blocked. |
| Resource exhaustion | Cap requests, agent steps, retries, concurrency, response bytes and connect/read/overall time. Test deadlines and oversized responses locally. |
| Secrets and personal data | Resolve scoped credentials at send time from protected configuration. Redact headers, URLs, bodies and errors before logging, storage, model use or display. Test with synthetic markers. Audit actor, case, target ID, policy decision, approval, timing and outcome. |
| False positives and invented causes | Require traceable expectations, separate unknowns from verdicts and test deliberate mismatches. Compare model claims with recorded evidence. |
