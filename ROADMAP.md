# Roadmap

Aim for four to six weeks. The sequence follows dependencies, with optional product features scheduled separately if needed. Each row requires recorded evidence in [Progress](PROGRESS.md). Phase 1 requires user approval. Later phases depend on the previous phase's core checks.

## Phase 0 — Preparation

Inspect the workspace and toolchain, document scope and boundaries, and verify six root documents, links, security coverage, acceptance criteria and absence of secrets. No application initialization.

## Phase 1 — Foundation and prototype

| ID | Depends on | Deliverable and acceptance criteria | Verification |
| --- | --- | --- | --- |
| 1.1 | Approved baseline | Minimal Spring Web backend, Maven Wrapper and one context-load test. No database, AI or frontend. | From backend run `.\mvnw.cmd --version` and `.\mvnw.cmd test`. Confirm selected JDK, build success and at least one test with zero failures, errors or skips. |
| 1.2 | 1.1 | Write a tiny OpenAPI contract for GET /items/{id} with an integer path parameter, 200 item and 404 error schemas. | Trace both examples to status, required fields and types in the document. Record the mapping. |
| 1.3 | 1.2 | Test-only sample API on ephemeral loopback with one seeded item. | Integration test a known and missing ID. Check 200 and 404, example bodies and server teardown. |
| 1.4 | 1.2 | Two immutable manual cases with IDs, inputs, expected statuses and contract references. | Unit tests accept both cases and reject a missing source or unsupported method. |
| 1.5 | 1.3, 1.4 | Send only those GETs to the harness-owned fixture. Disable redirects, bound time and body size. Capture status, headers, body, elapsed time and errors. | Verify two observations, a simulated timeout and zero sends for a disallowed target. |
| 1.6 | 1.5 | Pure status comparison with expected and actual values. | Run both cases successfully. Inject a mismatched observation in a unit test and assert a failure verdict. Confirm timeout stays an execution error. Run the full suite. |

Learning checkpoint — explain how the contract, case, observation and verdict differ, and why the fixture is test-only.

## Later phases

| Phase and dependency | Milestones | Acceptance and verification |
| --- | --- | --- |
| 2 — API understanding and generation, after 1.6 | 2.1 Upload and parse JSON/YAML. 2.2 Extract operations and schemas. 2.3 After provider discussion, generate, validate and retain cases in memory. | Equivalent fixtures yield the same operation catalog. Reject malformed and remote references. Demonstrate one positive and one negative proposal with sources. Quarantine an unsupported expectation. |
| 3 — Testing engine, after 2 | 3.1 Enforce environment policy and limits. 3.2 Capture HTTP evidence and evaluate status and schema. 3.3 Retain results through a repository interface. | Run local allow/deny, timeout, redirect, size and concurrency tests. Verify invalid schema fails and blocked calls never send. Retrieve a result by ID during the session. |
| 4 — Agent and investigation, after 3 | 4.1 Add a bounded tool loop. 4.2 Investigate a recorded failure. | Replay a controlled failure. Confirm step limit, rejected unauthorized calls, redacted evidence and separate facts and hypotheses. Original verdict must remain unchanged. |
| 5 — Product, after 4 | 5.1 Integrate dashboard to finish MVP. 5.2 Consider PostgreSQL, projects, history, access controls, analytics, reports and optional Docker after core verification. | Demo upload through verified results and investigation on a controlled target. For storage, check restart recovery. For access controls, verify cross-project denial before shared use. |
| 6 — Evaluation, after core dashboard | 6.1 Review reliability, edge cases and security. 6.2 Prepare architecture diagrams, docs and demo. | On a labeled fixture set report valid generated cases, false positives, covered operations and repeatability with counts and denominators. Record security findings and replay demo from setup notes. |
| 7 — Broader local API testing, after 6 | 7.1 Exercise stateful Orders and protected Reports over loopback. 7.2 Check nested data, bad responses, transport limits and authorization. 7.3 Score local Qwen proposals across both contracts. | Replay positive and negative cases per operation. Verify read-back after writes, isolation, denied access, fault detection, timeouts and dashboard blocks. Report proposal accuracy, repeatability and scope in the [local evaluation](docs/BROADER-APIS.md). |

**Phase 7.1 JWT follow-up** extends the protected Reports checks. Verify signed reader access, reject invalid identities with 401, deny valid identities lacking permission with 403, and confirm key isolation. Keep JWTs and keys out of the application artifact, reports and model context.

**Phase 7 dashboard follow-up** makes imported contracts useful without target access. Check synthetic response samples against explicit status codes and JSON schemas. Verify session isolation, input limits, separate run history and mobile layout.

## Phase 8 — Controlled CRUD in the dashboard

| Milestone | Verification |
| --- | --- |
| 8.1 Disposable Orders API | Create, replace, patch and delete one synthetic order. Verify stored values after every write, including a final 404. |
| 8.2 Approval and isolation | Keep imported contracts outside the write path. Reject expired, replayed, changed or cross-session reviews. Bound requests and release the local server. |
| 8.3 Dashboard and evidence | Exercise review, cancellation, repeated runs, history and JSON export in Chrome at desktop and mobile widths. |

## Phase 9 — API coverage from local history

| Milestone | Verification |
| --- | --- |
| 9.1 Count contract checks | Match findings to operations and expected numeric statuses. Count repeats once and keep failures distinct from untested responses. |
| 9.2 Explore coverage | Filter by environment or untested responses, reopen run evidence and try a synthetic sample for a gap. Handle missing history without showing misleading totals. |
| 9.3 Export and verify | Check the summary for sensitive data and replay the dashboard at desktop and mobile widths. |

## Phase 10 — Complete local Orders response coverage

| Milestone | Verification |
| --- | --- |
| 10.1 Invalid and duplicate orders | Verify POST 400 for missing lines and 409 for a duplicate ID. Confirm the valid order keeps its original lines. |
| 10.2 Writes after deletion | Verify PUT, PATCH and DELETE each return 404 with the documented JSON error. Confirm the order remains absent. |
| 10.3 Review and evidence | Check approval, cancellation, history, export, saved runs and the 13-request limit. Verify all 11 documented responses across five operations in the dashboard. |

Deferred work in [Project context](PROJECT_CONTEXT.md) requires a separate request.
