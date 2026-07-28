# Spring Boot 2.x → 3.x / Java Upgrade — Reusable Migration Prompt

A copy-paste prompt template for driving a **phased, individually revertible**
upgrade of a Spring Boot application to a newer Spring Boot 3.x release and a
newer Java LTS. It was distilled from the migration of this repository
(Spring Boot 2.7.18 / Java 11 → Spring Boot 3.x / Java 21) and is written so it
can be reused on other Java/Spring projects.

## How to use this template

1. Fill in every `{{PLACEHOLDER}}` in the **Context / Inputs** section below with
   the target project's real values.
2. Paste the whole prompt (with placeholders filled in) to an engineer or AI
   agent as their task instructions.
3. Everything outside the placeholders — the phase ordering, the rollback rules,
   and the verification checklist — is **fixed workflow** and should be followed
   as written. The concrete code examples (javax→jakarta, `SecurityConfig`,
   springdoc) are drawn from this repo and are illustrative: adapt them to the
   target project's actual code while keeping the same intent.

> **Placeholders vs. fixed steps.** Anything wrapped in `{{ ... }}` is a
> placeholder you must replace per project. Section headings, phase order,
> rollback rules, and the verification checklist are fixed workflow steps — do
> not reorder or skip them.

---

## PROMPT TEMPLATE (copy from here down)

You are performing a Spring Boot and Java upgrade. Follow the phased workflow
exactly. Each phase is isolated and independently revertible. Do not skip ahead.

### 1. CONTEXT / INPUTS

Replace these placeholders before starting:

- `{{REPO_NAME}}` — repository name (e.g. `Aplicacion-de-Banca-Spring-Boot`).
- `{{CURRENT_SPRING_BOOT_VERSION}}` — current Spring Boot parent version (e.g. `2.7.18`).
- `{{TARGET_SPRING_BOOT_VERSION}}` — target Spring Boot 3.x version (e.g. the latest `3.x.y`).
- `{{CURRENT_JAVA_VERSION}}` — current Java version (e.g. `11`).
- `{{TARGET_JAVA_VERSION}}` — target Java version (e.g. `21`).
- `{{CONTEXT_PATH}}` — servlet context path the app is served under (e.g. `/bank-api`).
- `{{SERVER_PORT}}` — HTTP port the app listens on (e.g. `8989`).

**Key files to inspect first** (read before changing anything; adjust paths to the project layout):

- `pom.xml` — Spring Boot parent version, `<java.version>`, `<maven.compiler.release>`,
  compiler plugin `<release>`, `maven-enforcer-plugin` `requireJavaVersion`,
  springdoc/OpenAPI dependency, any explicit `jaxb-runtime` workaround.
- `src/main/resources/application.yml` (or `application.properties`) — `server.port`,
  `server.servlet.context-path`, security user, H2 console settings.
- Security config (e.g. `src/main/java/.../config/SecurityConfig.java`) — check whether
  it extends `WebSecurityConfigurerAdapter` and uses `antMatchers`.
- JPA entities (e.g. `src/main/java/.../model/*.java`) — check for `javax.persistence.*`
  and other `javax.*` imports (`javax.validation`, `javax.servlet`, etc.).

### 2. OBJECTIVE

Perform an **isolated, individually revertible, phased** migration of `{{REPO_NAME}}`
from Spring Boot `{{CURRENT_SPRING_BOOT_VERSION}}` / Java `{{CURRENT_JAVA_VERSION}}`
to Spring Boot `{{TARGET_SPRING_BOOT_VERSION}}` / Java `{{TARGET_JAVA_VERSION}}`.
Every phase must independently build, pass tests, and boot the application, so that
any single phase can be rolled back without unwinding the others.

### 3. PHASED WORKFLOW

Each phase = **one branch + one commit**, preceded by a **git tag**, and must end
**green** (see Rollback Rules and Verification Checklist).

#### Phase 0 — Baseline

Establish a known-good starting point before touching anything.

- Run the full build and tests: `mvn clean verify` (or `./mvnw -B clean verify`).
- Boot the app and confirm it serves endpoints on `http://localhost:{{SERVER_PORT}}{{CONTEXT_PATH}}`
  (see Verification Checklist).
- Tag the current commit: `git tag pre-migration`.
- Do **not** make code changes in this phase — it only records the baseline.

#### Phase 1 — JVM bump only (no namespace or Spring version changes)

Move to `{{TARGET_JAVA_VERSION}}` while staying on Spring Boot `{{CURRENT_SPRING_BOOT_VERSION}}`.
This isolates JDK-related breakage from the framework upgrade.

In `pom.xml` update only:

- `<java.version>` → `{{TARGET_JAVA_VERSION}}`
- `<maven.compiler.release>` → `{{TARGET_JAVA_VERSION}}`
- compiler plugin `<release>` → `{{TARGET_JAVA_VERSION}}`
- `maven-enforcer-plugin` `requireJavaVersion` → `[{{TARGET_JAVA_VERSION}},)`

Example (values shown are this repo's Java 11 → 21 bump):

```xml
<properties>
    <java.version>21</java.version>
    <maven.compiler.release>21</maven.compiler.release>
</properties>
```

```xml
<requireJavaVersion>
    <version>[21,)</version>
</requireJavaVersion>
```

Do **not** change the Spring Boot parent version or any `javax.*` imports yet.
End the phase green.

#### Phase 2 — Spring Boot 3.x upgrade

Bump the framework and make all the breaking changes it requires, in one phase.

1. **Bump the parent version** in `pom.xml`:

   ```xml
   <parent>
       <groupId>org.springframework.boot</groupId>
       <artifactId>spring-boot-starter-parent</artifactId>
       <version>{{TARGET_SPRING_BOOT_VERSION}}</version>
   </parent>
   ```

2. **Migrate all `javax.*` imports to `jakarta.*`** (Jakarta EE 9+ namespace).
   This is the single most pervasive change. Focus especially on JPA entities under
   `src/main/java/.../model/`, but also check validation, servlet, and annotation
   imports across the codebase.

   Example from a JPA entity in this repo (`model/Customer.java`):

   ```diff
   -import javax.persistence.CascadeType;
   -import javax.persistence.Column;
   -import javax.persistence.Entity;
   -import javax.persistence.GeneratedValue;
   -import javax.persistence.Id;
   -import javax.persistence.ManyToOne;
   -import javax.persistence.OneToOne;
   -import javax.persistence.Temporal;
   -import javax.persistence.TemporalType;
   +import jakarta.persistence.CascadeType;
   +import jakarta.persistence.Column;
   +import jakarta.persistence.Entity;
   +import jakarta.persistence.GeneratedValue;
   +import jakarta.persistence.Id;
   +import jakarta.persistence.ManyToOne;
   +import jakarta.persistence.OneToOne;
   +import jakarta.persistence.Temporal;
   +import jakarta.persistence.TemporalType;
   ```

   A quick way to find remaining occurrences:

   ```bash
   grep -rn "import javax\.\(persistence\|validation\|servlet\|annotation\)" src/main/java
   ```

   Note: not every `javax.*` becomes `jakarta.*` — JDK-provided packages such as
   `javax.sql`, `javax.net`, and `javax.crypto` stay as-is. Only the Jakarta EE
   packages (persistence, validation, servlet, transaction, etc.) move.

3. **Rewrite the security configuration** from the removed
   `WebSecurityConfigurerAdapter` to a `SecurityFilterChain` bean using the
   Spring Security 6 lambda DSL, and replace `antMatchers` with `requestMatchers`.

   Before (this repo's `config/SecurityConfig.java`):

   ```java
   @Configuration
   public class SecurityConfig extends WebSecurityConfigurerAdapter {
       @Override
       protected void configure(HttpSecurity httpSecurity) throws Exception {
           httpSecurity.authorizeRequests().antMatchers("/").permitAll().and()
                   .authorizeRequests().antMatchers("/h2-console/**").permitAll();
           httpSecurity.csrf().disable();
           httpSecurity.headers().frameOptions().disable();
       }
   }
   ```

   After (Spring Security 6 style):

   ```java
   @Configuration
   public class SecurityConfig {
       @Bean
       public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
           http
               .authorizeHttpRequests(auth -> auth
                   .requestMatchers("/", "/h2-console/**").permitAll()
                   .anyRequest().authenticated())
               .csrf(csrf -> csrf.disable())
               .headers(headers -> headers.frameOptions(frame -> frame.disable()));
           return http.build();
       }
   }
   ```

4. **Replace springdoc-openapi 1.x with 2.x.** Swap the old UI starter for the
   Spring Boot 3-compatible starter:

   ```diff
   -<dependency>
   -    <groupId>org.springdoc</groupId>
   -    <artifactId>springdoc-openapi-ui</artifactId>
   -    <version>1.6.15</version>
   -</dependency>
   +<dependency>
   +    <groupId>org.springdoc</groupId>
   +    <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
   +    <version>2.x.y</version>
   +</dependency>
   ```

5. **Remove or upgrade the explicit `jaxb-runtime` workaround.** Older projects
   often pin `org.glassfish.jaxb:jaxb-runtime` (e.g. `2.3.x`) to work around
   JDK JAXB removal. On Spring Boot 3 / newer JDKs this is usually unnecessary —
   remove it first and only re-add a Jakarta-namespace version (`4.x`) if the
   build actually needs it.

   ```diff
   -<dependency>
   -    <groupId>org.glassfish.jaxb</groupId>
   -    <artifactId>jaxb-runtime</artifactId>
   -    <version>2.3.8</version>
   -</dependency>
   ```

End the phase green.

#### Phase 3 — Cleanup

Stabilize and document.

- Pin the latest compatible plugin/dependency versions (compiler, surefire,
  failsafe, enforcer, javadoc plugins; any remaining third-party deps).
- Run a final `mvn clean verify` + boot check.
- Update docs (README, this project's setup/config notes) to reflect the new
  Spring Boot and Java versions.
- End the phase green.

### 4. ROLLBACK RULES

- **One branch + one commit per phase.** Do not mix phases in a single commit.
- **Git tag before each phase** (e.g. `pre-migration`, `phase-1-jvm`,
  `phase-2-springboot3`, `phase-3-cleanup`) so you can jump back to any known-good point.
- **Every phase must end green**: `mvn clean verify` passes *and* the app boots
  and serves its endpoints.
- **On failure, revert to the previous tag rather than patching forward.**
  If a phase can't be made green with reasonable effort, `git reset`/`git checkout`
  back to the prior tag, reassess, and retry the phase cleanly. Do not carry a
  broken build into the next phase.

### 5. VERIFICATION CHECKLIST

Run at the end of **every** phase (and especially Phase 0 to define "green"):

- [ ] Build passes: `mvn clean verify` (or `./mvnw -B clean verify`) completes successfully.
- [ ] Existing tests stay green (e.g. the `contextLoads` Spring context test).
- [ ] App boots on the configured context-path/port:
      `http://localhost:{{SERVER_PORT}}{{CONTEXT_PATH}}`.
- [ ] H2 console loads: `http://localhost:{{SERVER_PORT}}{{CONTEXT_PATH}}/h2-console`.
- [ ] Swagger UI loads: `http://localhost:{{SERVER_PORT}}{{CONTEXT_PATH}}/swagger-ui.html`
      (springdoc 2.x also serves `/swagger-ui/index.html`).
- [ ] REST endpoints respond (exercise a representative endpoint, authenticating
      if the app requires it).

Only advance to the next phase once every box is checked.

## PROMPT TEMPLATE (end)
