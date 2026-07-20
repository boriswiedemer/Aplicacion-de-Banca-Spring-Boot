# Spring Boot 2.7 → 3.x / Java 11 → 21 Migration Notes

This document records the phased, reproducible upgrade of BankApp from
**Spring Boot 2.7.18 on Java 11** to **Spring Boot 3.x on Java 21 (LTS)**.

Each phase was committed separately and `mvn -B clean verify` was run after every
phase; work only advanced to the next phase once the build was green (except the
intentionally-broken window between Phases 2 and 5, as noted below).

## Resolved versions

| Component            | Baseline           | Upgraded to          |
|----------------------|--------------------|----------------------|
| Java (LTS)           | 11 (Temurin 11.0.31) | 21 (Temurin 21.0.11 LTS) |
| Spring Boot          | 2.7.18             | 3.5.16 (latest 3.x GA, released 2026-06-25) |
| Spring Framework     | 5.3.x              | 6.x                  |
| Spring Security      | 5.7.x              | 6.x                  |
| Hibernate ORM        | 5.6.15.Final       | 6.6.53.Final (Jakarta Persistence) |
| springdoc-openapi    | springdoc-openapi-ui 1.6.15 | springdoc-openapi-starter-webmvc-ui 2.8.17 |
| JAXB runtime         | org.glassfish.jaxb:jaxb-runtime 2.3.8 (javax) | removed (no XML binding in app) |

## Phase 0 — Baseline and safety net

- Confirmed the project builds and tests pass on **Java 11 (Temurin 11.0.31)**
  with `mvn -B clean verify`.
- Recorded baseline: **Spring Boot 2.7.18**, **Hibernate ORM 5.6.15.Final**,
  Tomcat on port 8989 with context path `/bank-api`.
- Added lightweight regression coverage before touching the framework:
  - `controller/ControllerSmokeTest` — full-context `@SpringBootTest` +
    `@AutoConfigureMockMvc` with the service layer mocked (`@MockBean`),
    exercising every REST endpoint of `AccountController` and
    `CustomerController` to confirm the request mappings stay wired.
  - `config/SecuritySmokeTest` — verifies `/` and `/h2-console/**` remain
    permitted without authentication, protecting the later Spring Security 6
    rewrite.
- Test count after Phase 0: **10** (1 original context-load + 7 controller + 2
  security), all green.

## Phase 1 — JDK toolchain bump to Java 21 (still Spring Boot 2.7.18)

- `pom.xml`: `java.version` and `maven.compiler.release` `11` → `21`;
  `maven-compiler-plugin` `<release>11</release>` → `<release>21</release>`;
  `maven-enforcer-plugin` `requireJavaVersion` `[11,)` → `[21,)`.
- `.github/workflows/ci.yml`: `setup-java` bumped from JDK 11 to **JDK 21**
  (Temurin).
- `mvn -B clean verify` is green on **Temurin 21.0.11 LTS** with Spring Boot
  2.7.18; all 10 tests pass. This isolates JDK-only concerns from the framework
  bump.
- No Java 21 compilation/runtime issues surfaced. The only compiler warnings are
  the pre-existing `WebSecurityConfigurerAdapter` deprecation (addressed in
  Phase 4) and harmless "No processor claimed any of these annotations" notes.

## Phase 2 — Spring Boot parent bump to 3.x

- `pom.xml`: `spring-boot-starter-parent` `2.7.18` → **`3.5.16`** (the latest
  Spring Boot 3.x GA at time of migration, published 2026-06-25 — comfortably
  older than the 7-day supply-chain threshold). This transitively brings Spring
  Framework 6, Spring Security 6, and Hibernate ORM 6 (Jakarta Persistence).
- As expected, compilation breaks (`package javax.persistence does not exist`,
  `WebSecurityConfigurerAdapter` removed, etc.). The build is intentionally red
  from here until Phase 5; Phases 3–5 fix the breakages.

## Phase 3 — javax → jakarta namespace migration

- Replaced every `import javax.persistence.*` with the `jakarta.persistence.*`
  equivalent across all **7** JPA entities under `model/`: `Account`,
  `Customer`, `BankInfo`, `Transaction`, `Address`, `Contact`,
  `CustomerAccountXRef` (47 import statements total).
- Searched the whole `src/` tree for any other `javax.*` usage (validation,
  annotation, transaction, servlet) — none were present, so no further namespace
  changes were needed.
- After this phase the only remaining compilation error is `SecurityConfig`
  (`WebSecurityConfigurerAdapter` removed in Spring Security 6), fixed in
  Phase 4.

## Phase 4 — Spring Security 6 rewrite

- Rewrote `config/SecurityConfig.java`:
  - Removed `extends WebSecurityConfigurerAdapter` (removed in Spring Security 6)
    and the `@Override protected void configure(HttpSecurity)` method.
  - Now exposes `@Bean SecurityFilterChain filterChain(HttpSecurity http)`.
  - Migrated the fluent API to the lambda DSL:
    `authorizeRequests()/antMatchers()` → `authorizeHttpRequests()/requestMatchers()`;
    `csrf().disable()` → `csrf(csrf -> csrf.disable())`;
    `headers().frameOptions().disable()` →
    `headers(h -> h.frameOptions(fo -> fo.disable()))`.
  - Behavior preserved exactly: `/` and `/h2-console/**` permitted, CSRF
    disabled, frame options disabled (H2 console), and **no** `anyRequest` rule
    is declared — mirroring the original adapter — so all other paths (REST
    endpoints, actuator, and the springdoc/swagger UI) remain accessible without
    authentication, exactly as before.
- `mvn -B clean compile` succeeds; full `verify` still needs the Phase 5
  dependency fixes (springdoc 1.x and the javax JAXB runtime are incompatible
  with Spring Boot 3).

### Note on the `anyRequest().permitAll()` addition (added during Phase 5)

Spring Security 5 implicitly **permitted** requests that matched no rule, so the
original adapter (which declared only the two `permitAll` matchers) effectively
left every path open. Spring Security 6 instead **denies** unmatched requests —
this surfaced in Phase 5 as `403` on the controller smoke tests. To preserve the
original behavior exactly, `authorizeHttpRequests` now declares an explicit
`.anyRequest().permitAll()`, keeping the REST endpoints, actuator, and
springdoc/swagger UI open exactly as before.

## Phase 5 — Dependency fixes in pom.xml

- Replaced `org.springdoc:springdoc-openapi-ui:1.6.15` with
  **`org.springdoc:springdoc-openapi-starter-webmvc-ui:2.8.17`** — the latest
  springdoc 2.x (published 2026-04-11), which is the line required for Spring
  Boot 3.x (per `docs/swagger-migration-guide.md`).
- Removed the manually pinned `org.glassfish.jaxb:jaxb-runtime:2.3.8`
  (javax-namespace, conflicts with Jakarta). A search of `src/` found **no** JAXB
  / XML-binding usage (no `@Xml*`, `javax.xml.bind`, `jakarta.xml.bind`, or
  marshalling), so no replacement runtime is needed — the app relies on Spring
  Boot 3's managed dependencies. The application starts and all tests pass
  without it.
- `mvn -B clean verify` is **green** on Temurin 21.0.11 with Spring Boot 3.5.16;
  all **10** tests pass.

## Phase 6 — Runtime verification and cleanup

Started the app with `mvn spring-boot:run` on Temurin 21.0.11 and verified:

- Application starts with **no ERROR logs** (only the expected
  `spring.jpa.open-in-view` and SpringDoc "enabled by default" WARNings).
- **Spring Boot 3.5.16**, **Hibernate ORM 6.6.53.Final**, Tomcat on **port
  8989** with context path **`/bank-api`**.

| Endpoint | Result |
|----------|--------|
| `GET /bank-api/actuator/health` | `200` `{"status":"UP"}` |
| `GET /bank-api/customers/all` | `200` `[]` (then populated after writes) |
| `POST /bank-api/customers/add` (sample JSON) | `201` |
| `POST /bank-api/accounts/add/1000` (sample JSON) | `201` |
| `GET /bank-api/accounts/5000` | `200` (account persisted via Hibernate 6) |
| `GET /bank-api/v3/api-docs` | `200` |
| `GET /bank-api/swagger-ui.html` | `302` → `/bank-api/swagger-ui/index.html` |
| `GET /bank-api/swagger-ui/index.html` | `200` |
| `GET /bank-api/h2-console/` | `200` |
| `GET /bank-api/` | `404` (no handler; permitted — same as baseline) |

- **Swagger/OpenAPI annotations required no changes.** The controllers already
  use springdoc's `io.swagger.v3.oas.*` annotations, so only the dependency
  version changed. Confirmed the build and Swagger UI work with the controllers
  untouched.
- **Swagger UI path:** springdoc 2.x serves the UI at
  `/bank-api/swagger-ui/index.html`; the classic `/bank-api/swagger-ui.html`
  still works and redirects there. README updated accordingly.

## Phase 7 — Documentation

- `README.md`: title and prerequisites updated to **Java 21 (LTS)** and **Spring
  Boot 3**; dependency list updated to `springdoc-openapi-starter-webmvc-ui`; the
  Swagger URL now points at `/bank-api/swagger-ui/index.html` (with a note that
  `/bank-api/swagger-ui.html` still redirects there); the Migration Notes section
  now references this document.
- `README_NEW.md`: prerequisites and troubleshooting updated from Java 11 to
  **Java 21**; Swagger URLs updated to the springdoc 2.x path.
- This file (`MIGRATION_NOTES_SPRINGBOOT3.md`) documents the resolved versions,
  the `javax`→`jakarta` migration, the `SecurityConfig` rewrite, and the
  springdoc/JAXB dependency changes, mirroring the structure of the original
  `MIGRATION_NOTES.md`.
- `docs/deprecated-api-audit.md` was scoped to the Java 8→11 migration and is now
  **superseded** for the Spring Boot 3.x / Java 21 upgrade; it is retained for
  historical reference only.

## Reproducing this upgrade

1. Build/verify on **Temurin 21.0.11 (Java 21 LTS)**: `./mvnw -B clean verify`.
2. Key coordinates: `spring-boot-starter-parent` **3.5.16**,
   `springdoc-openapi-starter-webmvc-ui` **2.8.17**, Hibernate ORM
   **6.6.53.Final** (managed by the Spring Boot BOM).
3. Run: `./mvnw -B spring-boot:run` → Tomcat on **8989**, context path
   **`/bank-api`**.
