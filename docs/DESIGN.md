# Technical Design

## 1. Problem and scope

Recruiters need to store candidate profiles and quickly find the right people by keyword, pipeline stage,
skills, location and experience. The service exposes a versioned REST API covering create / view / update /
delete / search / multi-criteria filtering, with validation, consistent errors and durable storage.

Out of scope for this version (see §10): authentication, CV/file upload, audit history, UI.

## 2. Architecture

A layered monolith — the simplest structure that keeps responsibilities separate and is easy to split later.

```
HTTP ─► RequestCorrelationFilter ─► CandidateController ─► CandidateService ─► CandidateRepository ─► DB
        (request id, access log)    (HTTP + validation)    (rules, txns)       (JPA + Specifications)
                                     GlobalExceptionHandler (exceptions ─► problem+json)
```

| Layer       | Responsibility                                                         | Knows about HTTP? | Knows about JPA? |
|-------------|------------------------------------------------------------------------|-------------------|------------------|
| api         | Routing, Bean Validation, status codes, DTOs, error translation        | yes               | no               |
| service     | Business rules (email uniqueness, sort whitelist), transactions, mapping | no              | entity only      |
| repository  | Persistence, dynamic query building                                    | no                | yes              |

Decisions:
- **DTOs are Java records**, separate from the entity. The API contract can evolve independently of the
  schema, and server-managed fields (`id`, `version`, timestamps) cannot be mass-assigned by clients.
- **No interface + Impl for the service**: there is one implementation; an interface would add ceremony without value.
- **No Lombok / MapStruct**: the mapping is small and explicit; fewer annotation processors, easier to debug.
- **`open-in-view: false`**: entities never leak past the transaction; mapping happens inside the service.

## 3. Data model

```
candidate                                    candidate_skill
---------------------------------------      --------------------------
id                  BIGINT  PK identity  1─*  candidate_id BIGINT FK (ON DELETE CASCADE)
first_name          VARCHAR(100) NOT NULL     skill        VARCHAR(50)
last_name           VARCHAR(100) NOT NULL     PK (candidate_id, skill)
email               VARCHAR(255) NOT NULL UNIQUE (stored lower-case)
phone               VARCHAR(30)              INDEX (skill, candidate_id)
location            VARCHAR(100)
current_title       VARCHAR(150)
current_company     VARCHAR(150)
years_of_experience INTEGER  CHECK 0..60
status              VARCHAR(20) NOT NULL CHECK IN (NEW, SCREENING, INTERVIEWING, OFFERED, HIRED, REJECTED)
version             BIGINT   (optimistic locking)
created_at / updated_at TIMESTAMP WITH TIME ZONE
```

- **Email is the natural key**: normalised (trim + lower-case) before storage so the DB unique constraint is
  effectively case-insensitive. Checked in the service for a friendly 409, and enforced by the DB for races.
- **Skills are a separate table**, not a comma-separated column: enables indexed "has skill X" queries and
  exact matching. Normalised to lower-case so search is case-insensitive and still index-friendly.
- **Status is a constrained VARCHAR** rather than a lookup table — the set is small and stable; the CHECK
  constraint protects data integrity even for writes that bypass the application.
- **Flyway owns the schema** (`ddl-auto: validate`): schema changes are versioned, reviewed and repeatable;
  Hibernate only verifies the mapping on startup.
- **Optimistic locking** via `@Version` prevents silent lost updates; conflicts return 409.

## 4. API design

- Resource-oriented, versioned under `/api/v1` so breaking changes can ship as `/v2` side by side.
- `POST` → 201 + `Location`; `PUT` = full replace (omitted optional fields are cleared);
  `PATCH` = partial (null/absent = unchanged; `skills`, when present, replaces the set); `DELETE` → 204.
- Search is `GET /api/v1/candidates` with query parameters — cacheable, bookmarkable, idempotent.
  Multi-value params accept both `status=A&status=B` and `status=A,B`.
- **Pagination is mandatory** (default 20, max 100) and the response uses an explicit `PageResponse`
  envelope rather than Spring's `PageImpl` serialisation, which is not a stable contract.
- **Sorting is whitelisted** to scalar, indexable fields; sorting by a collection or unknown field returns 400
  instead of an expensive query or a 500.
- OpenAPI/Swagger UI is generated from the code, so docs cannot drift from the implementation.

## 5. Search and filtering

`CandidateSpecifications` builds a JPA Criteria query from optional criteria, combined with AND:

| Criterion         | SQL shape                                                                  |
|-------------------|----------------------------------------------------------------------------|
| `q`               | `lower(first||' '||last) LIKE ? OR lower(email) LIKE ? OR …` (contains)     |
| `status`          | `status IN (?)`                                                            |
| `skills` (ALL)    | `id IN (SELECT candidate_id … WHERE skill IN (?) GROUP BY id HAVING COUNT(DISTINCT skill) = n)` |
| `location`        | `lower(location) LIKE ?`                                                   |
| min/max experience| `years_of_experience >= ? / <= ?`                                          |

- All values are **bound parameters** → no SQL injection.
- **LIKE wildcards are escaped**, so searching for `%` or `_` matches literally instead of returning everything.
- The skills filter uses an **IN-subquery instead of a JOIN**, so the outer query never produces duplicate
  rows and the pagination `COUNT` stays correct and cheap (covered by a test).
- Listing a page loads skills with `default_batch_fetch_size=100` → **2 queries per page instead of N+1**.

## 6. Validation and error handling

- Bean Validation on request DTOs (`@NotBlank`, `@Email`, `@Size`, phone `@Pattern`, `@Min/@Max`) and on search
  criteria, including a cross-field rule (`minExperience <= maxExperience`). DB constraints are the last line.
- `GlobalExceptionHandler` maps every failure to RFC 9457 `application/problem+json` with `errors[]` for field
  violations, a `timestamp` and the `requestId`. Malformed JSON and bad enum values produce clear messages
  naming the field instead of Jackson internals.
- Unexpected exceptions → generic 500 body; stack trace goes only to the log, correlated by `requestId`.

## 7. Logging and observability

- `RequestCorrelationFilter` assigns/propagates `X-Request-Id`, puts it into the SLF4J MDC (every log line
  carries it) and writes one access-log line per request: method, path, status, duration.
- Incoming request ids are accepted only if they match `[A-Za-z0-9-]{1,64}` (prevents log injection).
- **PII is not logged**: only candidate ids are logged; query strings (which may contain names/emails) are not.
- Actuator `health` and `info` are exposed for liveness/readiness probes.

## 8. Security

Implemented: strict input validation and size limits, parameterised queries, LIKE escaping, no
mass-assignment, no stack traces or SQL in responses (`server.error.include-*: never`), PII-free logs,
log-injection-safe correlation ids, capped page size (limits resource exhaustion), H2 console disabled,
DB credentials via environment variables in the PostgreSQL profile.

Not implemented (deliberately, to keep the scope focused): authentication/authorisation. The production
approach would be Spring Security as an OAuth2 resource server validating JWTs from the company IdP, with
role-based access (e.g. `recruiter` read/write, `viewer` read-only) and per-tenant data isolation.

## 9. Testing strategy

A test pyramid with each layer testing what it is best at (32 tests, all run with `./mvnw test`):

1. **Unit** (`CandidateServiceTest`) — business rules in milliseconds, repository mocked.
2. **Web slice** (`CandidateControllerTest`) — HTTP contract: status codes, validation, error body, request id.
3. **JPA slice** (`CandidateSpecificationsTest`) — the generated SQL for every filter against the real
   Flyway schema, including edge cases (LIKE escaping, ALL-skills semantics, pagination totals).
4. **Integration** (`CandidateApiIntegrationTest`) — full stack: CRUD lifecycle, version increments,
   case-insensitive duplicate detection, combined filters + sort + pagination, page-size cap.

Tests use an in-memory H2 database in PostgreSQL mode and need no external services.
Next step: run the JPA/integration tests against real PostgreSQL with Testcontainers.

## 10. Evolving for significantly more users and records

The current design already avoids the classic scaling traps (mandatory pagination, capped page size,
indexes, no N+1, no JOIN fan-out, stateless service, versioned schema). Growth path, in the order I would
apply it — each step driven by measurements, not speculation:

**Stage 1 — Production baseline (10⁵–10⁶ candidates, hundreds of users)**
- Switch to PostgreSQL (profile already present) with managed backups and tuned Hikari pool.
- Run several stateless instances behind a load balancer; horizontal scaling is trivial because no state
  lives in the JVM.
- Add authentication/authorisation (§8), rate limiting at the API gateway, metrics (Micrometer → Prometheus),
  tracing (OpenTelemetry) and SLO-based alerting.
- Use `pg_trgm` GIN indexes for the `contains` keyword/location search so `LIKE '%x%'` stays index-backed.

**Stage 2 — Large data (10⁶–10⁸ candidates)**
- **Keyset (cursor) pagination** instead of OFFSET: deep pages become O(page size), and the costly
  `COUNT(*)` can be dropped or approximated.
- **Dedicated search engine** (OpenSearch/Elasticsearch): PostgreSQL stays the source of truth, changes are
  published via the **transactional outbox pattern** (or CDC with Debezium) and indexed asynchronously. This
  gives relevance ranking, fuzzy matching, synonyms ("JS" = "JavaScript"), facets/aggregations and fast
  multi-criteria filters.
- **Read replicas** for read traffic; writes stay on the primary.
- **Caching** (Redis) for hot single-candidate reads with short TTL and invalidation on update.
- Skills become a normalised reference table (`skill` + `candidate_skill`) with synonyms/taxonomy.

**Stage 3 — Very large scale / multi-tenant platform**
- Partition or shard by tenant (agency/company id), which is also the natural security boundary.
- Split into services along clear boundaries (candidate profile, search, documents/CVs, pipeline/workflow)
  communicating through events; only when team size and deployment independence justify the complexity.
- Bulk import/export as asynchronous jobs (queue + workers), never in request threads.
- Data governance: GDPR retention/erasure jobs, field-level encryption of PII, full audit log.

## 11. Trade-offs and known limitations

- H2 is the default for zero-setup evaluation; the PostgreSQL profile uses the same migration but is not
  exercised by the automated tests.
- `q` uses `LIKE '%x%'`, which cannot use a B-tree index — fine at this size, addressed in §10.
- `OFFSET` pagination and an exact `COUNT` per page — fine at this size, addressed in §10.
- PATCH cannot explicitly clear a field (null means "unchanged"); use PUT to clear. JSON Merge Patch
  (RFC 7396) would remove this limitation.
- Optimistic locking protects concurrent writes inside the server; exposing `ETag`/`If-Match` would extend
  that protection to clients editing stale data.
