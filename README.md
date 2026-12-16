# TestPilot AI

Autonomous API Testing and Quality Engineering Platform

TestPilot AI aims to turn an OpenAPI contract into structured tests, execute approved requests and explain failures using recorded evidence. **AI generates. Code executes and verifies. AI investigates.**

## Current state

Phase 0 covers planning and environment inspection only. There is no application, build, database schema or test suite to run. Phase 1 awaits approval.

## Getting oriented

1. Read [Project context](PROJECT_CONTEXT.md) for the intended workflow and MVP.
2. Review [Architecture](ARCHITECTURE.md) for proposals and safety boundaries.
3. Follow the [Roadmap](ROADMAP.md) and check [Progress](PROGRESS.md) for evidence.
4. Read [Agent instructions](AGENTS.md) before changing the workspace.

## Proposed setup

Keep the checkout on E:. For the first backend milestone, use JDK 25, Spring Boot 4.2.0, Spring Web for HTTP endpoints, Spring Boot test support for automated checks and a Maven Wrapper for a consistent build. Git is recommended for version control. Check the local tools from PowerShell with `java --version`, `javac --version` and `git --version`. No installation or configuration is required to read these documents.

The wrapper would download Maven and dependencies on first use. Plan cache locations on E: before that download. No wrapper exists yet. See [Spring Boot system requirements](https://docs.spring.io/spring-boot/system-requirements.html) for compatibility.

Later proposals include React, TypeScript and Vite with Node.js and npm for the dashboard, PostgreSQL with Spring Data JPA for storage and Spring Security for identity and access control. Docker is optional for isolation or deployment. The OpenAPI parser, schema validator, AI provider and orchestration approach remain open.
