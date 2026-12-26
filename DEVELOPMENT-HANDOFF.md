# Foundry Development Handoff

This document records the decisions, work completed, current state, and roadmap for Foundry. It is both a project history and a continuation guide.

## Working agreement

Klay is the developer. Codex acts as technical lead, instructor, and reviewer. The learning goal is independent development.

- Klay writes and edits application code, runs commands, and manages Git unless he explicitly asks Codex to implement or run a task.
- Codex explains concepts, provides staged guidance, reviews code, and helps debug.
- Use short tickets, acceptance criteria, tests, code review, commits, and pull requests as the learning workflow.
- Keep explanations practical and tied to Foundry.
- Use Java 27, Angular 22, SCSS, and MariaDB. IntelliJ IDEA is the IDE.
- The Spring book is a reference for teaching style. No particular edition or reading assignment is required.

## Product

Foundry is a business-management application for a small 3D-printing shop. The shop prints, finishes, paints, lists, sells, packs, and ships products through marketplaces and direct sales.

Planned business capabilities include:

- Product designs and physical inventory items
- Materials and production tracking
- Print plans and finishing status
- Marketplace listings and order fulfillment
- Shipping, expenses, revenue, and profit reporting
- A useful dashboard

A product design is distinct from a physical item. Several individually produced items may share a design while having different cost and production status.

Marketplace synchronization and persistent business data are future work. The current Angular application displays sample data.

## Technology decisions

| Area | Choice |
| --- | --- |
| Java | JDK 27 |
| Backend | Spring Boot 4.2.1, Spring MVC, Maven Wrapper |
| Frontend | Angular 22, TypeScript, RxJS, Vitest |
| Styling | SCSS, CSS Grid, Flexbox |
| Database | MariaDB 12.3.4 installed locally |
| IDE | IntelliJ IDEA |
| Source control | Git and GitHub |
| GitHub project | Foundry Development |

MariaDB persistence has not been added yet. The frontend does not call the backend API yet.

## Repository and Git workflow

Repository: https://github.com/klaywork2005/foundry

Main branch is `main`. Feature work uses branches named like `feature/FND-002-production-cost-calculator`. The usual flow is create a ticket, branch from current main, implement and test, inspect the staged diff, commit with a Conventional Commit message, push, open a pull request, review, merge, close the issue, then clean up merged branches.

The local checkout was last observed on `feature/FND-002-production-cost-calculator`, based on commit `4d831c6`. Setup and documentation PRs are merged. FND-001 and FND-015 are closed and marked Done in the project board. FND-002 is in progress as GitHub issue #5.

Files changed for FND-002 have staged skeleton versions. Git status showed `AM` for calculator, service, and material test files, meaning an earlier skeleton is staged and later work is unstaged. Electricity tests and service tests are untracked. Before committing, stage the final versions and review `git diff --cached`.

## Completed history

### Handoff and course planning

- Read the supplied Foundry/Codex handoff and reproduced both conversations in separate Markdown files, with a combined transcript.
- Established Foundry as a two-week internship-style learning project with tickets, GitHub issues and project board, branches, tests, reviews, and pull requests.

### Environment and tools

- Confirmed Java JDK 27.0.1.1, Node 26.13.1, npm 12.2.3, Git 2.56.1, Maven 3.10.3, GitHub CLI 2.108.0, Angular CLI 22.3.2, and MariaDB 12.3.4.
- GitHub CLI and MariaDB PATH setup was discussed.
- IntelliJ is the chosen IDE.
- Repository is at `C:\Users\kgb\IdeaProjects\foundry`.

### FND-001 — Full-stack initialization

- Created private GitHub repository and cloned it.
- Added Spring Boot backend, Java 27, Maven Wrapper, Spring Web MVC, and the initial context test.
- Initialized Angular 22 with strict TypeScript, standalone components, routing, and SCSS.
- Added dashboard and order page visual layouts.
- Root README now documents prerequisites, startup, tests, build, architecture, current sample-data behavior, and future work.
- FND-001 is closed and marked Done.

### FND-015 — Angular components and navigation

- Extracted the sidebar and dashboard components.
- Added order list, new order, detail, packing-slip, print-plan, and shipment components.
- Added routes, dynamic order IDs, active navigation, unknown-route redirect, and order-not-found handling.
- Order #1048 has complete sample fulfillment details. Other sample orders show summary data.
- Actions such as saving, syncing, printing, and confirming shipment remain disabled because their business behavior is not implemented.
- Verified 16 frontend tests, production build, and 59 browser checks across seven page routes and six widths.
- PR #3 merged. FND-015 is closed and marked Done.

### FND-002 — Production cost calculator

- Created issue #5 and branch `feature/FND-002-production-cost-calculator`.
- Implemented stateless `MaterialCostCalculator` with grams-to-kilograms conversion, null/negative validation, and precise `BigDecimal` arithmetic.
- Added 10 material calculator tests.
- Implemented stateless `ElectricityCostCalculator` with watts-to-kilowatts conversion, fractional-hour calculation, and null/negative validation.
- Added 13 electricity calculator parameterized tests.
- Implemented `ProductionCostService` using constructor injection. It adds material and electricity costs and rounds the final sum to two decimal places with `RoundingMode.HALF_UP`.
- Added 9 plain Java service tests.
- Added Spring `@Component` to both calculators and `@Service` to the service.
- Added an integration test that gets the service from `ApplicationContext`, verifies singleton identity, and checks the example total.
- The most recent Maven result was 34 passing tests: 1 app context test, 10 material, 13 electricity, 9 service unit cases, and 1 Spring integration test.

## Current backend shape

```text
backend/src/main/java/com/foundry/backend/
├── BackendApplication.java
├── calculator/
│   ├── MaterialCostCalculator.java
│   └── ElectricityCostCalculator.java
└── service/
    └── ProductionCostService.java

backend/src/test/java/com/foundry/backend/
├── BackendApplicationTests.java
├── calculator/
│   ├── MaterialCostCalculatorTest.java
│   └── ElectricityCostCalculatorTest.java
└── service/
    ├── ProductionCostServiceTest.java
    └── ProductionCostServiceIntegrationTest.java
```

## Spring concepts covered

- Spring Boot and Spring Framework roles
- Maven POM, dependency scopes, starters, transitive dependencies, Maven Wrapper
- Spring application startup, embedded Tomcat, and `@SpringBootApplication`
- Java interfaces and objects as the basis for later design work
- `BigDecimal` precision and `compareTo`
- Input validation and unchecked `IllegalArgumentException`
- Unit versus Spring integration tests
- Inversion of Control and constructor dependency injection
- `@Component`, `@Service`, component scanning, `ApplicationContext`
- Default singleton scope and stateless beans

## Remaining application roadmap

The roadmap is intentionally iterative. Two-week estimates from the original plan are course targets, not a promise that every item becomes production quality in that period.

### FND-002 — Finish Spring dependency injection lessons

1. Explain and experiment with `@Configuration` and `@Bean`.
2. Add a configuration class that explicitly creates at least one bean and compare it with component scanning.
3. Cover interfaces and alternate implementations.
4. Demonstrate `@Primary` and `@Qualifier`.
5. Add labor, painting, and packaging calculators and tests.
6. Extend the service to combine all cost inputs and round only the final total.
7. Review and commit the completed ticket, then open and merge its PR.

### FND-003 — MariaDB and schema design

- Define database and local setup approach.
- Design product, physical inventory, material, production, marketplace, and order data.
- Learn SQL joins, constraints, indexes, and transactions.
- Add Spring Data JPA, MariaDB JDBC driver, and Flyway migrations.
- Keep secrets outside Git and document local setup.
- Add repository and persistence tests.

### FND-004 — Product and inventory persistence

- Add JPA entities and repositories.
- Model products separately from produced physical items.
- Add CRUD operations with migrations and tests.

### FND-005 — Business services and REST API

- Add service rules and REST controllers.
- Define request/response DTOs.
- Add API behavior and integration tests.

### FND-006 — Validation and error handling

- Validate requests.
- Return clear HTTP errors with consistent response shape.
- Test invalid input and not-found cases.

### FND-007 — Angular API integration

- Configure Angular HTTP client.
- Add typed models and API services.
- Replace sample product/order content incrementally with backend data.
- Add loading, empty, error, and success states.

### FND-008 — Inventory and production tracking

- Track each physical item through print, cleanup, assembly, priming, painting, and availability.
- Track materials used and production costs.
- Test state transitions and invalid transitions.

### FND-009 — Orders and fulfillment

- Represent marketplace and direct orders.
- Track order items, shipment state, and fulfillment details.
- Link order actions to real application behavior.

### FND-010 — Authentication and authorization

- Add Spring Security appropriate for a private business app.
- Protect backend endpoints and test access rules.

### FND-011 — Angular forms and authenticated navigation

- Add validated reactive forms and authentication-aware routing.
- Replace disabled form actions with tested behavior.

### FND-012 — Dashboard and reporting

- Calculate order counts, inventory summaries, revenue, cost, and profit.
- Validate reporting queries against known test data.

### FND-013 — Integration testing and CI

- Add backend and frontend GitHub Actions.
- Run Maven and npm checks on pull requests.
- Use reproducible dependency installation.

### FND-014 — Configuration and monitoring

- Externalize environment-specific configuration.
- Add health and application monitoring.
- Package and document local/deployment workflows.

### Later backlog

- Marketplace API integrations where supported.
- Import/export and reconciliation.
- Restock reminders.
- More detailed analytics.
- Deployment and backup strategy.
- Accessibility and usability refinements.

## Immediate continuation

The next lesson is `@Configuration` and `@Bean`. Explain that component scanning discovers annotated classes, while configuration methods explicitly register objects. Use a small Foundry example, inspect the existing bean graph, add a focused test proving the configured bean is present, and run Maven tests. Keep Klay in the developer role and have him perform the exercise unless he explicitly asks Codex to implement it.

Before the next commit, stage the completed calculator, service, and test files, inspect staged changes, and commit FND-002 with a clear message. Do not push or merge unless requested.

