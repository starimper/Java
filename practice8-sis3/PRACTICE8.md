# Practice 8: Dockerfile and Compose for the service

Task (slide 30 of the Week 13 deck): "write a multi-stage Dockerfile for the service and a Compose file that starts it
together with PostgreSQL". Built on the Practice 7 project (the deck's `enrol-service` is our Course Enrollment API).

## 1. Checklist -> where it is

| Slide-30 item | Where |
|---|---|
| Dockerfile with >= 2 stages: build on JDK 21, run on JRE 21 | `Dockerfile`: `build` (`maven:3.9.9-eclipse-temurin-21`), `extract` and the final stage (`eclipse-temurin:21-jre`) |
| `pom.xml` copied before `src`; exec-form ENTRYPOINT; non-root USER | `COPY pom.xml` + `dependency:go-offline` before `COPY src`; `ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]`; `USER 10001` |
| `.dockerignore` excluding `.git`, `target/`, `.env` | `.dockerignore` (also keys, `*.pem`, IDE files, docs) |
| `compose.yaml`: service + `postgres:16`, named volume, healthcheck | `compose.yaml`: `enrollment-service`, `postgres` (`pgdata`, `pg_isready`), `kafka` (KRaft, health-checked) |
| `depends_on` with `condition: service_healthy` | `enrollment-service` waits for `postgres` and `kafka` to be healthy |
| All config via env vars; `.env` committed, `.env` git-ignored | `environment:` block of the service; `.env`; `.env` is in `.gitignore` |
| Clean clone + `docker compose up --build` -> Flyway migrates, API answers | section 3 |

Kafka is included because SIS 4 asks for "the whole stack through Compose" and the service publishes events (SIS 3).

## 2. What is in the image, layer by layer

```
stage build    maven:3.9.9-eclipse-temurin-21   COPY pom.xml -> go-offline (cached) -> COPY src -> mvn package    (thrown away)
stage extract  eclipse-temurin:21-jre           java -Djarmode=tools -jar app.jar extract --layers --launcher
final          eclipse-temurin:21-jre           dependencies/          all libraries (the big one), changes when pom.xml changes
                                                spring-boot-loader/    changes on a Boot upgrade
                                                snapshot-dependencies/ rarely (there are none)
                                                application/           our classes, changes every commit (kilobytes)
```

## 3. Run it

```
copy .env.example .env          (Linux/macOS: cp)     then open .env and set DB_PASSWORD
docker compose up --build
```
Stop the app in IntelliJ first (it also uses port 8080). The first build downloads the dependencies (minutes); the next ones
reuse the cached layers. PostgreSQL is not published, so a PostgreSQL that already runs on your laptop does not conflict.

Ready when the log of `enrollment-service` shows `Started ... Application` and Flyway reports 5 migrations. Then:

| Check | Command / URL |
|---|---|
| Everything healthy | `docker compose ps` |
| API answers | `curl.exe http://localhost:8080/api/v1/courses` -> 200 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Flyway ran | `docker compose logs enrollment-service` (search `Flyway`, `Successfully applied`) |
| Login and the 401 / 403 / 2xx matrix of Practice 7 | `http/security.http` (it targets localhost:8080, which is now the container) |
| Event flow in containers | enroll a student, then `GET /api/v1/students/{id}/notifications` |
| Non-root, java is PID 1 | `docker compose exec enrollment-service id` -> `uid=10001(spring)`; `docker compose exec enrollment-service cat /proc/1/cmdline` |
| No secret in the image | `docker image inspect enrollment-service:1.0 --format "{{.Config.Env}}"` (only `JAVA_TOOL_OPTIONS` and the like); `docker image history enrollment-service:1.0` |
| Data survives `down` | `docker compose down`, then `docker compose up`: the courses and users are still there (named volume `pgdata`) |

(PowerShell mangles inline JSON in `curl.exe`: use `Invoke-RestMethod` or a JSON file, as in Practice 7.)

Real JWT keys instead of the throw-away pair: `java tools/GenerateJwtKeys.java keys`, then
`docker compose -f compose.yaml -f compose.keys.yaml up --build` (the key files are mounted read-only at `/run/secrets/`).

The Practice 6 schedule stub (`java tools/ScheduleStub.java`) runs on your laptop; the service reaches it as
`host.docker.internal:9090` (`SCHEDULE_BASE_URL`); Windows Firewall may ask once whether Java may accept connections: allow it.
Without the stub `/courses/1/schedule` answers `available: false`.

## 4. Decisions and why

- **Multi-stage.** Maven, the JDK and the source are only needed to build. The final image holds a JRE and the jar layers:
  smaller, and a smaller attack surface.
- **pom.xml before src.** The layer with all dependencies is cached until the pom changes; editing a Java file does not
  download them again.
- **Layered jar.** One fat jar is one big layer (all libraries) re-shipped for every change. Split by volatility, a code
  change re-ships only the kilobytes of `application/`, so the push and pull are fast.
- **Exec-form ENTRYPOINT.** No shell: `java` is PID 1 and receives SIGTERM from `docker stop`.
- **Non-root, fixed UID 10001.** An exploited endpoint does not own the container filesystem.
- **`MaxRAMPercentage=75` and `ExitOnOutOfMemoryError`.** The default heap is 25 % of the container memory limit; 75 % leaves room
  for metaspace and thread stacks. This compose file sets no memory limit, so the percentage is taken from the memory Docker
  gives the container (the whole VM); add `mem_limit: 768m` to the service to see it work (`docker stats`). An OOM must end
  the process so `restart: unless-stopped` can replace it.
- **Health checks, not start order.** `depends_on` alone only orders the start: Spring would race the database and fail with
  "Connection refused". `service_healthy` waits for `pg_isready` (over TCP: on the first start the image runs a temporary
  server that only listens on a socket) and for Kafka to answer.
- **The localhost trap.** Inside a container `localhost` is the container. So the datasource URL is `postgres:5432`, Kafka is
  `kafka:9092` and the schedule stub is `host.docker.internal`, all supplied as environment variables.
- **Two Kafka listeners.** Containers get `PLAINTEXT://kafka:9092`; your laptop gets `OUT://localhost:29092` (published).
  The application default for local runs is therefore `localhost:29092`; inside Compose `SPRING_KAFKA_BOOTSTRAP_SERVERS` overrides it.
- **One image, config outside.** The jar still contains the `dev` profile (the Maven build fills it in).
  `SPRING_PROFILES_ACTIVE=prod` at run time replaces it: no Swagger by default (turned back on by two variables for the demo),
  no DEBUG logging, and no development database URL. Relaxed binding maps `SPRING_DATASOURCE_URL` to `spring.datasource.url`
  and `JWT_ALLOW_EPHEMERAL_KEY` to `jwt.allow-ephemeral-key`; environment variables beat the files inside the jar.
- **Secrets.** `DB_PASSWORD` lives in the git-ignored `.env`; only `.env` is committed, and the Compose file refuses to
  start without the variable. No password or key is in the Dockerfile, so none is in an image layer. Key files are mounted, never copied.
- **No ports for PostgreSQL.** Only the API (8080) and the Kafka tools port (29092) reach the laptop.
- **Named volume `pgdata`.** `down` keeps it; `down -v` deletes it, which means "drop the database" (Flyway rebuilds the schema
  and the seeded accounts, the real data is gone).

## 5. Limits (say them before you are asked)

- **Not built or run here.** The sandbox has no Docker daemon and no access to Maven Central. Checked: `docker compose config`
  accepts both Compose files (also the "variable required" rule), and `tools/GenerateJwtKeys.java` makes a PEM pair that
  `openssl` accepts. The Dockerfile and the Kafka settings are NOT tested: run `docker compose up --build` once before you present.
- **No Maven wrapper in the project**, so the build stage uses the `maven` image (JDK 21 inside) instead of `./mvnw`.
  With a wrapper (`mvn wrapper:wrapper` on your machine) the stage can start from `eclipse-temurin:21-jdk` as on the slide.
- **Tests are not run in `docker build`** (`-DskipTests`): they need Docker for Testcontainers. Run `mvn verify` before building;
  a CI pipeline would do that (no pipeline file is included).
- **The default JWT key is throw-away** (tokens die when the container restarts). Use `compose.keys.yaml` for stable keys.
- **Changing `DB_PASSWORD` later does not change the database.** PostgreSQL reads `POSTGRES_PASSWORD` only when it creates an empty
  data directory; afterwards the service fails to log in. Either put the old password back, or `docker compose down -v`
  (drops the data).
- **`DB_PASSWORD` is visible in `docker inspect` of the running container** (the environment of a container is not secret
  storage). Fine for development; in production the platform's secret store or mounted secret files are used.
- **No health check for the service itself** and no graceful shutdown setting: they come with Actuator probes in week 14.
- **One broker, replication factor 1**, and one service instance (the outbox relay keeps event order only with one). Development only.
- The image is not pushed to a registry and not scanned for CVEs.
