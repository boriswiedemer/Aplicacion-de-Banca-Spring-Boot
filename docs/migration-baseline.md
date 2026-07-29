# Migration Baseline (Phase 0)

Rollback anchor for the Java 11 / Spring Boot 2.7.18 -> Java 21 / Spring Boot 3.5.x migration.

## Baseline configuration

| Item | Value |
| --- | --- |
| JDK | Temurin/OpenJDK 11.0.31 |
| `java.version` / `maven.compiler.release` | 11 |
| Enforcer `requireJavaVersion` | `[11,)` |
| Spring Boot parent | 2.7.18 |
| SpringDoc | `org.springdoc:springdoc-openapi-ui:1.6.15` |
| Persistence annotations | `javax.persistence.*` |
| Spring Security | 5.7.x, `WebSecurityConfigurerAdapter` |
| Explicit `jaxb-runtime` | `org.glassfish.jaxb:jaxb-runtime:2.3.8` |

## Baseline verification

`./mvnw -B clean verify` on JDK 11:

```
[INFO] Running com.coding.exercise.bankapp.BankingApplicationTests
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

`BankingApplicationTests.contextLoads` passes; the Spring context starts on Java 11.0.31.

## Rollback

Every migration phase is a standalone commit:

- Phase 1 (Java 17, still Spring Boot 2.7.18) is a safe standalone stopping point.
- Reverting the Phase 2 commits returns the project to that Java 17 / Spring Boot 2.7 state.
- Reverting Phase 1 as well returns to this baseline.
