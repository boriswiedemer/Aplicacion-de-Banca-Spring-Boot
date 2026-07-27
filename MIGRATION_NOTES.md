# Java 8 to 11 Migration Notes

## Overview

This document summarizes the changes made to migrate the BankApp from Java 8 to Java 11 (LTS).

## Changes Made

### 1. Build Configuration Updates

**Maven Configuration (`pom.xml`)**:
- Updated `java.version` from `1.8` to `11`
- Added `maven.compiler.release` property set to `11`
- Added `project.build.sourceEncoding` set to `UTF-8`
- Upgraded Maven plugins to Java 11-compatible versions:
  - `maven-compiler-plugin`: 3.11.0 with `<release>11</release>`
  - `maven-surefire-plugin`: 3.2.5
  - `maven-failsafe-plugin`: 3.2.5
  - `maven-enforcer-plugin`: 3.5.0 with Java 11+ requirement
  - `maven-javadoc-plugin`: 3.6.3

### 2. Dependencies for Removed JDK Modules

**JAXB Runtime**:
- Added `org.glassfish.jaxb:jaxb-runtime:2.3.1` dependency
- Spring Boot already includes JAXB API and activation API as transitive dependencies
- No code changes required as Spring Boot handles JAXB integration

### 3. Source Code Changes

**Swagger Migration (Springfox to SpringDoc OpenAPI)**:
- Replaced `io.springfox` dependencies with `org.springdoc:springdoc-openapi-ui:1.6.15`
- Updated controller annotations from Springfox (`@Api`, `@ApiOperation`) to SpringDoc (`@Tag`, `@Operation`)
- Rewrote `ApplicationConfig.java` to use SpringDoc configuration instead of Springfox Docket

**Test Framework Migration (JUnit 4 to JUnit 5)**:
- Updated test classes to use JUnit 5 annotations (`@Test` from `org.junit.jupiter.api`)
- Spring Boot 2.7.x includes JUnit 5 by default via `spring-boot-starter-test`

### 4. CI/CD Updates

**GitHub Actions**:
- Created workflow file `.github/workflows/ci.yml` for Java 11 builds
- Configured to use JDK 11 with Temurin distribution
- Added Maven caching for improved build performance
- Runs compile, test, and verify steps on push and pull requests

### 4. Runtime Environment

**Java Version**:
- Application now runs on OpenJDK 11 (Temurin distribution)
- No illegal reflective access warnings observed
- All tests pass with same functionality as Java 8 baseline

## Verification Results

### Build and Test Status
- Maven compilation successful with Java 11
- All unit tests pass
- Spring Boot application starts correctly
- H2 database integration working
- API documentation accessible
- Spring Security configuration functional

### Application Startup Verification (MBA-782)

**Verification Date**: December 14, 2025

**Java Runtime Used**:
```
openjdk version "11.0.29" 2025-10-21
OpenJDK Runtime Environment (build 11.0.29+7-post-Ubuntu-1ubuntu122.04)
OpenJDK 64-Bit Server VM (build 11.0.29+7-post-Ubuntu-1ubuntu122.04, mixed mode, sharing)
```

**Startup Command**: `java -jar target/bank-app-1.0.0.jar`

**Startup Results**:
- Application started successfully in approximately 5.08 seconds
- Tomcat initialized on port 8989 with context path '/bank-api'
- Spring Boot version: 2.7.18
- Hibernate ORM version: 5.6.15.Final
- H2 database console available at '/h2-console'
- Spring Security filter chain configured correctly
- Actuator endpoint exposed at '/actuator'

**Startup Log Analysis**:
- No ERROR level messages in startup logs
- One WARN message about `spring.jpa.open-in-view` being enabled by default (expected, non-critical)
- All Spring Data JPA repositories bootstrapped successfully (4 repositories found)
- HikariCP connection pool started successfully
- JPA EntityManagerFactory initialized for persistence unit 'default'

**Service Verification**:
| Endpoint | Status | Response |
|----------|--------|----------|
| `/actuator/health` | 200 OK | `{"status":"UP"}` |
| `/actuator` | 200 OK | Links to health endpoints |
| `/customers/all` | 200 OK | Empty array (expected) |
| `/swagger-ui.html` | 302 Redirect | Redirects to Swagger UI |
| `/h2-console/` | 200 OK | H2 Console HTML page |

**Conclusion**: The application starts without errors on Java 11 and all services are running correctly.

### Performance and Compatibility
- No illegal reflective access warnings
- JAXB functionality working with added runtime dependency
- Default G1 garbage collector (Java 11 default) performing well
- TLS 1.3 support enabled by default

## Java 11 Benefits Gained

1. **Performance**: G1 garbage collector improvements and general JVM optimizations
2. **Security**: TLS 1.3 support and updated security algorithms
3. **Language Features**: Ready for future adoption of Java 9-11 language features
4. **Long-term Support**: Java 11 LTS provides extended support lifecycle

## Areas With Minimal Changes

The following areas required no or minimal modifications:
- **TLS Configuration**: Application uses Spring Boot defaults, no custom TLS setup
- **GC Logging**: No custom GC logging was configured, using Java 11 defaults
- **Module System**: Staying on classpath (not adopting JPMS modules)

## Future Considerations

1. **Optional Modernizations** (future PRs):
   - Adopt `var` keyword for local variables (Java 10+)
   - Use new HTTP Client API (Java 11+) if external HTTP calls are added
   - Consider adopting Java modules (JPMS) if project grows

2. **Monitoring**:
   - Monitor application performance in production
   - Watch for any TLS compatibility issues with external services (if added)

## Rollback Plan

If rollback to Java 8 is needed:
1. Revert `pom.xml` changes (set `java.version` back to `1.8`)
2. Remove JAXB runtime dependency
3. Update CI workflow to use Java 8
4. Revert Maven plugin versions if needed

## Migration Completion

- Java 11 build configuration
- Dependencies for removed JDK modules
- CI/CD updated to Java 11
- All tests passing
- Documentation updated
- Migration notes created

The migration is complete and the application is ready for production deployment on Java 11.

---

# Java 11 to Java 21 / Spring Boot 3.x Migration

## Overview

Migration from Java 11 + Spring Boot 2.7.18 to Java 21 (LTS) + Spring Boot 3.5.16,
executed in discrete phases. Each phase is a single self-contained commit (pom.xml,
source, CI and docs changes together) so it can be rolled back independently with
`git revert`.

A baseline tag `pre-migration-baseline` marks the last Java 11 commit;
`mvn clean verify` was confirmed green on OpenJDK 11 at that point.

## Phases

### Phase 1 - Java 17 on Spring Boot 2.7.18 (JDK bump only)

- `pom.xml`: `java.version` and `maven.compiler.release` 11 -> 17,
  `maven-compiler-plugin` `<release>17</release>`,
  `maven-enforcer-plugin` `requireJavaVersion` `[11,)` -> `[17,)`.
- `.github/workflows/ci.yml`: `setup-java` temurin 11 -> 17.
- No framework or source changes; Spring Boot 2.7.18 supports Java 17.
- Verified: `mvn -B clean verify` green; `/actuator/health`, `/customers/all`,
  `/h2-console/`, `/swagger-ui/index.html` all return 200.

### Phase 2 + 3 - javax -> jakarta and Spring Boot 3.5.16 (single commit)

Phases 2 and 3 are intentionally combined: Spring Boot 2.7 is javax-only and
Spring Boot 3 is jakarta-only, so a jakarta-only commit would not compile.

- All `javax.persistence.*` imports replaced with `jakarta.persistence.*` in the
  JPA entities (`Account`, `Customer`, `BankInfo`, `Transaction`, `Address`,
  `Contact`, `CustomerAccountXRef`). No `javax.validation`, `javax.annotation`,
  `javax.transaction` or `javax.servlet` usages existed in `src/`.
- `SecurityConfig` no longer extends `WebSecurityConfigurerAdapter` (removed in
  Spring Security 6). It now exposes a `SecurityFilterChain` bean using the lambda
  DSL: `authorizeHttpRequests` with `requestMatchers("/", "/h2-console/**").permitAll()`
  plus `anyRequest().authenticated()` and `httpBasic`, `csrf(csrf -> csrf.disable())`
  and `headers(h -> h.frameOptions(f -> f.disable()))`. The explicit
  `anyRequest().authenticated()` + `httpBasic` are required to preserve the
  pre-migration behaviour, because Spring Security 6 denies requests that match no
  rule (without them, authenticated calls to `/actuator/health`, `/customers/all`
  and the swagger UI returned 403).
- `pom.xml`: `spring-boot-starter-parent` 2.7.18 -> 3.5.16;
  `org.springdoc:springdoc-openapi-ui:1.6.15` ->
  `org.springdoc:springdoc-openapi-starter-webmvc-ui:2.8.17`;
  removed the explicit javax-namespace `org.glassfish.jaxb:jaxb-runtime:2.3.8`
  (no jakarta replacement needed - Spring Boot 3 managed dependencies suffice).
- `ApplicationConfig` (`io.swagger.v3.oas.models.OpenAPI` / `Info`) and the JUnit 5
  test `BankingApplicationTests` required no changes.
- Verified: `mvn -B clean verify` green; app starts on port 8989 with context path
  `/bank-api`; `/actuator/health`, `/customers/all`, `/h2-console/`,
  `/swagger-ui/index.html` and `/v3/api-docs` all return 200 with basic auth.
  H2 console configuration in `application.yml` still works unchanged.

### Phase 4 - Java 21 LTS

- `pom.xml`: `java.version` and `maven.compiler.release` 17 -> 21,
  `maven-compiler-plugin` `<release>21</release>`, enforcer `requireJavaVersion` `[21,)`.
- `.github/workflows/ci.yml`: `setup-java` temurin 17 -> 21.
- Verified on Temurin 21.0.12: `mvn -B clean verify` green and all endpoint checks 200.

### Phase 5 - Cleanup and documentation

- Build plugin versions were reviewed and confirmed compatible with Java 21 and
  Spring Boot 3: `maven-compiler-plugin` 3.11.0, `maven-surefire-plugin` 3.2.5,
  `maven-failsafe-plugin` 3.2.5, `maven-enforcer-plugin` 3.5.0,
  `maven-javadoc-plugin` 3.6.3. No bumps were necessary (build is warning-clean apart
  from the pre-existing `spring.jpa.open-in-view` notice).
- `README.md`, `README_NEW.md` and `HELP.md` updated for Java 21, Spring Boot 3.x,
  the springdoc 2.x artifact and the new swagger UI path
  (`/bank-api/swagger-ui/index.html`).

## Notable Behaviour Changes

- Swagger UI path: springdoc 2.x serves the UI at `/swagger-ui/index.html`
  (`/swagger-ui.html` still redirects there) and the OpenAPI document at `/v3/api-docs`.
- Hibernate 6 replaces Hibernate 5; the H2 in-memory schema is still generated
  automatically, no schema or query changes were required.

## Rollback Procedure (per phase)

Each phase is one commit and can be reverted on its own with
`git revert <commit>` (each contains its own `pom.xml`, source, CI and doc changes):

| Phase | Effect of reverting |
| ----- | ------------------- |
| Phase 5 | Docs and plugin-version notes return to the previous wording; build unaffected. |
| Phase 4 | Build and CI return to Java 17, still on Spring Boot 3.5.16. |
| Phase 2+3 | Returns to Spring Boot 2.7.18 with the javax namespace and the `WebSecurityConfigurerAdapter` security config. Must be reverted *before* (or together with) Phase 1 if you also want to go back below Java 17, since Boot 2.7 supports 11 and 17 alike. |
| Phase 1 | Build and CI return to Java 11. Only valid while on Spring Boot 2.7.x - revert Phase 2+3 first, otherwise Spring Boot 3 will fail to build on Java 11. |

To roll back the whole migration at once:
`git revert --no-commit <phase5> <phase4> <phase2+3> <phase1>` (newest first), or
check out the `pre-migration-baseline` tag for the last known-good Java 11 state.
