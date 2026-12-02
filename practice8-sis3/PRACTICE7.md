# Practice 7: users, BCrypt, JWT login, role rules

Task (slide 30 of the Week 12 deck): "add a user store with password encoding, a login endpoint and one endpoint protected
by a role". Proof: 401, 403 and 2xx. Built on the SIS 3 project (the deck's CampusRooms is our Course Enrollment API).

## 1. Checklist -> where it is

| Slide-30 item | Where |
|---|---|
| Flyway migration: users and roles, one STUDENT and one ADMIN seeded with bcrypt hashes | `db/migration/V5__users_and_roles.sql` (`app_user`, `user_role`, demo accounts `student` / `admin`) |
| UserDetailsService on JPA + PasswordEncoder bean | `security/infra/JpaUserDetailsService`, `AppUserEntity`, `AppUserRepository`; `SecurityConfig.passwordEncoder()` (DelegatingPasswordEncoder, `{bcrypt}`) |
| POST /api/auth/login returns a token (JWT recommended) | `POST /api/v1/auth/login` -> `AuthController`, `AuthService`, `TokenService` (RS256 JWT, 15 minutes) |
| One endpoint restricted to a role | `POST /api/v1/courses` -> ADMIN; `POST /api/v1/enrollments` -> STUDENT (both in `SecurityConfig`) |
| Proof: 401, 403, 2xx | `SecurityRulesTest` (automatic) and `http/security.http` (by hand) |

## 2. The rules (`SecurityConfig`, deny by default)

| Request | anonymous | STUDENT | ADMIN |
|---|---|---|---|
| `GET /courses`, `/courses/{id}`, `/courses/{id}/schedule` | 200 | 200 | 200 |
| `POST /auth/login`, Swagger, `/actuator/health` | open | open | open |
| `POST /courses` | 401 | 403 | 201 |
| `POST /enrollments` | 401 | 201 | 403 |
| every other call (cancel, notifications, ...) | 401 | allowed | allowed |

`anyRequest().authenticated()` closes the list: a new endpoint is locked until someone opens it by name.

## 3. How a request is decided

```
POST /api/v1/auth/login {username, password}
  AuthService -> AuthenticationManager (DaoAuthenticationProvider)
     JpaUserDetailsService loads the user and the stored {bcrypt} hash from PostgreSQL
     PasswordEncoder.matches(typed, hash)                      -> BadCredentialsException = 401 (one message for every failure)
  TokenService signs a JWT: iss, sub = username, roles = ["ROLE_STUDENT"], iat, exp = +15 min   (private key)

any other request: Authorization: Bearer <jwt>
  BearerTokenAuthenticationFilter   verifies the signature (public key), exp, iss      -> invalid = 401
  JwtAuthenticationConverter        "roles" claim -> authorities (ROLE_STUDENT)
  AuthorizationFilter               applies the table above                            -> not allowed = 403
```

## 4. Decisions and why

- **Stateless JWT, RS256.** The API has no session, any instance can verify a token with the public key, and a verifier
  cannot mint tokens (with HS256 it could). Cost: a token cannot be revoked, so it lives only 15 minutes.
- **CSRF is off, on purpose.** CSRF attacks ride on cookies the browser sends by itself. Here credentials travel in the
  `Authorization` header and there are no sessions, so there is nothing to forge. Rule: if the JWT ever moves into a cookie,
  turn CSRF back on.
- **The roles converter** (`JwtConfig.jwtAuthenticationConverter`). Without it Spring reads the `scope` claim and every
  ADMIN would get 403. The claim holds `ROLE_ADMIN` already, so no prefix is added.
- **401 and 403 as problem+json** (`ProblemDetailSecurityHandlers`). They are produced in filters, before MVC, so
  `@RestControllerAdvice` never sees them; these handlers give them the same body shape as every other error.
- **One login answer for every failure** (`AuthController`): unknown user, wrong password and disabled account all give
  "Invalid username or password", so an attacker cannot list valid usernames (user enumeration).
- **BCrypt through `DelegatingPasswordEncoder`.** Slow on purpose, salted, and the `{bcrypt}` prefix lets us move to Argon2
  later without resetting passwords. `AppUserEntity` does not implement `UserDetails`, so a hash can never end up in JSON.
- **Keys are secrets** (`JwtProperties`, `JwtConfig`). PEM files are given by location through environment variables and
  are never committed (`*.pem` is in `.gitignore`). With no keys the app refuses to start, except in the dev and test
  profiles, which set `jwt.allow-ephemeral-key: true` and generate a throw-away key pair (tokens die when the app restarts).
- **Audit logging does not leak passwords.** `ServiceLoggingAspect` advises the new `AuthService` and `TokenService` too, and it
  logs only the short signature (for example `AuthService.login(..)`), never the arguments.

## 5. Run it

Development needs nothing extra: no keys to create, the dev profile generates them. Start the app as before, then run
`http/security.http` (IntelliJ HTTP client) or use Swagger UI: `POST /api/v1/auth/login`, copy `accessToken`, click
**Authorize**, paste it, try the endpoints.

```
curl.exe -X POST http://localhost:8080/api/v1/auth/login -H "Content-Type: application/json" --data "@login.json"
```
(PowerShell mangles inline JSON quotes: put `{"username":"admin","password":"admin123"}` into `login.json`.)

Real keys (production, Week 13 Docker):
```
openssl genpkey -algorithm RSA -out private.pem -pkeyopt rsa_keygen_bits:2048
openssl rsa -pubout -in private.pem -out public.pem
JWT_PRIVATE_KEY=file:/run/secrets/private.pem   JWT_PUBLIC_KEY=file:/run/secrets/public.pem
```

## 6. Tests

- `SecurityRulesTest` (22): the whole matrix through the real filter chain with real signed tokens, the shape of 401/403,
  deny by default, and bad tokens: garbage, expired, wrong issuer, signed with another key, tampered payload, `alg: none`.
- `JwtConfigTest` (5): sign and verify, the roles claim, startup failure without keys, loading PEM files.
- `AuthServiceTest` (4): real `DaoAuthenticationProvider` + BCrypt; wrong password, unknown user and disabled account.
- `JpaUserDetailsServiceTest` (3): roles get the `ROLE_` prefix, hash passed through, no name echoed.
- `PersistenceIntegrationTest` (+2, needs Docker): the V5 seed hashes really match `student123` / `admin123`.
- The four existing controller tests run with the filter chain off (`@AutoConfigureMockMvc(addFilters = false)`): they test
  the controllers, and `SecurityRulesTest` tests the rules.

## 7. Limits (say them before you are asked)

- **Ownership is not checked.** Any STUDENT may enroll or cancel for ANY `studentId`, because the id still comes from the
  request body. The fix (OWASP A01, slide 11): put the student id into the token and compare, with `@PreAuthorize`. That is
  the next step (SIS 4).
- **Reading is not ownership-checked either:** any logged-in user may read `GET /students/{id}/notifications` and
  `GET /courses/{id}/enrollments` of anyone, and may `PATCH` (re-enroll) or `DELETE` any enrollment; only `POST /enrollments`
  is limited to STUDENT. Same cause and same fix as above.
- **Method security (`@PreAuthorize`, slide 15) is not used**; all rules are URL rules in one place.
- **No login rate limit and no lockout** (OWASP A07), no refresh token, no logout (stateless: the token lives until it expires).
- **The demo accounts are in a migration**, so they exist in every environment; remove them or change the passwords before a
  real deployment.
- **CORS is not configured** (no browser front end yet). A SPA on another origin would need `CorsConfigurationSource`.
- **Swagger UI is open in dev**, off in prod (`application-prod.yml`).
- Not compiled or run in the sandbox for the Spring parts (Maven Central unreachable); only the SQL was run, on PostgreSQL 16.
  Run `mvn clean verify` on JDK 21. `SecurityRulesTest` and `JwtConfigTest` are the most likely to need a small fix.
