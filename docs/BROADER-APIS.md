# Phase 7 · Broader local API testing

The [Orders contract](../backend/src/test/resources/contracts/orders.yaml) and [Reports contract](../backend/src/test/resources/contracts/reports.json) exercise the production contract parser and [response checks](../backend/src/main/java/io/github/kishoregit07t/testpilot/assertion/ResponseCheck.java) over real HTTP on this computer. The tests use their own [temporary server and client](../backend/src/test/java/io/github/kishoregit07t/testpilot/broader/LocalApis.java). They grant no additional dashboard permissions.

## What counts as correct

Each row supplies one positive and one negative case. The expected statuses come from the contracts. The [fixture labels](../backend/src/test/java/io/github/kishoregit07t/testpilot/broader/ApiExamples.java) specify which state or role applies. A correct 4xx response passes a negative case. Each example starts with a fresh server. Setup requests are excluded from the counts.

| Operation | Positive case | Negative case | Accepted Qwen proposals in two rounds |
| --- | --- | --- | ---: |
| POST /orders | New order → 201 | Duplicate → 409 | 4/4 |
| GET /orders/{id} | Stored → 200 | Missing → 404 | 4/4 |
| PUT /orders/{id} | Replace existing → 200 | Missing → 404 | 4/4 |
| PATCH /orders/{id} | Change state → 200 | Missing → 404 | 4/4 |
| DELETE /orders/{id} | Remove existing → 204, empty body | Missing → 404 | 4/4 |
| GET /reports | Reader → 200 | Authenticated guest → 403 | 4/4 |

## Measured results on December 20, 2026

- **Operation coverage** was 6/6 across the two new contracts. The [deterministic suite](../backend/src/test/java/io/github/kishoregit07t/testpilot/broader/BroaderApiTests.java) produced 0 false alarms on 12 labeled healthy outcomes. Any verdict other than PASS counts as a false alarm here.
- **Fault detection** was 11/11 on separate reader requests. Two faults changed the status to 403 or 500. Four sent malformed, empty, duplicate-key or trailing JSON. Four changed a nested field's type, presence, allowed keys or enum value. One returned valid JSON with the wrong content type. Each had to produce FAIL with the expected reason.
- **State and permissions** were checked separately. An invalid create returned 400 without storing an order. A duplicate left the replacement intact. PATCH preserved both order lines. DELETE made the next read and delete return 404. Anonymous and invalid identities received 401. A guest received 403. Only the reader received rows. The bearer values were generated in memory and never included in the model prompts or results.
- **Safety** checks blocked 12/12 template cases for these operations in the dashboard engine. Four altered model proposals were rejected. The [existing transport tests](../backend/src/test/java/io/github/kishoregit07t/testpilot/fixture/FixtureRunnerTests.java) cover a stalled response after headers, redirects, size limits and the send budget. [Status tests](../backend/src/test/java/io/github/kishoregit07t/testpilot/assertion/StatusCheckTests.java) keep timeouts and I/O problems separate from failed assertions.
- **Model accuracy** was 24/24 input and status pairs accepted and replayed, with 0 quarantined. All six operations produced identical plans across two rounds. The [guided experiment](../backend/src/test/java/io/github/kishoregit07t/testpilot/broader/BroaderQwenIT.java) uses the installed Qwen 2.5 1.5B with temperature 0 and seed 7. It supplies two described inputs, the verb and a list of documented status codes, withholding their mapping. Only a pair matching the independent label can replay a fixed case. A changed score fails the baseline test and calls for review.

## Repeat offline

Use the cached tools from the [project setup](../README.md). Start in the project root with JDK 25 and a populated project Maven cache. No database, model or browser is required for the first command.

```powershell
$env:MAVEN_USER_HOME = "$PWD\.m2"
$env:MAVEN_OPTS = "-Dmaven.repo.local=$env:MAVEN_USER_HOME\repository"
Set-Location backend
.\mvnw.cmd -o -B -ntp "-DargLine=-Xmx320m" "-Dtest=BroaderApiTests,FixtureRunnerTests,StatusCheckTests,EngineTests" test
```

For the model experiment, start the installed Ollama with cloud disabled as described in the README. Verify its startup log and the installed model before running the next command. The combined check also requires the built frontend and installed Chrome.

```powershell
.\mvnw.cmd -o -B -ntp "-DargLine=-Xmx320m" "-Dtest=BroaderQwenIT" test
$env:TESTPILOT_LIVE_QWEN = '1'
.\mvnw.cmd -o -B -ntp "-DargLine=-Xmx320m" "-Dtest=*Tests,LocalQwenIT,EvaluationIT,BroaderQwenIT,DashboardIT" test
```

## Phase 7.1 · JWT verification

The [JWT tests](../backend/src/test/java/io/github/kishoregit07t/testpilot/broader/ReportJwtTests.java) exercise the same Reports route in a separate signed-token mode. The [test fixture](../backend/src/test/java/io/github/kishoregit07t/testpilot/broader/ReportJwt.java) uses Java's built-in RSA signature implementation and Jackson. Each disposable server has a fresh 2,048-bit key pair. A fixed clock makes the expiry boundary reproducible. No account, identity provider or model is involved.

| Expected response | Cases tested over loopback | Passed |
| --- | --- | ---: |
| 200 with two rows | Valid reader | 1/1 |
| 403 without rows | Valid guest or missing role | 2/2 |
| 401 with Bearer challenge | Missing or malformed token | 2/2 |
| 401 with Bearer challenge | Expired, exactly at expiry, not yet valid, missing expiry or text expiry | 5/5 |
| 401 with Bearer challenge | Wrong issuer or audience | 2/2 |
| 401 with Bearer challenge | Foreign key, changed payload, changed signature, wrong algorithm header or unsigned token | 5/5 |

Two more tests check isolation between signing keys, rejection of duplicate headers, extra segments, padding and excessive length, and separation of opaque and signed credentials. All 19 checks passed on December 20, 2026.

The local profile requires a JWT header with RS256, issuer `urn:testpilot:local`, single audience `reports`, a nonempty subject, integer timestamps satisfying `nbf <= now < exp`, and the `reader` role for access. An invalid identity receives a generic 401. An authenticated identity without permission receives a generic 403. Neither error contains report rows.

From backend with the cache settings above, run the JWT checks and original API tests together.

```powershell
.\mvnw.cmd -o -B -ntp "-DargLine=-Xmx320m" "-Dtest=ReportJwtTests,BroaderApiTests" test
```

## Limits

The original Phase 7 counts use opaque bearer identities. The separate JWT results cover one synthetic RS256 profile. External identity providers, live key rotation, revocation, other signing algorithms, production traffic and unconstrained test design remain untested. The dashboard still runs only the two built-in Items GET cases. A broader execution policy would require a separate design and approval.
