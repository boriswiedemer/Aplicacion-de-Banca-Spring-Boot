# Banking Application using Java 21, Spring Boot 3, Spring Security and H2 DB

RESTful API to simulate simple banking operations. 

## Requirements

*	CRUD operations for customers and accounts.
*	Support deposits and withdrawals on accounts.
*	Internal transfer support (i.e. a customer may transfer funds from one account to another).


## Getting Started

1. Checkout the project from GitHub

```
git clone https://github.com/sbathina/BankApp

```
2. Enable Lombok support on your IDE

Refer to the following link for instructions:

```
https://projectlombok.org/setup/eclipse

```
3. Open IDE of your choice and Import as existing maven project in your workspace

```
- Import existing maven project
- Run mvn clean install
- If using STS, Run As Spring Boot App

```
4. Default port for the api is 8989


### Prerequisites

* Java 21 (LTS) - OpenJDK 21 or later
* Spring Boot 3.5.x
* Spring Tool Suite 4 or similar IDE
* [Maven](https://maven.apache.org/) - Dependency Management

### Maven Dependencies

```
spring-boot-starter-actuator
spring-boot-starter-data-jpa
spring-boot-starter-security
spring-boot-starter-web
spring-boot-devtools
h2 - Inmemory database
lombok - to reduce boilerplate code
springdoc-openapi-starter-webmvc-ui - API documentation (OpenAPI 3.0)
spring-boot-starter-test
spring-security-test

```

## API Documentation

Please find the Rest API documentation (OpenAPI 3.0) in the below url

```
http://localhost:8989/bank-api/swagger-ui/index.html

```

## H2 In-Memory Database

Make sure to use jdbc:h2:mem:testdb as your jdbc url. If you intend to you use custom database name, please
define datasource properties in application.yml

```
http://localhost:8989/bank-api/h2-console/

```

## Testing the Bank APP Rest Api

1. Please use the Swagger url to perform CRUD operations. 

2. Browse to <project-root>/src/test/resources to find sample requests to add customer and accounts.

## Automated Tests and Coverage

```
mvn clean verify
```

runs the whole suite and produces a JaCoCo report at `target/site/jacoco/index.html`. The build fails
if line or branch coverage drops below the `jacoco.line.coverage.minimum` /
`jacoco.branch.coverage.minimum` properties in `pom.xml`.

The suite consists of:

* `BankingServiceHelperTest` / `BankingServiceImplTest` - Mockito unit tests for the mappings and every
  service branch (transfers, insufficient funds, missing customer/account).
* `CustomerControllerTest` / `AccountControllerTest` - `@WebMvcTest` slices asserting routes, path
  variables, request/response JSON and propagated status codes.
* `BankingRepositoriesTest` - `@DataJpaTest` covering the `jakarta.persistence` mappings, cascades and
  derived queries against H2.
* `BankingApplicationEndToEndTest` - `@SpringBootTest` over real HTTP: basic auth enforcement, the public
  SpringDoc/H2 paths, and the customer -> account -> transfer -> transactions flow.

## Migration Notes

This application has been migrated from Java 8 to Java 11, and subsequently from Java 11 / Spring Boot 2.7.18 to Java 21 (LTS) / Spring Boot 3.5.x. See `MIGRATION_NOTES.md` for the Java 8 -> 11 migration and `docs/migration-baseline.md` for the Java 21 / Spring Boot 3 migration baseline and rollback anchors.

## Authors

* **Shyam Bathina**

