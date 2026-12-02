# SIS 2 theory: layered architecture and tests (Course Enrollment project)

Course: INFT3132 Backend Framework. Spring. Project: course enrollment API, package `spring.sis1`.
How to read this: every section says WHAT it is, WHERE it is in the project, and WHY it was used.

---------------------------------------------------------------------------------------------------

## 0. What SIS 2 asks (slide 33)

1. Separate layers: web, app, domain, infra.
2. Controllers never call repositories directly.
3. DTOs at the API edge, no @Entity in any response.
4. Mappers between DTO, domain object and entity.
5. Business rules in domain objects and services.
6. Unit tests for the service layer (no Spring context).
7. MockMvc slice tests for the web layer.
8. One repository test against a real database.

Everything below explains how each point was solved.

---------------------------------------------------------------------------------------------------

## 1. The big picture: layers and the dependency rule

```
HTTP request
   |
 WEB      controller + DTOs + API mapper      (knows HTTP and JSON)
   |
 APP      service (use cases, transactions)   (knows the use case, not HTTP, not SQL)
   |
 DOMAIN   Course, Enrollment, ports           (knows only business rules, plain Java)
   ^
 INFRA    JPA entity, Spring Data, adapter    (knows SQL/JPA, implements the domain's ports)
```

Rule: source code dependencies point INWARD, toward the domain.
- web imports app and domain. app imports domain. infra imports domain.
- domain imports NOTHING from Spring or JPA. (Check: no `org.springframework` import in `*/domain/*.java`.)

WHY: when the database, the framework or the JSON format changes, the business rules do not have to
change. Also, rules in plain Java are tested with plain JUnit in milliseconds.

### Package by feature (slide 25)
Top level = feature (bounded context), layers inside:

```
spring.sis1
  course/      web, app, domain, infra
  enrollment/  web, app, domain, infra
  shared/      helpers used by both
```
WHY not "package by layer" (controller/, service/, repository/, entity/): one feature gets scattered
over four folders, and package-private visibility stops meaning anything.

---------------------------------------------------------------------------------------------------

## 2. Domain-driven design building blocks (slides 18-22) and where they are

| Concept | Meaning | In the project |
|---|---|---|
| Entity (DDD) | Has an identity that persists while data changes; equal by id | `Course`, `Enrollment` |
| Aggregate root | The one object outside code goes through; it guards the rules | `Enrollment` (status rules), `Course` (valid data) |
| Value object | Defined only by values, immutable | not used (see "honest limits") |
| Repository | Collection-like access to whole aggregates, ONE per aggregate root | ports `CourseRepository`, `EnrollmentRepository` |
| Application service | Orchestrates one use case: load, call domain, save, transaction | `CourseService`, `EnrollmentService` |
| Domain service | Business rule that belongs to no single object | not needed here (see below) |
| Bounded context | Boundary where one model and one language stay consistent | the project is one context; `course` and `enrollment` are two features in it |

Important: DDD "entity" is not the same as JPA `@Entity`. A DDD entity is about identity. `@Entity` is
only a database mapping. In this project they are two different classes on purpose (see section 4).

### Anemic model vs rich model (slide 18)
- Anemic (what SIS 1 had): entity = data only, `Service` contains every rule, any class can change
  fields, rules get copied in several places and drift apart.
- Rich (now): rules live in the object that owns the data.

Where the rules are now:
- `Course.create(...)` rejects credits outside 1..6, capacity <= 0, blank or too long code/title.
- `Enrollment.cancel()` throws `ALREADY_CANCELLED` if the enrollment is not active.
- `Enrollment.activate()` throws `ALREADY_ENROLLED` if it is already active.
- No setters on either class. New objects come from `create()`/`start()`; stored ones from `restore()`.

WHY: a rule written once cannot be forgotten in a second controller or a batch job, and it is tested
with `new Enrollment(...)` and no framework.

### Reference other aggregates by id (slide 21)
`Enrollment` holds `courseId` (a number), NOT a `Course` object. In JPA, `EnrollmentEntity` has a plain
`course_id` column, not `@ManyToOne`.
WHY: no lazy-loading graphs, no N+1 queries, no LazyInitializationException, the two features are not
coupled. (The foreign key still exists in the database, in `V1__init.sql`.)

### Where each rule lives, and why there
| Rule | Where | Why there |
|---|---|---|
| Valid course data | `Course.create` | needs only the object's own values |
| Cancel only an active enrollment | `Enrollment.cancel` | needs only the object's own status |
| Course must exist | `EnrollmentService.requireCourse` | needs a lookup in another aggregate |
| One active enrollment per student and course | `EnrollmentService.rejectIfAlreadyEnrolled` + unique index in V1 | needs the store; the index closes the race |
| Course not full | `EnrollmentService.takeSeat` -> atomic UPDATE | must be atomic in the database |

Rule of thumb: if the rule needs only the object's own data, it goes into the domain object. If it needs
to read other data, it goes into the application service.

---------------------------------------------------------------------------------------------------

## 3. Hexagonal architecture: ports and adapters (slide 26)

- PORT = an interface the domain/app needs, defined by the domain.
  `course/domain/CourseRepository`, `enrollment/domain/EnrollmentRepository`.
- ADAPTER = a class that implements the port with a concrete technology.
  `course/infra/JpaCourseRepository`, `enrollment/infra/JpaEnrollmentRepository` (Spring Data JPA).
- The Spring Data interfaces (`SpringDataCourseRepository`, `SpringDataEnrollmentRepository`) are now an
  implementation detail hidden inside the adapter.

```java
// domain: plain Java
public interface EnrollmentRepository { Optional<Enrollment> findById(long id); ... }
// infra: adapter
@Repository
public class JpaEnrollmentRepository implements EnrollmentRepository { ... uses SpringData + mapper ... }
```

WHY (payoff): the service tests use a SECOND adapter, `InMemoryCourseRepository` and
`InMemoryEnrollmentRepository` (in `src/test/.../support`): a map instead of a database. So
`EnrollmentServiceTest` runs without Spring and without PostgreSQL. This is dependency inversion from
week 3 applied to the whole application.

Cost: two models (domain + entity) and a mapper. Slide 27 says to use this fully only where rules are rich.
Here both features use the same shape, to keep the project consistent and easy to explain.

Where "driving" and "driven" sides are:
- driving (comes in): REST controllers.
- driven (goes out): the JPA adapters (database).

---------------------------------------------------------------------------------------------------

## 4. Three models and the mappers (slide 28)

```
JSON  <->  DTO (CourseResponse)  <->  domain (Course)  <->  entity (CourseEntity)  <->  table
            web/dto                    domain                  infra
            CourseApiMapper                                    CourseEntityMapper
```

| Model | Class example | Annotations | Changes when |
|---|---|---|---|
| API (DTO) | `CourseResponse`, `CreateCourseRequest` | Bean Validation | the API contract changes |
| Domain | `Course` | none | business rules change |
| Persistence | `CourseEntity` | `@Entity`, `@Column` | the table changes |

Mappers:
- `CourseApiMapper`, `EnrollmentApiMapper` (web): DTO <-> domain (request -> command, domain -> response).
- `CourseEntityMapper`, `EnrollmentEntityMapper` (infra): domain <-> entity.

WHY three models: they change for different reasons. Returning `@Entity` from a controller (anti-pattern
#1, slide 29) leaks columns, can trigger lazy loading inside Jackson, and ties the API to the schema.

WHY hand-written mappers and not MapStruct: the domain objects have no setters and are rebuilt through
`restore(...)`, and there are only four small mappers. MapStruct would add an annotation processor and
configuration for very little code. MapStruct is a valid alternative (it generates the same plain getter
code at compile time and can fail the build on an unmapped field).

Commands: `CreateCourseCommand`, `EnrollStudentCommand` (app layer records). The controller turns the
request DTO into a command, so the service does not depend on the HTTP request shape.

---------------------------------------------------------------------------------------------------

## 5. Persistence details

### 5.1 JPA entity and Spring Data (week 5)
- `CourseEntity`, `EnrollmentEntity`: `@Entity`, `@Table`, `@Id`, `@GeneratedValue(IDENTITY)`,
  `@Column`, `@Enumerated(EnumType.STRING)`, a protected no-arg constructor for Hibernate.
- Why `EnumType.STRING`: stores `ENROLLED` not `0`; adding or reordering enum values cannot corrupt data.
- Why IDENTITY: the database generates the id (simple; cost: Hibernate cannot batch inserts).
- Derived queries: `existsByCode`, `findByCreditsGreaterThanEqual(int, Pageable)`,
  `findFirstByStudentIdAndCourseIdAndStatus`, `findByCourseIdAndStatusOrderByIdAsc`. Spring parses the
  method name into a query at startup.

### 5.2 Atomic seat counter (`@Modifying @Query`)
```java
@Modifying
@Query("update CourseEntity c set c.enrolledCount = c.enrolledCount + 1 "
     + "where c.id = :id and c.enrolledCount < c.capacity")
int reserveSeat(long id);
```
- One SQL statement does check AND write. Two requests for the last seat cannot both succeed: the second
  updates 0 rows and `reserveSeat` returns false -> `COURSE_FULL` (409).
- WHY not "read the course, check in Java, save": two requests can both read "1 seat left" and both save.
  That is a lost update / race condition.
- No `clearAutomatically`: it would detach managed entities in the same transaction.
- A bulk UPDATE bypasses the persistence context, so an entity loaded earlier in the same transaction
  shows the old counter. The tests call `em.clear()` before re-reading.
- `releaseSeat` mirrors it and is guarded at 0, so the counter never goes negative.
- Port methods: `CourseRepository.reserveSeat/releaseSeat`. This logic is in the adapter on purpose: a
  domain object cannot do an atomic database operation.

### 5.3 Optimistic locking (`@Version`)
- `EnrollmentEntity.version` (column `version BIGINT NOT NULL DEFAULT 0` in V1). Hibernate adds
  `WHERE version = ?` to every UPDATE and increments it.
- The domain `Enrollment` carries `version` through, so a stale copy is detected when saved.
- Problem it solves: two simultaneous cancels of the same enrollment would both release a seat and
  `enrolled_count` would drop below the real number. With `@Version` the second save fails
  (`OptimisticLockingFailureException`), its transaction rolls back (the seat change too), and the client
  gets 409 `CONCURRENT_UPDATE`.
- Optimistic = "assume no conflict, detect it at save". Pessimistic = lock rows up front (not used).
- `save` with an id: Spring Data sees an id and a primitive `long` version, treats it as existing, and
  calls `merge`. Hibernate loads the stored row and throws `StaleObjectStateException` if the versions differ.
- `saveAndFlush` in `JpaEnrollmentRepository`: runs the SQL immediately, so a version conflict or a
  unique-index violation surfaces inside the method, and the returned object already has the new version.

### 5.4 Database constraints as the last line of defence (V1)
- `uq_course_code` UNIQUE: duplicate code -> `DataIntegrityViolationException` -> 409.
- Partial unique index `uq_enrollment_active_student_course (student_id, course_id) WHERE status='ENROLLED'`:
  a student has at most one ACTIVE enrollment per course, but cancelled rows are history and may repeat.
- CHECK constraints: credits 1..6, capacity > 0, `enrolled_count` between 0 and capacity, status values.
- WHY: Java checks can lose a race; constraints cannot.

### 5.5 Transactions (`@Transactional`)
- Declared only on the application services (`CourseService`, `EnrollmentService`).
  Domain and adapters declare none. The service is the "unit of work" boundary.
- `readOnly = true` on reads: documents intent and lets Hibernate skip dirty checking.
- Write methods: if anything throws, everything rolls back. Example: `enroll` takes a seat, then the INSERT
  fails on the unique index -> the seat is given back automatically.
- Honest note: on `CourseService.create` and the simple reads it is mostly convention (each repository
  call is already transactional). It matters in `EnrollmentService`.
- `spring.jpa.open-in-view: false`: no database access outside the service layer, so mistakes show up
  immediately instead of hiding behind a lazy load in the controller.

### 5.6 Paging
- Web: `Pageable` (from `?page&size&sort`), capped by `spring.data.web.pageable.max-page-size: 100`.
- Below the web layer the framework-free `PageQuery` and `PageResult` are used (`shared/paging`), so
  the app and domain never import Spring Data. `CourseApiMapper.toPageQuery` converts, and
  `toPagedModel` builds the response (`PagedModel`: `content` + `page{size,number,totalElements,totalPages}`).
- Sort whitelist in `JpaCourseRepository`: only `id, code, title, credits, capacity, enrolledCount`.
  Anything else -> `InvalidRequestException` -> 400. WHY: no internal column names leak, no 500 from
  `?sort=password`.
- `id` always added as the LAST sort key. WHY: sorting by a non-unique column (credits) alone gives an
  unstable order; rows can repeat or disappear between pages.

### 5.7 Flyway (week 6, recap)
- `V1__init.sql` schema, `V2__seed_data.sql` demo data. Flyway runs first, Hibernate `validate` second.
- `ddl-auto: validate`: Hibernate only checks the entities match the schema; it never changes it.
- Never edit an applied migration (checksum); add `V3__...` instead.
- Every entity change needs a matching migration (that is why `version` is in V1).

---------------------------------------------------------------------------------------------------

## 6. Web layer

- Controllers (`CourseController`, `EnrollmentController`): only talk to services and mappers.
- `@RestController`, `@RequestMapping`, `@GetMapping/@PostMapping/@PatchMapping/@DeleteMapping`.
- Bean Validation on request records: `@NotBlank`, `@Pattern`, `@Min/@Max`, `@Positive`, `@NotNull`;
  `@Valid @RequestBody` triggers it; `@PathVariable @Positive long id` validates path variables.
- Status codes: 200 read/update, 201 + `Location` on create, 204 on delete (cancel), 400 validation,
  404 not found, 409 conflict.
- `fail-on-unknown-properties: true`: an unknown JSON field is a 400 (blocks over-posting).

### Error handling: one `@RestControllerAdvice` (`shared/web/ApiExceptionHandler`)
Returns RFC 7807 `ProblemDetail` (`application/problem+json`).

| Exception | Status | reason |
|---|---|---|
| `NotFoundException` | 404 | |
| `EnrollmentConflictException` | 409 | `ALREADY_ENROLLED`, `ALREADY_CANCELLED`, `COURSE_FULL` |
| `CourseConflictException` | 409 | `DUPLICATE_CODE` |
| `DataIntegrityViolationException` | 409 | `DATA_INTEGRITY` (lost race on a unique index) |
| `OptimisticLockingFailureException` | 409 | `CONCURRENT_UPDATE` |
| `InvalidRequestException` | 400 | domain rule broken / unsupported sort |
| validation errors | 400 | `errors: [{field, message}]` |
| anything else | 500 | generic message, details only in the log |

- Why it extends `ResponseEntityExceptionHandler`: it already maps standard Spring MVC exceptions.
- Why two overrides: since Spring 6.1, a method with ANY directly constrained parameter (like
  `@PathVariable @Positive long id`) reports ALL its validation failures, including those of the
  `@Valid` body, through `HandlerMethodValidationException` instead of `MethodArgumentNotValidException`.
  Both are overridden so every 400 has the same shape. (`getAllValidationResults()` is the Spring 6.1 name;
  Spring 6.2 renamed it.)

### Time
`EnrollmentService` takes a `java.time.Clock` (bean in `shared/config/ClockConfig`). WHY: tests use a fixed
clock, so `enrolledAt` is predictable; no hidden `now()` calls.

---------------------------------------------------------------------------------------------------

## 7. Testing theory and where each test is

Test pyramid: many fast tests at the bottom, few slow ones at the top.

| Level | Class | Tool | Needs | What it proves |
|---|---|---|---|---|
| Domain | `CourseTest`, `EnrollmentTest` | plain JUnit 5 | nothing | the rules in the objects |
| Service (unit) | `CourseServiceTest`, `EnrollmentServiceTest` | JUnit 5 + in-memory adapters | nothing, no Spring | use-case logic: seats, duplicates, full course |
| Web (slice) | `CourseControllerTest`, `EnrollmentControllerTest` | `@WebMvcTest`, MockMvc, `@MockBean` | no database | HTTP contract: status, JSON, errors, validation |
| Persistence (integration) | `PersistenceIntegrationTest` | `@DataJpaTest`, Testcontainers | Docker | SQL, migrations, constraints, locking on real PostgreSQL |

### 7.1 Unit tests of the service layer (slide 33, week 8)
- No Spring context: `new EnrollmentService(inMemoryEnrollments, inMemoryCourses, fixedClock)`.
- WHY in-memory fakes and not Mockito: the fake enforces the same seat rule as the real UPDATE, and tests
  check RESULTS (seat count, status) instead of checking which methods were called. Fewer brittle tests.
  The fakes store and return COPIES, like a database, so a test that forgets `save()` fails.
- Test names say the behavior: `cancellingTwiceIsAConflictAndReleasesNoSecondSeat`.
- Pattern: Arrange (set up), Act (call), Assert (check).
- `assertThrows` to check exceptions and their `reason`.

### 7.2 Web slice tests (`@WebMvcTest`)
- Loads only the web layer: the controller, `@RestControllerAdvice`, Jackson, validation, Spring Data web
  support (for `Pageable`). Does NOT load services, repositories or the database.
- `@MockBean` replaces the services with Mockito mocks; `when(service.x()).thenReturn(...)` sets behavior.
- `@Import` for the mappers (they are `@Component`s, not scanned by the slice).
- `MockMvc.perform(get(...)).andExpect(status()...).andExpect(jsonPath(...))`: calls the controller without
  starting a server.
- `ArgumentCaptor` checks what the controller passed to the service (for example page size capped at 100).
- Tests the error shape too: 404 problem body, 400 `errors` array, 409 `reason`.

### 7.3 Repository integration test (`PersistenceIntegrationTest`)
- `@DataJpaTest`: loads only JPA (entities, Spring Data repositories, Flyway, DataSource). The adapters and
  entity mappers are added with `@Import`.
- `@AutoConfigureTestDatabase(replace = NONE)`: do NOT swap in an embedded database.
- Testcontainers: `PostgreSQLContainer("postgres:16-alpine")` starts a real PostgreSQL in Docker;
  `@ServiceConnection` (Boot 3.1+) feeds its URL and credentials to the DataSource, no
  `@DynamicPropertySource` needed. `@Testcontainers(disabledWithoutDocker = true)` skips (not fails) without Docker.
- WHY a real PostgreSQL and not H2: H2 accepts SQL that PostgreSQL rejects and vice versa (partial
  unique indexes, CHECK behavior, types). Tests would pass and production would fail (slide 30, mistake 4).
- Flyway migrates the empty container with V1 and V2 before the tests, so every run also tests the migrations
  and the seed data.
- Each test runs in a transaction that is rolled back, so tests do not affect each other.
- What it checks: seed counters match the real enrollments; reserve the last seat only once; release never
  below 0; filtered + sorted page; sort whitelist; the unique index rejects a second active enrollment;
  a cancelled enrollment does not block a new one; a stale copy is rejected; the version rises on save.

---------------------------------------------------------------------------------------------------

## 8. Three safeguards against races (good oral-exam answer)

| Problem | Safeguard | Result |
|---|---|---|
| Two requests take the last seat | atomic `UPDATE ... WHERE enrolled_count < capacity` | one wins, the other gets 409 `COURSE_FULL` |
| Two requests enroll the same student twice | partial unique index | the loser gets 409 `DATA_INTEGRITY`, its seat is rolled back |
| Two requests change the same enrollment | `@Version` | the loser gets 409 `CONCURRENT_UPDATE`, rolled back |

All three end in a clean 409 instead of wrong data or a 500.

---------------------------------------------------------------------------------------------------

## 9. Likely questions and short answers

1. Why separate domain and entity classes? So business rules do not depend on JPA, and the schema and the
   rules can change independently; the cost is a mapper.
2. What is a port and an adapter? A port is an interface owned by the domain; an adapter implements it with
   a technology (JPA). It lets tests use an in-memory adapter.
3. Why can a controller not call a repository? The controller would skip the transaction and the rules in
   the service, and the web layer would depend on persistence.
4. Why no @Entity in responses? Leaked columns, lazy loading inside Jackson, API tied to the schema.
5. Where is `@Transactional` and why there? On application services: one use case = one transaction.
6. How do you prevent overbooking? Atomic UPDATE in the database, not check-then-save in Java.
7. What does `@Version` do? Optimistic locking: the UPDATE includes the version; a stale save fails with 409.
8. Unit test vs slice test vs integration test? Unit: no Spring, one class. Slice: part of the Spring
   context (web only). Integration: real database.
9. Why Testcontainers and not H2? Same database engine as production, so no false passes.
10. What is `@MockBean` for? It puts a Mockito mock into the Spring context in place of a real bean.
11. Why does `@WebMvcTest` not load the service? It only loads web components; services must be mocked.
12. Why `replace = NONE`? Without it `@DataJpaTest` replaces the DataSource with an embedded one.
13. Why is `id` added to the sort? A total order, so pages do not repeat or skip rows.
14. Why does `Enrollment` hold `courseId` and not `Course`? Reference other aggregates by id: no lazy
    graph, no coupling.
15. Why is the Clock injected? Predictable tests.

---------------------------------------------------------------------------------------------------

## 10. Honest limits and trade-offs (say these before the examiner does)

- This project is small. Full hexagonal for two features is more structure than the problem needs
  (anti-pattern 6, "architecture astronaut", slide 29). It was chosen for consistency and to demonstrate
  the pattern, and because SIS 2 asks for mappers between three models.
- `Course` has few rules (validation only). The richer rules are in `Enrollment`.
- No value objects (for example `StudentId`) and no domain service. The cross-object rules live in
  `EnrollmentService`; with more rules a domain service would be the next step.
- `ApiExceptionHandler` catches two Spring exception types (`DataIntegrityViolationException`,
  `OptimisticLockingFailureException`) that come from the persistence layer; a stricter design would
  translate them to domain exceptions inside the adapter.
- The update-status request DTO reuses the domain enum `EnrollmentStatus`; it is the API contract
  (values ENROLLED, CANCELLED), so a separate enum was not worth the extra mapping.
- Not verified by running: the Spring parts (controllers, JPA adapters, MockMvc tests and the Testcontainers
  test) were never compiled or run by the author of the zip; run `mvn clean verify` once. What was run for
  real: the domain and service tests.
