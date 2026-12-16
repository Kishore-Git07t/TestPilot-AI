# Progress

2026-12-16 · Phase 1 underway. Next milestone is 1.2, the sample OpenAPI contract.

Statuses apply separately to delivery and learning. **Not Started** means no work recorded. **Learning** means studying the concept. **Practiced** means attempted with an example. **Verified** requires reproducible evidence. **Revisit** flags a gap or changed assumption.

| Milestone | Delivery | Learner | Evidence or next check |
| --- | --- | --- | --- |
| 0A Environment | Verified | Not Started | Local inspection below |
| 0B Plan | Verified | Not Started | ARCHITECTURE.md and ROADMAP.md cover boundaries, dependencies and measurable checks for 1.1–1.6. Decisions pending. |
| 0C–D Documentation | Verified | Not Started | PowerShell checks passed for six nonempty Markdown files, local links, scope and security terms, all five statuses, six Phase 1 milestones and common credential patterns. Manual review confirmed scope separation and no secrets. |
| 1.1 Backend | Verified | Not Started | On Windows, `.\mvnw.cmd --version` reported Maven 3.9.16 and Java 25.0.2. `.\mvnw.cmd -B -ntp test` loaded the Spring Boot 4.2.0 context. One test passed, zero failed, errored or skipped. Mockito emitted a dynamic agent warning. |
| 1.2–1.6 Prototype | Not Started | Not Started | See ROADMAP.md for individual checks |
| 2–6 | Not Started | Not Started | No implementation or learner demonstration recorded |

## Phase 0 inspection before Git initialization

- Get-Location and Get-ChildItem -Force found an empty workspace on E:. Git 2.53.0.windows.1 is available. Git status returned no repository.
- The initial combined sandbox probe stalled. Separate version probes confirmed Java and javac 25.0.2, alternate Java 17.0.12, Node.js 22.19.0 and npm 10.9.3. Get-Command found neither mvn nor mvn.cmd on PATH.
- psql 18.1 is available. Get-Service initially lacked access, then confirmed the PostgreSQL 18 service running on retry. Docker CLI 29.7.2 is available. Database connectivity and Docker engine readiness were not tested.
- No application tests exist. No installations, Git initialization, database changes or external API tests were performed.

For each milestone record date, command or manual check, expected and observed outcomes, limitations and the learner's explanation when demonstrated.
