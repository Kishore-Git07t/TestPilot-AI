# Architecture

## Established requirements

The project brief fixes the separation of responsibilities. **AI generates. Code executes and verifies. AI investigates.** The model can propose tool calls and explain evidence. Trusted code owns parsing, permissions, HTTP, captured observations, verdicts, persistence and audit. No implementation choices have been approved yet.

## Proposed layout and decisions awaiting approval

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
- Propose JDK 25 LTS and Spring Boot 4.2.0 with Maven 3.9.x pinned via wrapper. The installed JDK fits [Boot's Java 17–27 range and Maven 3.6.3+ requirement](https://docs.spring.io/spring-boot/system-requirements.html). Confirm the exact Maven release and cache paths before bootstrapping.
- Use a test-only local fixture, Java HTTP client and in-memory cases for Phase 1. This avoids external dependencies at runtime but loses state between runs. Use only packages required by each milestone.
- Later, consider PostgreSQL repositories within each owning module, React/TypeScript/Vite and an isolated runner. Review storage, authentication and deployment before adoption. Discuss OpenAI and Anthropic, structured output reliability, data handling, cost and direct tool calls versus a framework before selecting either provider or framework.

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
