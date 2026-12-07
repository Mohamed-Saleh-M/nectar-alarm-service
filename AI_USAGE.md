# AI Usage Note

## Tools Used
- **Antigravity AI Agent (Gemini)**: Used interactively for architecture planning, Spring Boot 4.2 / Java 25 project bootstrapping, Flyway SQL migrations, domain modeling, unit/integration test generation, the static dashboard, and the Python simulator.

## Where AI Helped Most
1. **Boilerplate & Multi-Layer Consistency**: Rapidly scaffolding clean JPA entities, Flyway `V1`/`V2` migrations, DTO Java `record`s, and `springdoc-openapi` annotations while keeping column names, constraints, and API contracts aligned.
2. **Test Matrix Coverage**: Drafting thorough unit and `MockMvc` integration tests covering edge cases such as GST (`UTC+4`) → UTC conversion, hex validation, out-of-order readings interrupting a 5-minute breach window, and forward-only CMMS state transitions.
3. **Zero-Dependency Tooling & Iterative UI Flow**: Writing a zero-build static multi-page dashboard (`login.html` → `facilities.html` → `facility.html` sharing `app.css` and `api.js`), live rule configuration UI (`POST /rules`, `PATCH /rules/{id}`), facility summary endpoint (`GET /buildings`), and a stdlib-only Python HTTP/MQTT simulator.

## Where Human Review, Corrections & Verification Were Required
1. **Spring Boot 4.x / Jackson 3 Compatibility**: Spring Boot 4.2 migrated starters (`spring-boot-starter-webmvc`, `spring-boot-starter-flyway`, `spring-boot-starter-webmvc-test`) and moved Jackson to `tools.jackson.*` (`JsonNode.asString()` / `isString()`). We explicitly verified dependency compatibility and fixed package imports before writing converters.
2. **Portable JPA Queries vs. PostgreSQL DDL**: `V1__init_schema.sql` uses PostgreSQL-specific partial unique indexes and `VALUES` joins, whereas H2 test runs use JPA DDL. We adjusted `ReadingRepository.findLatestPerMetric` to use portable JPQL instead of PostgreSQL-only `DISTINCT ON`, and seeded `ApiIntegrationTest` via `EntityManager` + `TransactionTemplate` rather than introducing unused repository interfaces.
3. **Out-of-Order & Timestamp Semantics**: Reviewed and refined `RulesEngineService` so duration checks (`>= 300s`) use device `reading_timestamp` ordering and walk backward to the most recent normal reading, while `raised_at` / `cleared_at` use the service UTC `Clock` so `cleared_at >= raised_at` holds even for replayed historical timestamps.
4. **Secret Hygiene**: Verified `.env` exclusion in `.gitignore` and ensured zero hardcoded passwords or API keys were written to `application.yml` or `docker-compose.yml`.
5. **PostgreSQL 18 Docker `PGDATA` Mount Layout**: The initial Compose template mounted `/var/lib/postgresql/data` (the PostgreSQL 16/17 convention), which causes `postgres:18-alpine` to exit with code `1` because PostgreSQL 18 restructured `PGDATA` under `/var/lib/postgresql/18/docker`. Catching this during live `docker compose up` verification led us to update `docker-compose.yml` to mount `/var/lib/postgresql`.
6. **UI Segregation & Product Flow**: Refactored the initial single-page dashboard into separate login, facility-tile overview, and facility operations pages with shared CSS/JS modules, simplified the facility overview tiles for a cleaner visual layout, and added backend `GET /buildings` + `POST /rules` / `PATCH /rules/{id}` endpoints after reviewing real facility operator workflows.
