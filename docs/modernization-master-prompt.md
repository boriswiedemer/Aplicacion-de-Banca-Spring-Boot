# Modernization Master Prompt — Java 11 / Spring Boot 2.7.18 → Java 21 / Spring Boot 3.5.x

Copy-paste this entire document as a single instruction to an AI coding agent (or engineer).
It is self-contained: no prior conversation is required.

---

## 1. Context / Current State

You are working on `boriswiedemer/Aplicacion-de-Banca-Spring-Boot`, a REST banking API.

- **Runtime:** Java 11, Spring Boot 2.7.18, Maven (with wrapper `./mvnw`).
- **Persistence:** in-memory H2 database; H2 console enabled.
- **Security:** HTTP Basic Auth, user `bankapp` / password `changeit`.
- **Server:** port `8989`, context path `/bank-api`.
- **API docs:** already uses `org.springdoc:springdoc-openapi-ui:1.6.15` (**not** Springfox). The
  `OpenAPI` bean in `src/main/java/com/coding/exercise/bankapp/config/ApplicationConfig.java`
  already uses `io.swagger.v3` classes, so no annotation rewrite is needed there.
- **Architecture:** Controller (`CustomerController`, `AccountController`) → `BankingServiceImpl`
  (annotated `@Service @Transactional`) → Spring Data repositories → H2.
- **Entities:** under `src/main/java/com/coding/exercise/bankapp/model/` — `Customer`, `Account`,
  `Transaction`, `Address`, `Contact`, `BankInfo`, `CustomerAccountXRef` — all currently importing
  `javax.persistence.*`.
- **Security config:** `SecurityConfig` extends the deprecated `WebSecurityConfigurerAdapter` and
  uses `antMatchers(...)`.

## 2. Target

- **Java 21 (LTS)**
- **Spring Boot 3.5.x**

## 3. The Three Hard Breaking Changes

1. **`javax.*` → `jakarta.*`** in all JPA entities (and any validation/servlet imports).
2. **`WebSecurityConfigurerAdapter` → a `SecurityFilterChain` `@Bean`**, with `antMatchers(...)`
   replaced by `requestMatchers(...)` (Spring Security 6 lambda DSL).
3. **`springdoc-openapi-ui:1.6.15` → `org.springdoc:springdoc-openapi-starter-webmvc-ui:2.x`**.

Everything else is expected to be mechanical; do not refactor business logic.

---

## 4. Phased Execution Plan

Execute the phases in order. Each phase is its own commit and its own rollback point.

### Phase 0 — Baseline (JDK 11)

- [ ] Create a feature branch before any edit (e.g. `devin/<timestamp>-java21-boot3-migration`).
- [ ] On JDK 11, run `mvn clean verify` and record the result as the baseline.
- [ ] Confirm the app boots and note current behavior (Swagger UI, H2 console, Basic auth).

### Phase 1 — JDK 17 bump, staying on Spring Boot 2.7.18

This phase is **independently shippable** and is the safe rollback point.

- [ ] `<java.version>` → `17`
- [ ] `<maven.compiler.release>` → `17`
- [ ] `maven-compiler-plugin` `<release>` → `17`
- [ ] `maven-enforcer-plugin` `requireJavaVersion` → allow/require 17
- [ ] Bump Lombok to a version that supports JDK 17
- [ ] Run `mvn clean verify` on JDK 17; commit as a single revertable commit.

### Phase 2 — Spring Boot 3.x upgrade

Split into sub-steps; commit each sub-step separately.

#### 2a — Parent bump + Java 21

- [ ] `spring-boot-starter-parent` → `3.5.x`
- [ ] `<java.version>` / `<maven.compiler.release>` / compiler plugin `<release>` / enforcer → `21`

#### 2b — SpringDoc 2.x swap

- [ ] Replace `org.springdoc:springdoc-openapi-ui:1.6.15` with
      `org.springdoc:springdoc-openapi-starter-webmvc-ui:2.x`
- [ ] Leave the existing `io.swagger.v3`-based `OpenAPI` bean intact

#### 2c — Jakarta namespace migration

- [ ] Rewrite `javax.persistence.*` → `jakarta.persistence.*` in every entity
- [ ] Run a repo-wide search for `javax.` and migrate every remaining Jakarta EE import
      (validation, servlet, annotation); leave genuine JDK `javax.*` (e.g. `javax.sql`) alone

#### 2d — Rewrite `SecurityConfig` for Spring Security 6

- [ ] Remove `extends WebSecurityConfigurerAdapter`; expose a `SecurityFilterChain` `@Bean`
- [ ] Use `requestMatchers(...)` and permit: `/swagger-ui/**`, `/swagger-ui.html`,
      `/v3/api-docs/**`, `/h2-console/**`
- [ ] Keep CSRF disabled and frame options disabled, using the lambda DSL
- [ ] Retain HTTP Basic auth for all other endpoints (`bankapp` / `changeit`)

#### 2e — Config and dependency sanity check

- [ ] Verify `application.yml` keys are still valid on Boot 3.5.x (H2 console, JPA, server settings)
- [ ] Check whether `jaxb-runtime` is still required; remove it if it is now redundant

### Phase 3 — Verification and documentation

- [ ] Full `mvn clean verify` on JDK 21
- [ ] Manual smoke test (see guardrails)
- [ ] Update the documentation listed in Deliverables

---

## 5. Mandatory Guardrails / Rules

- **Create a feature branch first.** Never commit directly to the default branch.
- **After EVERY phase**, run `mvn clean verify` and confirm the `contextLoads` test in
  `src/test/java/com/coding/exercise/bankapp/BankingApplicationTests.java` passes.
- **Commit each phase (and each Phase 2 sub-step) as its own revertable commit** with a clear
  message naming the phase.
- **Do not bundle unrelated refactors** into migration commits.
- **Manually verify** after Phase 2:
  - [ ] Application boots on port `8989` with context path `/bank-api`
  - [ ] Swagger UI loads at `/bank-api/swagger-ui/index.html`
  - [ ] H2 console is reachable
  - [ ] Basic auth is enforced on the banking endpoints (401 without credentials,
        200 with `bankapp` / `changeit`)

## 6. Rollback Guidance

- **Phase 1 (Java 17 on Spring Boot 2.7.18) is a safe standalone stopping point.** If Phase 2
  proves too risky, ship Phase 1 alone.
- **Reverting the Phase 2 commits** returns the repo to the Phase 1 state (Java 17 / Boot 2.7.18).
- **Reverting Phase 1 as well** returns the repo to the original Java 11 / Spring Boot 2.7.18
  baseline.

Because every phase is a discrete commit, rollback is `git revert` of that commit range — no
manual unwinding required.

## 7. Deliverables / Acceptance Criteria

- [ ] Application compiles and runs on **Java 21** with **Spring Boot 3.5.x**
- [ ] `mvn clean verify` is green; `contextLoads` passes
- [ ] No `javax.*` Jakarta EE imports remain
- [ ] `SecurityConfig` uses a `SecurityFilterChain` bean with `requestMatchers`; Basic auth,
      Swagger UI, and H2 console all behave as before
- [ ] SpringDoc 2.x serves the OpenAPI docs and Swagger UI
- [ ] One commit per phase / sub-step, each individually revertable
- [ ] Documentation updated:
  - [ ] `docs/spring-boot-compatibility.md` — reflect the Boot 3.5.x / Java 21 target and outcomes
  - [ ] `docs/deprecated-api-audit.md` — mark resolved items (`WebSecurityConfigurerAdapter`,
        `antMatchers`, `javax.*`) and list anything still outstanding
  - [ ] `README.md` prerequisites — change "Java 11 or higher" to Java 21
- [ ] A pull request describing each phase and the rollback strategy
