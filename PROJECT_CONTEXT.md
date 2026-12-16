# TestPilot AI — Autonomous API Testing and Quality Engineering Platform

A portfolio and learning project for building an AI-assisted QA engineer. The product should demonstrate a real loop of planning, tool use, observation and investigation. A generated scenario alone says nothing about a running API.

## Intended workflow

1. A developer creates a project, uploads OpenAPI/Swagger JSON or YAML and configures a separately authorized test environment.
2. Code parses operations, paths, methods, parameters, headers, authentication requirements, request and response schemas and constraints.
3. The model uses that context to propose structured scenarios. Code validates their shape, expectation sources, preconditions and safety. Risky actions need explicit approval.
4. The runner sends permitted HTTP requests and captures status, headers, bounded response data, timing and errors.
5. Deterministic assertions compare observations with documented requirements. Only this component decides pass/fail.
6. The model investigates failures using sanitized evidence. The dashboard shows verified results, confirmed facts, possible causes and suggested next checks separately.

## Test case contract

Each case should carry a case ID, project ID, operation and method, name, description, category, priority, risk, parameters, headers, body, expected status, response schema, assertions with source references, preconditions and approval state. Code owns effective risk and approval. Use credential references only.

Positive cases exercise valid inputs. Negative cases require documented invalid-input behavior. For example, a missing item can be checked against a documented 404. If the contract says nothing about that outcome, flag the expectation for review. A stateful scenario such as duplicate registration needs controlled seed data, isolation and cleanup.

## Scope

**MVP** includes upload and endpoint extraction, AI-generated structured positive and negative cases, safe execution, deterministic contract checks, evidence-based AI failure explanations and a results dashboard. The first prototype uses manual cases to validate the execution path before introducing AI.

**After the core workflow** consider boundary and edge cases, authorized authentication scenarios, project management UI, history, coverage, exports, user authentication and authorization, analytics and source-aware investigation. Keep the prototype local until appropriate access controls exist.

**Deferred until explicitly requested** are GitHub integration, automatic pull request suggestions, regression testing, scheduled testing, CI/CD integration, multiple LLM providers, advanced autonomous debugging and automatic source fixes.

The target is roughly four to six weeks. Prioritize a demonstrable, safe workflow and understanding of its design. Track delivery and learning separately in [Progress](PROGRESS.md).
