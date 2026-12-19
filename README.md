# Candidate Management Service

A Java 21 / Spring Boot 3.5 REST service to **create, view, update, delete, search and filter** candidate information,
with validation, consistent error responses, persistent storage, structured logging and automated tests.

- Design document: [docs/DESIGN.md](docs/DESIGN.md)
- AI usage document: [docs/AI_USAGE.md](docs/AI_USAGE.md)
- Answers to every question in the assignment brief: [ANSWERS.txt](ANSWERS.txt)

## Tech stack

| Concern        | Choice                                                         |
|----------------|----------------------------------------------------------------|
| Language       | Java 21                                                        |
| Framework      | Spring Boot 3.5 (Web MVC, Data JPA, Validation, Actuator)      |
| Persistence    | H2 file database by default (zero setup); PostgreSQL profile   |
| Schema         | Flyway migrations (`src/main/resources/db/migration`)          |
| API docs       | springdoc-openapi (Swagger UI)                                 |
| Tests          | JUnit 5, Mockito, Spring MockMvc, `@DataJpaTest`, AssertJ      |
| Build          | Maven (wrapper included: `mvnw` / `mvnw.cmd`)                  |

## Prerequisites

- JDK 21 (`JAVA_HOME` set). No Maven install needed — use the wrapper.
- Optional: Docker, only if you want to run against PostgreSQL.

## Run

```bash
# Linux / macOS
./mvnw spring-boot:run

# Windows
mvnw.cmd spring-boot:run
```

Or build a jar and run it:

```bash
./mvnw clean package
java -jar target/candidate-management-service-1.0.0.jar
```

The service starts on `http://localhost:8080`.

| URL                                        | Purpose                     |
|--------------------------------------------|-----------------------------|
| http://localhost:8080/swagger-ui.html      | Interactive API docs        |
| http://localhost:8080/v3/api-docs          | OpenAPI JSON                |
| http://localhost:8080/actuator/health      | Health check                |

Data is persisted to `./data/candidates.mv.db` (relative to the working directory) and survives restarts.
Delete the `data/` folder to start fresh.

### Run against PostgreSQL (optional)

```bash
docker compose up -d
./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres
```

Connection settings can be overridden with `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `DB_POOL_SIZE`.
The same Flyway migration is used for H2 and PostgreSQL.

## Test

```bash
./mvnw test
```

32 automated tests in four layers:

| Test class                      | Type               | What it covers                                                         |
|---------------------------------|--------------------|------------------------------------------------------------------------|
| `CandidateServiceTest`          | Unit (Mockito)     | Business rules: normalisation, duplicate email, not-found, PATCH, sort whitelist |
| `CandidateControllerTest`       | Web slice (MockMvc)| HTTP status codes, validation errors, problem+json contract, request id |
| `CandidateSpecificationsTest`   | JPA slice (H2)     | Every search filter against real SQL + Flyway schema, LIKE escaping, pagination totals |
| `CandidateApiIntegrationTest`   | Full integration   | End-to-end CRUD lifecycle, search/sort/paginate, conflicts, page-size cap |

## API

Base path: `/api/v1/candidates`

| Method | Path        | Description                                    | Success |
|--------|-------------|------------------------------------------------|---------|
| POST   | `/`         | Create a candidate                             | 201 + `Location` header |
| GET    | `/{id}`     | Get one candidate                              | 200 |
| GET    | `/`         | Search / filter / sort / paginate              | 200 |
| PUT    | `/{id}`     | Full replace                                   | 200 |
| PATCH  | `/{id}`     | Partial update (null/absent = unchanged)       | 200 |
| DELETE | `/{id}`     | Delete                                         | 204 |

### Search parameters (all optional, combined with AND)

| Param            | Example                         | Behaviour                                                    |
|------------------|---------------------------------|--------------------------------------------------------------|
| `q`              | `q=smith`                       | Case-insensitive "contains" on full name, email, title, company |
| `status`         | `status=NEW,SCREENING`          | Any of the given statuses                                    |
| `skills`         | `skills=java,sql`               | Candidate must have **all** skills (case-insensitive)        |
| `location`       | `location=berlin`               | Case-insensitive "contains"                                  |
| `minExperience`  | `minExperience=3`               | Years of experience ≥ value                                  |
| `maxExperience`  | `maxExperience=8`               | Years of experience ≤ value                                  |
| `page`, `size`   | `page=0&size=20`                | Zero-based page; size capped at 100                          |
| `sort`           | `sort=lastName,asc`             | Allowed: id, firstName, lastName, email, location, yearsOfExperience, status, createdAt, updatedAt |

Statuses: `NEW`, `SCREENING`, `INTERVIEWING`, `OFFERED`, `HIRED`, `REJECTED`.

### Examples

```bash
# Create
curl -i -X POST http://localhost:8080/api/v1/candidates \
  -H "Content-Type: application/json" \
  -d '{"firstName":"Jane","lastName":"Doe","email":"jane.doe@example.com","phone":"+49 30 1234567",
       "location":"Berlin","currentTitle":"Backend Engineer","currentCompany":"Acme",
       "yearsOfExperience":5,"skills":["Java","Spring","SQL"]}'

# View
curl http://localhost:8080/api/v1/candidates/1

# Search: Java + SQL engineers in Berlin with 3-8 years, sorted by last name
curl "http://localhost:8080/api/v1/candidates?skills=java,sql&location=berlin&minExperience=3&maxExperience=8&sort=lastName,asc"

# Move to the next pipeline stage
curl -X PATCH http://localhost:8080/api/v1/candidates/1 \
  -H "Content-Type: application/json" -d '{"status":"INTERVIEWING"}'

# Delete
curl -X DELETE http://localhost:8080/api/v1/candidates/1
```

### Error format

All errors use RFC 9457 `application/problem+json`, with a correlation id that also appears in the server log:

```json
{
  "type": "about:blank",
  "title": "Validation failed",
  "status": 400,
  "detail": "One or more fields are invalid",
  "instance": "/api/v1/candidates",
  "errors": [{ "field": "email", "message": "must be a well-formed email address" }],
  "timestamp": "2026-12-19T06:49:00.521Z",
  "requestId": "8e538843-ff10-4e23-84a0-9acef97b1a9e"
}
```

| Status | When |
|--------|------|
| 400 | Validation failure, malformed JSON, bad enum/number, unsupported sort field, min > max experience |
| 404 | Candidate not found / unknown path |
| 405 / 415 | Wrong HTTP method / content type |
| 409 | Email already used by another candidate, concurrent modification |
| 500 | Unexpected error (no internals leaked; details in log under the `requestId`) |

## Project structure

```
src/main/java/com/recruit/candidates
├── api/                 REST controller, global exception handler, DTOs (records)
├── config/              Request-id/access-log filter, OpenAPI config
├── domain/              JPA entity and enum
├── exception/           Domain exceptions
├── repository/          Spring Data repository + dynamic search Specifications
├── service/             Business logic, transactions, DTO <-> entity mapping
└── util/                Input normalisation shared by write and search paths
src/main/resources
├── application.yml, application-postgres.yml
└── db/migration/V1__create_candidate_tables.sql
```
