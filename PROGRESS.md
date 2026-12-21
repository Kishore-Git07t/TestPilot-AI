# Progress

Verified through Phase 10 for the local workspace. The disposable Orders demo now exercises all 11 documented responses. See the [Items demo](docs/EVALUATION.md) and [broader evaluation](docs/BROADER-APIS.md) for measured scope.

Statuses apply separately to delivery and learning. **Not Started** means no work recorded. **Learning** means studying the concept. **Practiced** means attempted with an example. **Verified** requires reproducible evidence. **Revisit** flags a gap or changed assumption.

| Milestone | Delivery | Learner | Evidence or next check |
| --- | --- | --- | --- |
| 0A Environment | Verified | Not Started | Local inspection below |
| 0B Plan | Verified | Not Started | ARCHITECTURE.md and ROADMAP.md cover boundaries, dependencies and measurable checks for 1.1–1.6. Decisions pending. |
| 0C–D Documentation | Verified | Not Started | PowerShell checks passed for six nonempty Markdown files, local links, scope and security terms, all five statuses, six Phase 1 milestones and common credential patterns. Manual review confirmed scope separation and no secrets. |
| 1.1 Backend | Verified | Not Started | On Windows, `.\mvnw.cmd --version` reported Maven 3.9.16 and Java 25.0.2. `.\mvnw.cmd -B -ntp test` loaded the Spring Boot 4.2.0 context. One test passed, zero failed, errored or skipped. Mockito emitted a dynamic agent warning. |
| 1.2 Sample contract | Verified | Not Started | On 2026-12-16, `.\mvnw.cmd -o -B -ntp test` in backend passed both ItemsContractTests and TestPilotApplicationTests. Zero failures, errors or skips. The existing Mockito warning remains. |
| 1.3 Test-only sample API | Verified | Not Started | On 2026-12-16, `.\mvnw.cmd -o -B -ntp test` in backend passed all four tests with zero failures, errors or skips. The existing Mockito agent warning remains. |
| 1.4 Immutable manual cases | Verified | Not Started | On 2026-12-20, `.\mvnw.cmd -o -B -ntp test` in backend passed all 12 tests, including eight ItemTestCaseTests checks. Zero failures, errors or skips. The existing Mockito agent warning remains. |
| 1.5 Controlled execution | Verified | Not Started | On 2026-12-20, `.\mvnw.cmd -o -B -ntp test` in backend passed 17 tests with no failures, errors or skips. The existing Mockito warning remains. |
| 1.6 Status checks | Verified | Not Started | On 2026-12-20, `.\mvnw.cmd -o -B -ntp test` in backend passed all 22 tests with zero failures, errors or skips. The existing Mockito dynamic agent warning remains. |
| 2 | Verified | Not Started | 2026-12-20 · Offline Maven test with -Dtest=*Tests,LocalQwenIT passed 27 checks, including two live Qwen proposals, malformed and remote references, matching catalogs and quarantine. WorkspaceTests separately passed upload, planning and session isolation. Initial duplicate Ollama start detected the occupied port. Reused the verified cloud-disabled process. |
| 3 | Verified | Not Started | 2026-12-20 · Offline Maven suite passed 30 tests. Checked JSON mismatch and unsupported constraints, status errors, zero-send blocks, redirects, time and byte limits, single-run permit, session history lookup and cross-session denial. |
| 4 | Verified | Not Started | 2026-12-20 · Offline Maven -Dtest=*Tests,LocalQwenIT passed 34 tests. Real local Qwen produced two tool calls and a structured suggestion on a recorded failure. Verified rejected replay, extra parameters and unauthorized tools, excluded raw bodies and unchanged FAIL. |
| 5 | Verified | Not Started | 2026-12-20 · npm run build succeeded. Offline Maven with -Dtest=*Tests,DashboardIT and local Qwen passed 33/33. DatabaseIT separately passed 2/2 on a disposable PostgreSQL 18 cluster. |
| 6 | Verified | Not Started | 2026-12-20 · Offline Maven with *Tests,LocalQwenIT,EvaluationIT,DashboardIT passed 39/39. Packaging passed the default 35/35. Replayed the resulting JAR in headless Chrome. |
| 7.1–7.3 | Verified | Not Started | 2026-12-20 · Two additional local contracts, 6/6 operations exercised, 11/11 faults detected, 0/12 false alarms and 24/24 guided model proposals replayed. |
| 7.1 JWT follow-up | Verified | Not Started | 2026-12-20 · 17 HTTP scenarios and two isolation and input checks passed. |
| 7 dashboard follow-up | Verified | Not Started | 2026-12-20 · Synthetic response checks, dashboard replay and offline package passed. |
| 8.1–8.3 | Verified | Not Started | 2026-12-20–21 · 79/79 package checks, 3/3 separate database checks and a browser replay of the packaged Orders workflow passed. |
| 9.1–9.3 | Verified | Not Started | 2026-12-21 · 7/7 coverage tests, 79/79 package checks and a Chrome replay against the packaged dashboard passed. |
| 10.1–10.3 | Verified | Not Started | 2026-12-21 · 13/13 Orders steps passed, covering 5/5 operations and 11/11 documented responses. Package checks passed 81/81, coverage tests 7/7 and separate PostgreSQL tests 3/3. |

## Phase 10 evidence

- **10.1** The disposable API returned 400 for a POST missing lines. A valid create succeeded. A POST with the same ID and different lines returned 409. The next GET showed the original lines. A separate test rejected a schema-valid overwrite.
- **10.2** After a successful DELETE, PUT, PATCH, DELETE and the final GET each returned 404. The five added cases matched their own contract references and JSON error schemas. For each, a wrong status, missing message, numeric message and extra field failed verification. Two fresh fixtures each refused a fourteenth request.
- **10.3** Chrome reviewed nine write attempts, cancelled without saving a run and completed two separate approved runs at 1,366 px and 390 px. Coverage stayed at 11/11 with zero gaps, including one status-only 204. The replay checked history and both JSON exports. A simulated eight-step history remained readable with 6/11 coverage and no approval button for that plan.

On December 21, backend `.\mvnw.cmd -o -B -ntp "-DargLine=-Xmx320m" "-Dtest=OrderRunnerTests,WorkspaceTests" test` passed 10/10. Frontend offline `npm.cmd run build` and `node --experimental-strip-types --test coverage.test.mjs` passed (7/7 tests). The first package replay stopped at the replacement step because the same title also appeared in the review dialog. Scoping the lookup to the step list fixed it. Backend `.\mvnw.cmd -o -B -ntp "-DargLine=-Xmx320m" "-Dtest=*Tests,DashboardIT" package` then passed 81/81 with zero failures, errors or skips, including the 10 focused tests. Existing Mockito and JsonAssert warnings remain.

Packaged asset names matched the build. A separate `node frontend/smoke.mjs <port>` replay passed against the JAR and the temporary server stopped. PostgreSQL 18 rejected the initial setup using standard input. Retrying with a temporary initialization file succeeded. Offline `.\mvnw.cmd -o -B -ntp "-DargLine=-Xmx320m" "-Dtest=DatabaseIT" test` passed 3/3 on the disposable cluster, including reconnect, execution and retrieval of the 13 findings. The cluster stopped and its directory was removed. All 46 local Markdown file references resolved.

Scope is limited to documented statuses on the built-in fixture. No external API or live model was used. No new dependency, service account or billing activity was required.

## Phase 9 evidence

- **9.1** In frontend, offline `npm.cmd run build` passed. `node --experimental-strip-types --test coverage.test.mjs` passed 7/7. Checks included escaped paths, multiple methods, repeated findings, mismatched statuses, project and environment isolation, excluded findings, unverified results and export contents.
- **9.2** Chrome showed 5/5 operations and 6/11 documented responses after both one and two Orders runs. The five gaps spanned four operations. The 204 pass covered status only. Sample checks on an imported copy left all 11 responses untested. Selecting gaps opened the expected POST 409 and PATCH 404 samples. Filtering Items isolated the simulated failure from the two healthy passes and reopened the run that returned 200 instead of 404. A simulated empty history response disabled reporting until retry restored the results.
- **9.3** In backend, offline `.\mvnw.cmd -o -B -ntp "-DargLine=-Xmx320m" "-Dtest=*Tests,DashboardIT" package` passed 79/79 with no failures, errors or skips. The packaged asset names matched the frontend build. A separate `node frontend/smoke.mjs <port>` replay against the packaged JAR passed at 1,366 px and 390 px. The summary omitted paths, IDs, approval data and response bodies. The temporary server stopped. All 45 local Markdown file references resolved.

Coverage describes only the loaded history (up to 100 runs) and explicit numeric response expectations. Phase 10 subsequently exercised the five Orders gaps. No new API targets were authorized. Live Qwen and PostgreSQL integration checks were outside this dashboard change and were not rerun.

## Phase 8 evidence

- **8.1** Two consecutive disposable servers completed all eight requests each. A ninth send was blocked. The runner rejected a schema-valid response with stale state. The final GET confirmed removal with a documented 404.
- **8.2** Workspace and runner tests rejected an imported copy, cross-session access, a different project, changed scenarios, extra request fields, cancelled, replaced, expired and replayed approvals. The standard Items endpoint cannot dispatch the Orders sequence.
- **8.3** Chrome checked cancellation with no new history, two approved runs, reopening history, JSON export, the shipped state, operation details and Samples. The replay covered 1,366 px and 390 px widths. All eight steps passed on each approved run. The exported JSON contained neither the review ticket nor the private fixture header.

On December 20, offline `npm.cmd run build` succeeded in frontend. Backend `.\mvnw.cmd -o -B -ntp "-DargLine=-Xmx320m" "-Dtest=OrderRunnerTests,WorkspaceTests" test` passed 8/8. The first combined run failed one browser check because it selected three request-body headings. Scoping it to the expanded step fixed the replay. After improving the mobile selector, `.\mvnw.cmd -o -B -ntp "-DargLine=-Xmx320m" "-Dtest=*Tests,DashboardIT" package` passed 79/79 with zero failures, errors or skips. These totals overlap. The existing Mockito agent and JsonAssert deprecation warnings remain.

On December 21, the offline `-Dtest=DatabaseIT` run passed 3/3 using a disposable PostgreSQL 18 cluster. It verified the Orders plan after reconnect, run retrieval and cascading deletion. The temporary cluster was stopped and removed. ZIP inspection confirmed the current dashboard assets, Orders contract and fixture, with the Reports and JWT fixtures excluded. A separate `node frontend/smoke.mjs <port>` replay against the packaged JAR passed and the temporary dashboard stopped. All 45 local Markdown file references resolved.

This phase uses fixed synthetic inputs and one loopback target per run. Live Qwen checks were outside this deterministic workflow. No new dependencies, cloud services or external API targets were used.

## Phase 7 dashboard follow-up evidence

On 2026-12-20, `npm.cmd run build` in frontend succeeded in offline mode. The initial focused Spring and Chrome run passed 3/3 using `-Dtest=WorkspaceTests,DashboardIT`. After adding a protected-operation test, `.\mvnw.cmd -o -B -ntp "-DargLine=-Xmx320m" "-Dtest=*Tests,DashboardIT" package` in backend passed 74/74 with no failures, errors or skips. Live model and PostgreSQL integration tests were excluded.

The Samples tab checked an imported Orders contract in Chrome at 390 and 1,366 pixels. Tests covered status mismatches, empty 204 responses, invalid codes, clearing results, changing operations and an unchanged run history. Backend checks included project isolation, write-header enforcement, UTF-8 validation, the 4,096-byte boundary, malformed JSON, unsupported constraints and omission of sample bodies from results. Samples provide no evidence that an API is running.

The focused run reproduced a Surefire warning from child-process output. DashboardIT now discards the browser script's standard output and retains its error stream and exit status. Four stale generated bundles were moved out of the local package input. The repeated package run passed 74/74. ZIP inspection confirmed the current JavaScript and CSS bundles, ResponseSamples and ProjectView with no test fixtures. All 43 local Markdown links resolved. The existing JsonAssert deprecation warning remains.

## Phase 7.1 JWT follow-up evidence

The [JWT results](docs/BROADER-APIS.md) cover a single local RS256 profile. The reader received 200, both authenticated cases lacking permission received 403, and all 14 invalid identities received 401 with a Bearer challenge. The original opaque bearer fixtures still passed. No production permissions changed.

From backend on 2026-12-20, `.\mvnw.cmd -o -B -ntp "-DargLine=-Xmx320m" "-Dtest=ReportJwtTests,BroaderApiTests" test` passed 36/36. The overlapping default suite in `.\mvnw.cmd -o -B -ntp "-DargLine=-Xmx320m" package` passed 71/71. Both runs had zero failures, errors or skips. The compiler still warns about deprecated JsonAssert in ItemsFixtureTests. No model, database, browser or external identity provider was used for this follow-up.

PowerShell inspection confirmed that the packaged JAR excludes the JWT fixture and contracts. A pattern scan of the two JWT Surefire reports found no compact JWTs, bearer credentials or private key markers. The local cache had no Spring Security JWT library. The test fixture uses JDK signatures and existing Jackson without new dependencies.

## Phase 7 evidence

On 2026-12-20 the combined command below passed **57/57** with no errors, failures or skips, including the Chrome dashboard and installed Qwen with cloud disabled. The offline package command passed **52/52** default tests. These totals overlap. PostgreSQL was outside this check. Commands ran from backend with the project cache and TESTPILOT_LIVE_QWEN=1 for the combined run.

```powershell
.\mvnw.cmd -o -B -ntp "-DargLine=-Xmx320m" "-Dtest=*Tests,LocalQwenIT,EvaluationIT,BroaderQwenIT,DashboardIT" test
.\mvnw.cmd -o -B -ntp "-DargLine=-Xmx320m" package
```

- **7.1** The YAML Orders and JSON Reports fixtures exercised all six operations with temporary local HTTP servers. Read-back confirmed persistent updates within a test, duplicate rejection, preserved lines after PATCH, deletion and isolation. Missing and invalid identities returned 401, a guest received 403 and a reader received 200.
- **7.2** The shared ResponseCheck caught all 11 labeled faults. The original runner passed stalled-body, size and redirect checks. All 12 new dashboard template cases were blocked. A PowerShell ZIP inspection found ResponseCheck in the packaged JAR and no Phase 7 fixture classes or contracts.
- **7.3** Two Qwen rounds yielded one distinct plan per operation. All 24 proposed input/status pairs matched their labels and replayed. Four manually altered suggestions failed validation. The evaluation covers fixed preconditions and opaque test identities. It does not establish general API reliability or JWT support.

The first two sandboxed Java launchers stalled before Maven output and were stopped. The offline retry outside that sandbox passed 24/24 focused tests before the final proposal rejection check was added. The combined run emitted a Surefire native stream warning from the browser's “Dashboard replay passed” message. The existing Mockito agent and deprecated JsonAssert warnings remain. No new dependencies, model downloads or external API targets were needed. The temporary model listener was closed after verification.

## Phase 6 evidence

Three local generations yielded 6/6 supported proposals and one distinct plan. On the small labeled fixture, 6/6 injected faults were detected and 0/12 clean observations raised alarms. One of three catalog operations was eligible and exercised. All four off-policy cases were blocked. The model received documented status options without being given the correct mapping. See [EvaluationIT](backend/src/test/java/io/github/kishoregit07t/testpilot/EvaluationIT.java) for the labels and denominators.

Review identified that unsupported media could look like a missing schema and repeated local schema references could multiply retained data. Added media checks, catalog limits and regression tests. The test-only Mockito dynamic agent warning remains. Results do not establish general coverage of arbitrary APIs.

## Phase 5 evidence

Headless Chrome tested the healthy and defect targets, model-generated cases, an investigation, history, JSON download, import, project removal and a 390 px viewport. The initial replay found that the defect target carried over to a different project. Project selection now resets it. The temporary Ollama process had stopped before a rerun and was restarted with cloud disabled.

The database tests checked unauthorized access, recovery after restarting Spring, retrieval by project and run ID, denial across projects and cascading deletion. The initial setup rejected a password via stdin and a command name conflicted with an Oracle utility. The successful setup used a short-lived private input file and PostgreSQL's explicit createdb executable. The isolated cluster was removed afterward.

## Milestone 1.6 evidence

From backend, `.\mvnw.cmd -o -B -ntp "-Dtest=PhaseOneTests,StatusCheckTests" test` passed all five focused tests. The end-to-end run sent two GETs to the temporary fixture. The remaining tests supplied synthetic observations without making requests.

| Case or simulated outcome | Expected status | Actual status | Verified verdict |
| --- | --- | --- | --- |
| item-found | 200 | 200 | PASS |
| item-missing | 404 | 404 | PASS |
| Deliberate mismatch for item-missing | 404 | 200 | FAIL |
| Timeout or I/O error | 404 | Unavailable | EXECUTION_ERROR |
| Blocked case | 404 | Unavailable | BLOCKED |

The mismatch test passed because the status check correctly reported FAIL. The [demo instructions](README.md) reproduce the two real observations. The prototype verifies status only and accepts no external targets.

## Milestone 1.5 evidence

From backend, `.\mvnw.cmd -o -B -ntp "-Dtest=FixtureRunnerTests,ItemsFixtureTests" test` passed seven focused tests. The two approved requests produced 200 and 404 with the expected JSON content type, bodies and positive elapsed times. A changed path produced zero requests. A repeated case and a redirect produced no additional requests. A stalled body timed out after headers. A chunked body of 4,096 bytes succeeded and 4,097 bytes yielded IO_ERROR.

## Milestone 1.4 evidence

The immutable list contains `item-found` (GET item 1, expected 200) and `item-missing` (GET item 2, expected 404). Both source references resolved to the corresponding response in items.yaml. Tests rejected list mutation, a blank ID, absent or mismatched references, an undocumented status and POST. The cases carry no target URL.

## Milestone 1.3 evidence

ItemsFixtureTests sent real GETs to a temporary loopback listener with proxies and redirects disabled. Both responses matched the examples below in status, JSON content type and body. A separate test connected while the fixture was open and confirmed a new connection failed with ConnectException after close. This verifies the controlled fixture only. The general execution engine is still pending.

## Milestone 1.2 evidence

[items.yaml](backend/src/test/resources/contracts/items.yaml) declares a required integer path parameter for `GET /items/{id}`. The test checks the two JSON examples against the expected values and schema fields. This is a focused fixture check, not general OpenAPI validation. No HTTP requests were made by the tests.

| Planned fixture request | Response in the contract | Required fields and example values |
| --- | --- | --- |
| GET /items/1 | 200 application/json | id (integer) = 1, name (string) = "Notebook" |
| GET /items/2 | 404 application/json | message (string) = "Item not found" |

On 2026-12-16 portable GitHub CLI 2.107.0 read Issue #1, posted a [bridge check](https://github.com/Kishore-Git07t/TestPilot-AI/issues/1#issuecomment-7759635614) and confirmed it by reading the comments again. The CLI is local to this workspace and requires authentication.

## Phase 0 inspection before Git initialization

- Get-Location and Get-ChildItem -Force found an empty workspace on E:. Git 2.53.0.windows.1 is available. Git status returned no repository.
- The initial combined sandbox probe stalled. Separate version probes confirmed Java and javac 25.0.2, alternate Java 17.0.12, Node.js 22.19.0 and npm 10.9.3. Get-Command found neither mvn nor mvn.cmd on PATH.
- psql 18.1 is available. Get-Service initially lacked access, then confirmed the PostgreSQL 18 service running on retry. Docker CLI 29.7.2 is available. Database connectivity and Docker engine readiness were not tested.
- No application tests exist. No installations, Git initialization, database changes or external API tests were performed.

For each milestone record date, command or manual check, expected and observed outcomes, limitations and the learner's explanation when demonstrated.
