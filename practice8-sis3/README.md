# Course Enrollment REST API

Spring Boot 3.3 · Java 21 (JDK 21 required) · PostgreSQL · Spring Data JPA · Flyway · JUnit 5 · Testcontainers

SIS 1 (REST API), Practice 4 (PostgreSQL + Flyway) and **SIS 2: layered architecture and test coverage**.
Keep the parent in `pom.xml` at Spring Boot **3.3.x**, which is what the course uses.

If your IntelliJ project uses another base package than `spring.sis3`, use Refactor | Rename on the package
`spring.sis3` (main and test) instead of editing files by hand.

## First-time setup

1. Create the role and the two databases (as the PostgreSQL superuser):

   ```sql
   CREATE ROLE sis1 WITH LOGIN PASSWORD 'change-me';
   CREATE DATABASE sis1_dev  OWNER sis1;
   CREATE DATABASE sis1_test OWNER sis1;
   ```

2. Give the app the password through an environment variable (it is never written in a file):

   ```
   export DB_PASSWORD=change-me          # Windows PowerShell: $env:DB_PASSWORD = "change-me"
   ```

   In IntelliJ: Run | Edit Configurations | Environment variables: `DB_PASSWORD=change-me`.

3. Run it:

   ```
   mvn spring-boot:run            # profile dev, database sis1_dev
   mvn spring-boot:run -Ptest     # profile test, database sis1_test
   ```

On the first start Flyway creates the tables and loads the seed data. Then open `http/enrollment.http`
and run it top to bottom.

### Already ran Practice 4 part 1 against `sis1_dev`?

Part 1 created the tables with `schema.sql`, so that database has tables but no Flyway history, and
Flyway refuses to start on it (`Found non-empty schema(s) "public" but no schema history table`).
Start over with a clean database:

```sql
DROP DATABASE sis1_dev;
CREATE DATABASE sis1_dev OWNER sis1;
```

Do the same for `sis1_test` if you used it. Do not "fix" this with `baseline-on-migrate`: that setting
tells Flyway to pretend an unknown schema is correct, which is exactly what Flyway is there to prevent.

## How the schema is managed

Startup order: **Flyway migrates, then Hibernate validates.**

| File (`src/main/resources/db/migration`) | What it does |
|---|---|
| `V1__init.sql` | Creates `course` and `enrollment` with all constraints and indexes (including `enrollment.version`). This is the old `schema.sql`. |
| `V2__seed_data.sql` | 8 demo courses and 9 demo enrollments. Course 7 is full on purpose; enrollment 3 is cancelled on purpose. |

- Flyway records every applied file and its checksum in the table `flyway_schema_history`.
- **Never edit a migration that has already been applied.** Flyway compares checksums and refuses to
  start. A schema change is a new file: `V3__add_something.sql`.
- `ddl-auto: validate` means Hibernate never changes the schema, it only checks that the entities match
  it. If you change an entity, you need a matching migration.
- The seed data is loaded by an ordinary migration, so it runs once, in every profile (dev and test).
  `enrolled_count` in the seed is computed from the enrollment rows, not typed by hand.

### Database rules that back up the Java code

| Rule | Where | What the API returns when it is hit |
|---|---|---|
| `enrolled_count` between 0 and `capacity` | `CHECK ck_course_enrolled` | seats are taken by an atomic UPDATE, so normally never reached |
| A student has at most one **active** enrollment per course | partial unique index `uq_enrollment_active_student_course` | 409 (`ALREADY_ENROLLED` normally, `DATA_INTEGRITY` if two requests race) |
| Course codes are unique | `UNIQUE uq_course_code` | 409 (`DUPLICATE_CODE` normally, `DATA_INTEGRITY` if two requests race) |
| Enrollment points at a real course | foreign key | 404 from the service first |
| Two requests change the **same** enrollment at once | `version` column (`@Version`) | 409 `CONCURRENT_UPDATE`; the loser is rolled back, seat change included, and may retry |

## Endpoints

| Method | Path | Notes |
|---|---|---|
| GET | `/api/v1/courses?minCredits=&page=&size=&sort=` | paged and sorted, `size` capped at 100; `sort` may be `id`, `code`, `title`, `credits`, `capacity`, `enrolledCount`, anything else gives 400 |
| GET | `/api/v1/courses/{id}` | |
| GET | `/api/v1/courses/{id}/enrollments` | active enrollments only |
| POST | `/api/v1/courses` | 201 + Location, 409 on duplicate code |
| GET | `/api/v1/enrollments/{id}` | |
| POST | `/api/v1/enrollments` | 201 + Location, 404 unknown course, 409 already enrolled or full |
| PATCH | `/api/v1/enrollments/{id}` | change status; re-enrolling takes a seat again |
| DELETE | `/api/v1/enrollments/{id}` | cancels (204) and releases the seat; 409 `ALREADY_CANCELLED` on a second call |

All errors are `application/problem+json` from one `@RestControllerAdvice`. Validation errors (400)
carry an `errors` array of `{field, message}`; conflicts (409) carry a `reason`.

## Architecture (SIS 2)

Package by feature at the top, layers inside each feature. Source dependencies point inwards:
`web -> app -> domain <- infra`. The domain depends on nothing.

```
spring.sis3
├── Sis3Application
├── shared                        framework-free helpers used by both features
│   ├── NotFoundException, InvalidRequestException
│   ├── paging/  PageQuery, PageResult      (replace Spring's Pageable/Page below the web layer)
│   ├── config/  ClockConfig                (Clock bean, so tests can fix the time)
│   └── web/     ApiExceptionHandler        (one @RestControllerAdvice, ProblemDetail errors)
├── course
│   ├── web     CourseController, CourseApiMapper, dto/ (CreateCourseRequest, CourseResponse)
│   ├── app     CourseService, CreateCourseCommand
│   ├── domain  Course, CourseRepository (port), CourseConflictException
│   └── infra   CourseEntity, SpringDataCourseRepository, JpaCourseRepository (adapter), CourseEntityMapper
└── enrollment
    ├── web     EnrollmentController, EnrollmentApiMapper, dto/
    ├── app     EnrollmentService, EnrollStudentCommand
    ├── domain  Enrollment (aggregate root), EnrollmentStatus, EnrollmentRepository (port), EnrollmentConflictException
    └── infra   EnrollmentEntity, SpringDataEnrollmentRepository, JpaEnrollmentRepository (adapter), EnrollmentEntityMapper
```

### SIS 2 checklist: where each item lives

| Requirement | Where |
|---|---|
| Separate layers: web, app, domain, infra | the four sub-packages of `course` and `enrollment` |
| Controllers never call repositories directly | controllers only use `*Service` and `*ApiMapper` |
| DTOs at the API edge, no `@Entity` in any response | `*/web/dto/*`; entities exist only in `*/infra` |
| Mappers DTO <-> domain <-> entity | `CourseApiMapper`, `EnrollmentApiMapper` (DTO <-> domain), `CourseEntityMapper`, `EnrollmentEntityMapper` (domain <-> entity) |
| Business rules in domain objects and services | `Course.create` (validation), `Enrollment.cancel/activate` (status rules); `EnrollmentService` (seat counter, one active enrollment) |
| Unit tests for the service layer, no Spring context | `CourseServiceTest`, `EnrollmentServiceTest` (+ `CourseTest`, `EnrollmentTest` for the domain) |
| MockMvc slice tests for the web layer | `CourseControllerTest`, `EnrollmentControllerTest` (`@WebMvcTest`) |
| One repository test against real PostgreSQL | `PersistenceIntegrationTest` (`@DataJpaTest` + Testcontainers) |

### Design decisions

- **Three models, two kinds of mapper.** The API (`CourseResponse`), the domain (`Course`) and the database
  (`CourseEntity`) can change independently. The mappers are hand-written: the domain objects have no setters
  and are rebuilt through `restore()`, and there are only four small mappers. MapStruct would also work,
  but adds an annotation processor for very little code.
- **Hexagonal for both features.** The domain defines the ports (`CourseRepository`, `EnrollmentRepository`),
  the `Jpa*Repository` classes are the adapters. That is why the service tests can use an in-memory adapter
  (`src/test/.../support`) instead of a database. Enrollment has real rules; Course has few, but keeping
  both features in the same shape makes the project easier to read.
- **Enrollment refers to its course by id.** No `@ManyToOne`, no lazy loading, no join fetch, no N+1:
  `EnrollmentEntity` has a plain `course_id` column (the foreign key still exists in V1).
- **Seat counting stays atomic.** `reserveSeat` is one `UPDATE ... WHERE enrolled_count < capacity`, so it
  lives in the adapter as a port method; a domain object cannot do that safely under concurrency.
- **Optimistic locking.** `@Version` on `EnrollmentEntity`, and the version travels through the domain object.
  Saving a stale copy gives 409 `CONCURRENT_UPDATE`, and the seat change of that transaction is rolled back.
- **Stable paging.** `JpaCourseRepository` always adds `id` as the last sort key and only accepts sort
  properties from a whitelist (400 otherwise, so `?sort=password` can never reach the database).
- **Time is injected.** `EnrollmentService` takes a `Clock`, so tests use a fixed one.
- **Transactions** are declared on the application services only. Domain and adapters declare none.

## Tests

```
mvn verify                     # all tests; needs Docker running for PersistenceIntegrationTest
mvn test -Dtest='CourseTest,EnrollmentTest,*ServiceTest,*ControllerTest'   # fast tests, no Docker
```

| Test class | Kind | Needs |
|---|---|---|
| `CourseTest`, `EnrollmentTest` | domain rules, plain JUnit | nothing |
| `CourseServiceTest`, `EnrollmentServiceTest` | service layer, in-memory adapters | nothing (no Spring) |
| `CourseControllerTest`, `EnrollmentControllerTest` | `@WebMvcTest` + MockMvc, services mocked | nothing (no database) |
| `PersistenceIntegrationTest` | `@DataJpaTest` on PostgreSQL 16 in Docker; Flyway runs V1 and V2 first | Docker; skipped (not failed) without it |

The repository test also proves the migrations: the seed data, the counters, the partial unique index,
the optimistic lock and the sort whitelist are all checked on the real database.

## Practice 5 (aspect + cache)

See `PRACTICE5.md`. Run `mvn test -Dtest=ServiceLoggingAspectTest,CourseCachingTest`.
To see the aspect's entry lines too, set `logging.level.spring.sis3.shared.aop=DEBUG`.
Coverage: `mvn verify` writes `target/site/jacoco/index.html` (JaCoCo 0.8.12; use JDK 21, not 26).

## Practice 6 (Swagger UI + resilient outbound call)

See `PRACTICE6.md`. Swagger UI: http://localhost:8080/swagger-ui.html. Fake external service: `java tools/ScheduleStub.java`.
Tests: `mvn test -Dtest='RestScheduleProviderTest,ScheduleClientTimeoutTest,ScheduleServiceTest,ScheduleControllerTest'`.

## SIS 3 (events, retry + circuit breaker)

See `SIS3.md`.

### Kafka locally

```
docker compose up -d kafka          # one KRaft broker on localhost:29092 (compose.yaml in this folder); start it BEFORE the app (needs .env, see Practice 8)
docker exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list     # after the app has started:
                                                                                              # enrollment.enrolled and enrollment.enrolled.DLT
docker compose down                 # stop
```
The app creates both topics itself (3 partitions each). Start Kafka first: without a broker the app may wait up to about
30 seconds at startup (topic creation), then runs with connection warnings. Enrolling still works: the event waits in the `outbox_event` table (transactional outbox, V4) and is sent when Kafka is back.

New tests: `RestScheduleProviderTest` stays Docker-free; `KafkaFlowIntegrationTest` uses an in-JVM broker (no Docker);
`PersistenceIntegrationTest` (needs Docker) now also covers the V3 and V4 (outbox) tables; `OutboxRelayTest` (no Docker) covers the recorder and the relay rules.

## Practice 7 (security: users, BCrypt, JWT login, role rules)
See `PRACTICE7.md`. Login `POST /api/v1/auth/login` (demo accounts `student` / `student123`, `admin` / `admin123`), then send
`Authorization: Bearer <accessToken>`. Reading courses is public; creating a course needs ADMIN; enrolling needs STUDENT; the rest
needs any valid token. Proof by hand: `http/security.http`. The other requests in `http/enrollment.http` log in first.

## Troubleshooting

| Message | Cause and fix |
|---|---|
| `Could not resolve placeholder 'DB_PASSWORD'` | The environment variable is not set in the shell or run configuration that starts the app. |
| `Failed to determine a suitable driver class` | The Spring profile was not applied (`spring.profiles.active` holds an unresolved `@...@`). Reload the Maven project, or run with `--spring.profiles.active=dev` / set `SPRING_PROFILES_ACTIVE=dev`. |
| `Found non-empty schema(s) "public" but no schema history table` | The database was created by part 1's `schema.sql`. Drop and recreate it (see above). |
| `Unsupported Database: PostgreSQL ...` | `flyway-database-postgresql` is missing from `pom.xml`. |
| `Validate failed: Migrations have failed validation` / checksum mismatch | An applied migration was edited. Restore it, or for a throwaway dev database drop and recreate the database. |
| `Schema-validation: missing table / wrong column type` | An entity and the migrations disagree. Fix the entity or add a migration. |
| `jwt.private-key and jwt.public-key are required` | No JWT keys and the dev/test profile is not active (the `jwt.allow-ephemeral-key` setting lives there). Activate the profile, or set `JWT_PRIVATE_KEY` / `JWT_PUBLIC_KEY` (see `PRACTICE7.md`). |
| Every call returns 401 after a restart | In dev the signing key is generated at startup, so old tokens are invalid: log in again. |
| Warning that this PostgreSQL version is newer than the Flyway version | Only a warning. It still migrates. |

## What was checked

Run for real by the author of this zip: the domain tests and the service tests (30 tests, in plain Java with
small stand-ins for JUnit, because Maven Central was not reachable from the build environment). They pass, and a
deliberate break of the service code made 8 of them fail, so they do detect mistakes. `V1` and `V2` were applied
on PostgreSQL 16 (constraints, partial unique index, seed counters, atomic seat UPDATE under two sessions),
and the Practice 4 version (same migrations) started cleanly with Flyway and Hibernate `validate`, as its start-up log shows.

**Not run before delivery:** Practice 5 (aspect, cache, JaCoCo) and the Spring parts of SIS 2 (controllers, mappers, JPA adapters, the MockMvc tests
and `PersistenceIntegrationTest`). They were checked for syntax and for references between the project's own
classes, but never compiled against Spring or executed. Run `mvn clean verify` once; if a test fails, the
message tells which expectation was wrong, and it is quicker to fix than to guess.

## Not included

- Course update and delete endpoints (create and read only), and no list-all endpoint for enrollments.
- No `Idempotency-Key` handling on POST.
- No MapStruct (hand-written mappers, see above).

## Practice 8 (Docker: Dockerfile and Compose)
See `PRACTICE8.md`. `copy .env.example .env`, set `DB_PASSWORD`, then `docker compose up --build`: the service, PostgreSQL 16 and
Kafka start in health-checked order (API on http://localhost:8080). `docker compose down` keeps the database, `down -v` deletes it.
The Kafka broker for IntelliJ development is the same file: `docker compose up -d kafka` (localhost:29092; create `.env` first, Compose reads it for every service).
