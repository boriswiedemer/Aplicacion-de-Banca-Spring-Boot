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
| Hibernate ORM        | 5.6.15.Final       | 6.x (Jakarta Persistence) |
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
