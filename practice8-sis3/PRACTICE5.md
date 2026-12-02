# Practice 5: logging + timing aspect and caching

Built on the SIS 2 project. Task (slide 30): "a logging and execution-time aspect for the service layer and
caching on one read-heavy endpoint".

## 1. Aspect (`shared/aop`)
- `Pointcuts.serviceLayer()`: `execution(public * spring.sis3..app.*Service.*(..))` = every public method of
  `CourseService` and `EnrollmentService`.
- `ServiceLoggingAspect`: one `@Around` advice. Logs `-> Signature` (DEBUG), measures with `System.nanoTime()`,
  logs `<- Signature ok|failed with X in N ms` in a `finally` (INFO, WARN from 500 ms). It returns
  `pjp.proceed()` and rethrows exceptions unchanged. `@Order(HIGHEST_PRECEDENCE)`: outermost, so the time includes the
  transaction and the cache. Arguments are never logged (student ids).
- Example log line: `<- EnrollmentService.enroll(..) ok in 12 ms`

## 2. Cache (`shared/config/CacheConfig`, services)
- Endpoint: `GET /api/v1/courses/{id}` -> `CourseService.findById` is `@Cacheable("courses", key = "#id")`.
- Provider: Caffeine, `maximumSize 500`, `expireAfterWrite 10 min` (bounded, not the default unbounded map).
- Cached value: the immutable domain `Course`, never a JPA entity. A missing course throws and is not cached.
- Eviction on write: seat changes alter `enrolledCount`, so `EnrollmentService.enroll` evicts that course's key, and
  `updateStatus` / `cancel` clear the cache (course id is unknown before loading the enrollment).
- The cache manager is wrapped in `TransactionAwareCacheManagerProxy`: evictions happen after commit, so a concurrent reader
  cannot re-cache the old row between the eviction and the commit.

## 3. Tests
- `ServiceLoggingAspectTest` (3): result unchanged, exception rethrown, signature-only log with time.
- `CourseCachingTest` (6): second read is a hit (repository called once), separate ids, misses not cached,
  enroll / cancel / updateStatus each evict so the next read shows the new seat count.

## 4. Limits to know about (good defence answers)
- Per-instance cache: with several app instances each has its own cache, so eviction on one does not reach the others
  (use Redis or a short TTL).
- `GET /courses` (list) is not cached; its filters/paging would need compound keys and broader eviction.
- Self-invocation, private or final methods bypass the proxy: the annotations work because the controller calls the service
  through the Spring bean.
- Not compiled here (Maven Central unreachable): run `mvn clean verify` on JDK 21.
