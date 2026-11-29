# security-app

Module 4 homework, tasks 1 to 11: a Spring MVC application secured with Spring Security. Users, their permissions and
failed logins are stored in PostgreSQL.

Built with Java 21, Spring Boot 4.1.2 (Spring Security 7, Spring Data JPA, Thymeleaf), Flyway and PostgreSQL 17. The
homework lists Spring Boot 2 and Spring 5; this project uses the Boot version of the other modules.

| Task | Code |
|---|---|
| 1. Spring Boot MVC project | `SecurityApplication`, `spring-boot-starter-webmvc` |
| 2. `GET /info` with stats, tested | `web/InfoController`, `EndpointAccessTest` |
| 3. Login by email and password for every resource | `config/SecurityConfig`, `user/DatabaseUserDetailsService` |
| 4. Users in a non-embedded database | PostgreSQL, `db/migration/V1__users_and_login_attempts.sql`, `user/AppUser` |
| 5. Salted and hashed passwords | `SecurityConfig.passwordEncoder()`, `PasswordStorageTest` |
| 6. `GET /about` without login | `web/InfoController`, `SecurityConfig` |
| 7. `GET /admin` | `web/InfoController` |
| 8. `VIEW_INFO` and `VIEW_ADMIN`, three users | `user/Permission`, `user/DemoUsersSeeder`, `application-demo.yml` |
| 9. Custom login and logout pages | `templates/login.html`, `templates/logout.html`, `web/PageController` |
| 10. Block an email for 5 minutes after 3 failed logins | `bruteforce/BruteForceAuthenticationProvider`, `bruteforce/LoginAttemptService` |
| 11. Endpoint with blocked users | `web/BlockedUsersController`, `GET /admin/blocked-users` |

## Run

With Docker or another container runtime, the application and the database start together:

```
docker compose up --build
```

Without containers, point the application at any PostgreSQL 17 database:

```
./mvnw package
DB_URL=jdbc:postgresql://localhost:5432/security DB_USERNAME=security DB_PASSWORD=security \
  java -jar target/security-app-0.0.1-SNAPSHOT.jar --spring.profiles.active=demo
```

Flyway creates the tables at startup. The `demo` profile creates three users if they do not exist yet:

| Email | Password | Permissions | `/info` | `/admin` |
|---|---|---|---|---|
| `info@example.com` | `info-pass-123` | `VIEW_INFO` | 200 | 403 |
| `admin@example.com` | `admin-pass-123` | `VIEW_ADMIN` | 403 | 200 |
| `both@example.com` | `both-pass-123` | `VIEW_INFO`, `VIEW_ADMIN` | 200 | 200 |

Without the `demo` profile no users are created.

## Endpoints

| Path | Access | Response |
|---|---|---|
| `GET /about` | everyone | application name and description |
| `GET /info` | `VIEW_INFO` | `application` ("MVC application"), user, uptime, Java version, processors, used memory, a random number |
| `GET /admin` | `VIEW_ADMIN` | `{"message": "Admin area", "user": ...}` |
| `GET /admin/blocked-users` | `VIEW_ADMIN` | `[{"email", "failedAttempts", "blockedUntil"}]` for blocks in force |
| `GET /login`, `POST /login` | everyone | login page, form fields `email` and `password` |
| `GET /logout`, `POST /logout` | logged-in users | confirmation page, then the POST logs out |
| `GET /` | logged-in users | the user's email, permissions and links to the endpoints |

Any other path needs a login. A browser without a session is redirected to `/login`. Other clients get 401 with
`WWW-Authenticate: Basic`, because HTTP Basic is also turned on so the endpoints can be tried with curl:

```
curl localhost:8080/about
curl -u info@example.com:info-pass-123 localhost:8080/info
curl -u info@example.com:info-pass-123 localhost:8080/admin           # 403
curl -u admin@example.com:admin-pass-123 localhost:8080/admin/blocked-users
```

Emails are compared case-insensitively: they are stored lowercase, and a database check rejects any other form.

## Password storage

Passwords are hashed with BCrypt, cost 12, through a `DelegatingPasswordEncoder`. The stored value for
`info-pass-123` looks like this, with a different salt each time it is generated:

```
{bcrypt}$2a$12$3jyZmV1uM3i3J.oJdSQnvebFv5sUggqvxa1Io6s0BUqKo2eo12.7G
```

After `{bcrypt}` comes `$2a$` (the BCrypt version), `12$` (the cost: 2^12 rounds), the 22-character salt
`3jyZmV1uM3i3J.oJdSQnve` and the 31-character hash.

BCrypt makes a random 16-byte salt on every `encode` call and stores it inside the hash, so there is no separate salt
column. Two users with the same password get different hashes; `PasswordStorageTest` checks this. The `{bcrypt}`
prefix names the algorithm, so it can change later while old hashes keep working.

## Brute-force protection

After 3 failed logins in a row for one email, that email is blocked for 5 minutes. While it is blocked, the right
password is rejected too. The login page says when the block ends, and HTTP Basic returns 401.

- **Counted per email, known or not.** Spring's `DaoAuthenticationProvider` reports an unknown email as a wrong
  password, so unknown emails are counted and blocked the same way. The response does not reveal whether a user
  exists.
- **Stored in PostgreSQL.** The `login_attempt` table keeps the count, the time of the last failure and the end of the
  block. A block survives a restart and holds across several application instances, which an in-memory cache would not.
- **One atomic statement.** `LoginAttemptService.recordFailure` is an `INSERT ... ON CONFLICT DO UPDATE ... RETURNING`.
  PostgreSQL locks the row, so concurrent failures are all counted; `BruteForceTest.concurrentFailuresAreAllCounted`
  runs 12 at once.
- **Rules.**
  - A block that is in force is not extended by more failures.
  - Failures older than 5 minutes no longer count.
  - A successful login clears the count.
- **Cleanup.** A scheduled job deletes rows that no longer matter, so logins with made-up emails do not fill the table.
- **Covers both login methods.** The check wraps the `AuthenticationProvider`, so form login and HTTP Basic go
  through it.

The limits are in `application.yml` as `app.brute-force.max-failures` and `app.brute-force.block-duration`.

## Tests

```
./mvnw verify
```

36 tests. They start the whole application against a real PostgreSQL 17, which Zonky's `embedded-postgres` runs
in-process from a binary in the Maven repository, so the tests need no Docker and no installed database. A test clock
replaces the system clock, so the 5-minute block is tested without waiting.

| Class | Covers |
|---|---|
| `EndpointAccessTest` | `/info` content, `/about` without login, the 6 user and endpoint combinations, 401 or redirect without login |
| `PasswordStorageTest` | the three users and permissions in the database, BCrypt format and cost, a different salt per user |
| `LoginPagesTest` | login and logout pages, the error message, logout with and without a CSRF token |
| `BruteForceTest` | block after 3 failures, unblock after 5 minutes, the rules above, HTTP Basic failures, `/admin/blocked-users` |
