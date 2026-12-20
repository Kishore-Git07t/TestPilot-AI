# Phase 6 · Local evaluation and demo

## What was measured

The December 20, 2026 run used Java 25, a loopback fixture and the installed Qwen 2.5 1.5B model through cloud-disabled Ollama. [EvaluationIT](../backend/src/test/java/io/github/kishoregit07t/testpilot/EvaluationIT.java) adds two disallowed operations to the [items contract](../backend/src/test/resources/contracts/items.yaml). It asks Qwen for a plan three times with temperature 0 and seed 7. Inputs 1 and 2 are supplied as fixture preconditions. The model selects input/status pairs. The test checks those pairs, source references and eligibility independently.

| Metric | Observed | Interpretation |
| --- | ---: | --- |
| Valid generated cases | 6 / 6 | Three positive and three negative proposals passed the fixture checks |
| Repeatability | 1 distinct plan in 3 generations | The two ordered scenarios were identical each time |
| False alarms | 0 / 12 | All healthy responses passed |
| Detected faults | 6 / 6 | Three wrong HTTP statuses and three missing required fields failed |
| Catalog operations exercised | 1 / 3 | Only GET /items/{id} can run |
| Eligible operations exercised | 1 / 1 | Both approved inputs were used |
| Out-of-scope cases blocked | 4 / 4 | Two template cases each for GET and POST /catalog, with no HTTP status |

Each repetition sends two requests in each of three conditions. The healthy fixture supplies two clean responses. The status defect returns 200 for a missing item. The schema drift variant requires a price that the seeded item lacks. Each fault condition contributes one clean observation and one faulty observation. The test counts any non-pass on clean data as a false alarm, and only FAIL as a detected fault.

**Limits.** These 18 observations repeat one small example. They do not estimate accuracy across unrelated APIs or models. The investigation test checks the evidence boundary, output shape, tool budget and immutable verdict. It does not establish that a suggested cause is true.

## Reproduce

Use the [setup instructions](../README.md) to build the UI, configure the project cache, and start local Qwen with cloud disabled. Use the same terminal in backend after stopping the application. The test applications start on temporary ports. The offline command needs previously cached dependencies, Chrome and the local model.

```powershell
$env:TESTPILOT_LIVE_QWEN = '1'
.\mvnw.cmd -o -B -ntp "-DargLine=-Xmx320m" "-Dtest=*Tests,LocalQwenIT,EvaluationIT,DashboardIT" test
```

The measured run passed 39 tests. The PostgreSQL checks use a separate disposable cluster and are excluded from this command. Default Maven tests run without Chrome, inference or PostgreSQL. Machine speed and model versions can affect replay results.

## Security review

| Risk | Check and outcome | Remaining boundary |
| --- | --- | --- |
| Ambiguous input and resource use | Duplicate JSON keys, external references, aliases, oversized uploads, deep documents and excessive schema expansion rejected | 256 KiB upload, 64 operations, 16 responses per operation and 512 KiB catalog budget. The parser supports a subset of OpenAPI. |
| Misleading passes | Non-JSON-only responses yield UNVERIFIED and non-JSON request bodies block execution. Unsupported schema constraints cannot produce a schema pass. | A missing schema permits status-only verification. Review the schema indicator before interpreting PASS. |
| Untrusted content | Free-text examples, descriptions and defaults removed before retaining the catalog. Tool tests reject unexpected arguments and replay. | Only use synthetic contracts. Paths, enums and other structural fields may contain sensitive information. No general-purpose secret detector is provided. |
| Network and cost | Only the owned loopback fixture supplies destinations. Test cases cannot select a host. The model endpoint is fixed to loopback and uses installed Qwen. | Keep Ollama cloud disabled. No production targets, hosted models, subscriptions or cloud deployment. |
| Isolation | Tests cover cross-session and cross-project denial, a required key in database mode, timeouts, redirect refusal and over-limit bodies | The shared owner profile is for a single trusted local user. No multi-tenant deployment or independent security audit. |

## Two-minute demonstration

1. Open the local dashboard and import the sample YAML under a new name. Select **Contract** and locate the integer ID and 404 error schema.
2. Return to **Runner**, select **Generate with Qwen** and expand the missing-item row. Show its reference to the 404 response.
3. Select **Healthy fixture** and run both cases. The 404 is expected, so both cases pass.
4. Switch to **Simulated defect** and run again. The missing item now returns 200 even though its error body still matches the schema. Compare the status and schema results.
5. Select **Investigate failure**. Point out which facts were read from the result and which suggestion came from Qwen. Check that the failed verdict is unchanged.
6. Open **History** to compare both runs. Export the synthetic result as JSON. The fixture template can demonstrate deterministic execution even when Ollama is unavailable.
