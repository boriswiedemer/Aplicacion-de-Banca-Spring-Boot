# Migration Notes

The BankApp currently runs on **Java 21 (LTS)** with **Spring Boot 3.5.16**.

It reached this baseline through two migrations:

1. **Java 8 → Java 11** (Spring Boot 2.7.18) — see the "Historical: Java 8 → 11 Migration" section at the end of this document.
2. **Java 11 / Spring Boot 2.7.18 → Java 21 / Spring Boot 3.5.16** — described below.

## Current Baseline

| Component | Version |
|-----------|---------|
| Java | 21 (LTS) |
| Spring Boot | 3.5.16 |
| Hibernate ORM | 6.6.x (managed by Spring Boot) |
| Persistence namespace | `jakarta.persistence.*` |
| Spring Security | 6.x (`SecurityFilterChain`) |
| API docs | `springdoc-openapi-starter-webmvc-ui` 2.8.17 |
| Server | Tomcat, port `8989`, context path `/bank-api` |

## Java 11 → Java 21 / Spring Boot 3.x Migration

The migration was executed in rollback-friendly phases. Each phase is its own
commit and is tagged after it passes `mvn clean verify`, so any phase can be
checked out or reverted independently.

| Tag | Description | `mvn clean verify` |
|-----|-------------|--------------------|
| `pre-migration` | Baseline: Java 11, Spring Boot 2.7.18 | Passes |
| `migration-phase-1` | Java 17 on Spring Boot 2.7.18 (no framework change) | Passes |
| `migration-phase-2-3` | `jakarta` namespace + Spring Boot 3.5.16 | Compiles only after Phase 4 (see note) |
| `migration-phase-4` | Spring Security 6 `SecurityFilterChain` rewrite | Passes |
| `migration-phase-5` | Java 21 | Passes |

### Phase 1 — Java 17 on Spring Boot 2.7.18

- `pom.xml`: `java.version` and `maven.compiler.release` set to `17`;
  `maven-compiler-plugin` `<release>17</release>`; `maven-enforcer-plugin`
  `requireJavaVersion` set to `[17,)`.
- `.github/workflows/ci.yml`: JDK bumped from `11` to `17`.

### Phase 2 + 3 — `jakarta` namespace + Spring Boot 3.x

Done together because Spring Boot 2.7 uses `javax.*` while Spring Boot 3 uses
`jakarta.*`.

- All JPA entity classes under `src/main/java/com/coding/exercise/bankapp/model/`
  (Account, Customer, BankInfo, Transaction, Address, Contact,
  CustomerAccountXRef) migrated from `import javax.persistence.*` to
  `import jakarta.persistence.*`. (No `javax.validation` / `javax.annotation` /
  `javax.transaction` imports were present.)
- `spring-boot-starter-parent` bumped from `2.7.18` to `3.5.16` (latest 3.x).
- SpringDoc dependency `org.springdoc:springdoc-openapi-ui:1.6.15` replaced with
  `org.springdoc:springdoc-openapi-starter-webmvc-ui:2.8.17` (latest 2.x).
- Removed the explicit `org.glassfish.jaxb:jaxb-runtime` dependency (unneeded /
  managed under Boot 3).
- `target/` added to `.gitignore`.

> **Note:** Spring Boot 3 ships Spring Security 6, which removes
> `WebSecurityConfigurerAdapter`. Therefore `migration-phase-2-3` compiles the
> entities and dependency changes but does **not** build on its own — the
> `SecurityConfig` rewrite in Phase 4 is required to complete this step. Phases
> 2+3 and 4 together form the Spring Boot 3 upgrade.

### Phase 4 — Spring Security 6 rewrite

`src/main/java/com/coding/exercise/bankapp/config/SecurityConfig.java` was
rewritten:

- Removed `extends WebSecurityConfigurerAdapter` and the overridden
  `configure(HttpSecurity)` method.
- Added a `@Bean public SecurityFilterChain filterChain(HttpSecurity http)` that
  uses the lambda DSL: permits `/`, `/h2-console/**`, `/swagger-ui/**`,
  `/swagger-ui.html`, `/v3/api-docs/**` and requires authentication for every
  other request; disables CSRF via `csrf(csrf -> csrf.disable())`; and disables
  frame options via `headers(h -> h.frameOptions(f -> f.disable()))` so the H2
  console renders.
- Enabled HTTP Basic authentication via `httpBasic(Customizer.withDefaults())`.
  This is required because a custom `SecurityFilterChain` no longer inherits
  Spring Boot's default authentication mechanism; without it the protected
  customer/account and actuator endpoints return `403` instead of prompting for
  the `bankapp` basic-auth credentials (preserving pre-migration behavior).

### Phase 5 — Java 21

- `pom.xml`: `java.version`, `maven.compiler.release`, compiler plugin
  `<release>` and enforcer `requireJavaVersion` set to `21`.
- `.github/workflows/ci.yml`: JDK bumped to `21`.

## Verification

`mvn clean verify` passes on Java 21 (enforcer `RequireJavaVersion` passes;
all tests pass). The packaged jar was started with `java -jar
target/bank-app-1.0.0.jar` and the runtime was verified:

| Check | Result |
|-------|--------|
| Startup | Started on Spring Boot 3.5.16 / Hibernate ORM 6.6.x |
| Server | Tomcat on port `8989`, context path `/bank-api` |
| `GET /bank-api/actuator/health` (with basic auth) | `200 {"status":"UP"}` |
| `GET /bank-api/actuator/health` (no auth) | `401 Unauthorized` |
| `GET /bank-api/h2-console/` | `200` |
| `GET /bank-api/swagger-ui/index.html` | `200` |
| `GET /bank-api/v3/api-docs` | `200` |
| `GET /bank-api/customers/all` (with basic auth) | `200 []` |
| `GET /bank-api/accounts/{n}` (with basic auth) | `404` with "not found" message (endpoint reachable) |

Basic-auth credentials: `bankapp` / `changeit` (configured in
`src/main/resources/application.yml`).

## Rollback

Each phase is tagged. To roll back to any phase, check out the corresponding
tag (e.g. `git checkout migration-phase-1`) or reset a branch to it. The
`pre-migration` tag marks the original Java 11 / Spring Boot 2.7.18 baseline.

---

## Historical: Java 8 → 11 Migration

The application was previously migrated from Java 8 to Java 11 (LTS) on Spring
Boot 2.7.18. Key changes from that effort:

- `pom.xml` `java.version` moved from `1.8` to `11`; `maven.compiler.release`
  set to `11`; Maven plugins upgraded to Java 11-compatible versions.
- Springfox Swagger replaced with SpringDoc OpenAPI
  (`springdoc-openapi-ui:1.6.15`); controller annotations moved to SpringDoc
  (`@Tag`, `@Operation`) and `ApplicationConfig` rewritten to expose an
  `OpenAPI` bean.
- Tests migrated to JUnit 5.
- CI workflow (`.github/workflows/ci.yml`) created for JDK 11.

Detailed analysis from that migration is retained under `docs/`
(`spring-boot-compatibility.md`, `deprecated-api-audit.md`,
`swagger-migration-guide.md`), each now carrying a note that it has been
superseded by the Java 21 / Spring Boot 3.x baseline.
