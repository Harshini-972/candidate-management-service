# AI-Assisted Development

## Tool used

GitHub Copilot in VS Code (agent mode), used as a pair programmer with access to the terminal so it could
compile, run the tests and exercise the running application. Every artefact was reviewed before being kept.

## Where and how AI was used

| Phase | How AI was used |
|-------|-----------------|
| Requirements | Extracted the assignment PDF to text and turned it into a checklist of functional and non-functional requirements. |
| Design | Proposed the stack, layering, data model, API shape and search approach; I reviewed the options and trade-offs (see below). |
| Implementation | Generated the entity, Flyway migration, DTOs, service, Specifications, controller, exception handler and logging filter. |
| Tests | Generated unit, web-slice, JPA-slice and integration tests from the requirement checklist, including edge cases. |
| Build/verification | Ran `mvnw test`, read the failures, fixed them; started the packaged jar and called the real endpoints. |
| Documentation | Drafted README, design document and this document from the actual code. |

## How the output was validated

1. **Compilation and the test suite** — nothing was accepted until `./mvnw test` was green (32 tests).
2. **Tests that check behaviour, not just coverage** — e.g. LIKE wildcard escaping, "must have ALL skills",
   pagination totals with the skills filter, case-insensitive duplicate e-mail, version increments.
3. **Running the real application** — packaged the jar, called health, create, search, a deliberately
   invalid request (to see the real problem+json body), `/v3/api-docs` and Swagger UI; restarted the
   application and re-read the record to confirm **data persists across restarts**; checked log lines carry
   the request id and contain no PII.
4. **Line-by-line review** of generated code for correctness, security (injection, mass assignment,
   information leakage, log injection) and Spring/Hibernate pitfalls (N+1, open-in-view, enum mapping).

## Changes made to AI-generated output

- **Compilation error in a generated test**: `verify(repository, never()).delete(any())` was ambiguous because
  Spring Data 3.5's `JpaSpecificationExecutor` adds `delete(Specification)`. Fixed with `any(Candidate.class)`.
- **Build environment**: the first build failed because the machine's default Maven mirror was unreachable;
  dependencies were resolved from Maven Central instead, and a Maven wrapper was added so reviewers need no
  local Maven install.
- **Search query shape**: a straightforward JOIN on skills was replaced by an `IN (… GROUP BY … HAVING COUNT)`
  subquery to avoid duplicate rows and wrong pagination counts, and a test was added to prove it.
- **LIKE escaping** added so user input `%` / `_` is matched literally (a test proves it).
- **Enum column type** pinned to VARCHAR (`@JdbcTypeCode`) so Hibernate's schema validation matches the Flyway
  DDL on both H2 and PostgreSQL.
- **Pagination response**: replaced direct `Page` serialisation with an explicit `PageResponse` record (stable contract).
- **Logging**: query strings removed from access logs and e-mails removed from exception messages (PII).
- **Request id**: incoming `X-Request-Id` values are validated against a strict pattern to prevent log injection.
- Code clean-up such as replacing fully-qualified class names with imports.

## Where an AI suggestion was not followed, and why

| Suggestion / common default | Decision | Reason |
|-----------------------------|----------|--------|
| Add Spring Security with JWT now | Deferred, documented in design §8 | Without a real identity provider it would be a mock that adds complexity but no real security; better to show the intended design. |
| `ddl-auto=update` for convenience | Rejected → Flyway + `validate` | Uncontrolled schema changes are unsafe in production; migrations are versioned and reviewable. |
| Lombok and MapStruct | Not used | Records + a small explicit mapper are easy to read and debug without annotation processors. |
| `CandidateService` interface + `Impl` class | Not used | One implementation; Mockito mocks classes fine. |
| JOIN-based skill filter with `DISTINCT` | Rejected → subquery | DISTINCT + pagination + count is slower and error-prone. |
| ETag / If-Match concurrency control | Deferred | `@Version` already prevents lost updates server-side; documented as the next step. |

## Reflection

AI was most valuable for speed (boilerplate, test scaffolding, documentation drafts) and as a reviewer to
challenge decisions. The parts that needed the most human judgement were the query design, security/PII
details, and deciding what *not* to build. Everything in the repository is understood and can be explained,
changed and debugged without the tool.
