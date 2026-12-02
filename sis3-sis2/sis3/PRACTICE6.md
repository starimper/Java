# Practice 6: Swagger UI + one resilient outbound call

Task (slide 30 of the Week 10 deck): "publish the API in Swagger UI and call one external service with configured
timeouts and a fallback". Built on the Practice 5 / SIS 2 project.

## 1. Swagger UI (springdoc)
- Dependency `springdoc-openapi-starter-webmvc-ui` 2.6.0. Swagger UI: `http://localhost:8080/swagger-ui.html`,
  raw spec: `/v3/api-docs`.
- `shared/config/OpenApiConfig`: title, version, one group `v1` (dropdown in Swagger UI).
- Every controller has `@Tag`; every endpoint has `@Operation` and `@ApiResponse` for each status it really returns.
  Error responses use `application/problem+json` with the `ProblemDetail` schema. DTO fields have `@Schema(example=...)`.
- `springdoc.override-with-generic-response: false` so each endpoint lists only its own errors.
- `application-prod.yml` switches Swagger UI and the spec off (open Swagger in production = a classic mistake).

## 2. Outbound call (feature `schedule`, endpoint `GET /api/v1/courses/{id}/schedule`)
The external service is a "schedule service" that knows the timetable of a course code.
| Piece | Layer | Job |
|---|---|---|
| `ScheduleProvider` (interface) | domain | the port; the app layer knows nothing about HTTP |
| `ScheduleUnavailableException` | domain | our own failure type; no remote status or stack trace leaks |
| `ScheduleProperties` + `application.yml` | infra | base-url, `connect-timeout: 500ms`, `read-timeout: 1000ms` (configuration, not code) |
| `ScheduleClientConfig` | infra | `RestClient` built from Boot's builder with both timeouts |
| `RestScheduleProvider` | infra | adapter: 200 -> domain object, 404 -> empty schedule, other 4xx/5xx, timeout, refused, bad JSON -> `ScheduleUnavailableException` |
| `ScheduleService` | app | loads the course (unknown -> 404), calls the provider, **fallback**: on `ScheduleUnavailableException` returns `available=false` |
| `ScheduleController` + DTO + mapper | web | the endpoint; the fallback is a 200 flagged `available=false` (honest degraded answer) |

The three questions of slide 29: how long do I wait (0.5 s connect, 1 s read), how often do I retry (not at all:
see limits), what do I return on failure (a flagged empty schedule).

## 3. Demo
Terminal 1: `java tools/ScheduleStub.java` (the fake external service, port 9090, needs only a JDK).
1. `GET /courses/1/schedule` -> `available: true`, 2 sessions.
2. Ctrl+C the stub -> same request -> 200, `available: false`, answers immediately (connection refused).
3. `java tools/ScheduleStub.java 9090 5000` (answers after 5 s) -> 200, `available: false` after about 1 s per attempt (not 5 s).
4. `GET /courses/999/schedule` -> 404 problem+json.

## 4. Tests
- `RestScheduleProviderTest` (8): mock server; success, unknown fields, 404, 5xx, 4xx, IO error, bad body, empty body.
- `ScheduleClientTimeoutTest` (2): real local HTTP servers; a slow remote is cut by the read timeout, a stopped remote fails fast.
- `ScheduleServiceTest` (5): works, passes the course code, fallback, unknown course never calls the remote, only the expected failure is swallowed.
- `ScheduleControllerTest` (4): JSON, degraded 200, 404 problem+json, 400.

## 5. Limits to know about
- Retry and circuit breaker were added later for SIS 3 (see `SIS3.md`); this Practice 6 text describes the timeouts and the fallback.
- The fallback is not cached; each request tries the remote service again.
- The schedule service is a stub (`tools/ScheduleStub.java`); the real one does not exist.
- Not compiled or run in the sandbox for the Spring parts (Maven Central unreachable). Run `mvn clean verify` on JDK 21.
