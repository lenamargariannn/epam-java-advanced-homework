# secret-providers

Module 4 homework, tasks 12 to 14: a Spring MVC application for sharing a secret through a link that works once.

Built with Java 21, Spring Boot 4.1.2 (Spring Security 7, Thymeleaf, JDBC), Flyway and PostgreSQL 17.

| Task | Code |
|---|---|
| 12. Form for a secret, a unique one-time link, the secret deleted after it is read | `web/SecretController`, `secret/SecretService`, `templates/` |
| 13. Sender and recipient logged in with the `STANDARD` permission | `config/SecurityConfig`, `user/` |
| 14. Docker containers | `Dockerfile`, `compose.yaml` |

## Run

The application needs an AES-256 key for encrypting secrets and does not start without one.

```
export SECRET_ENCRYPTION_KEY="$(openssl rand -base64 32)"
docker compose up --build
```

This starts PostgreSQL 17 and the application on http://localhost:8080 with the `demo` profile. The database is kept
in the `secrets-data` volume. Use the same key after a restart: secrets encrypted with another key cannot be read.

Without containers, against any PostgreSQL 17 database:

```
./mvnw package
DB_URL=jdbc:postgresql://localhost:5432/secrets DB_USERNAME=secrets DB_PASSWORD=secrets \
  java -jar target/secret-providers-0.0.1-SNAPSHOT.jar --spring.profiles.active=demo
```

Demo users:

| Email | Password | Permissions |
|---|---|---|
| `alice@example.com` | `alice-pass-123` | `STANDARD` |
| `bob@example.com` | `bob-pass-123` | `STANDARD` |
| `carol@example.com` | `carol-pass-123` | none: gets 403 on every page |

## How it works

1. Alice logs in, enters a secret on `/` and gets a link like
   `http://localhost:8080/secrets/Ys3UTO3InX5VwR1UAL10vhMllPMXXtV5tFTVJUUCrWs`.
2. Bob logs in and opens the link. `GET` shows a "Reveal the secret" button and does not use up the secret.
3. The button sends `POST` to the same link. The secret is shown and deleted in the same database statement.
4. Opening the link again shows "This link does not work" with status 404.

Every page, including the link, needs a login with `STANDARD`. Spring Security generates the login page, with the
fields `email` and `password`.

## Design

- **Reveal on POST, not GET.** Chat apps and mail scanners fetch links with `GET` to build previews. If `GET`
  deleted the secret, a preview bot would use it up before the recipient saw it.
- **The token is not stored.** The link token is 32 bytes from `SecureRandom` (256 bits) in Base64url. The `secret`
  table keeps only its SHA-256, so a copy of the database cannot be turned into working links.
- **The text is encrypted.** It is stored with AES-256-GCM and a random 12-byte nonce per secret. The token hash is
  bound in as additional authenticated data, so a ciphertext copied into another row fails to decrypt;
  `SecretStorageTest.ciphertextMovedToAnotherRowDoesNotDecrypt` checks this.
- **Read once, even under concurrency.** `SecretService.take` is
  `DELETE FROM secret WHERE token_hash = ? AND expires_at > ? RETURNING nonce, ciphertext`. When two requests open
  one link at the same moment, PostgreSQL gives the row to one of them. `SecretStorageTest` runs 16 at once and checks
  that exactly one gets the secret.
- **Unopened links expire.** A link that nobody opens stops working after 7 days (`app.secrets.time-to-live`), and
  a scheduled job deletes the row.
- **Headers.**
  - `Referrer-Policy: no-referrer` keeps the token out of the `Referer` header.
  - Spring Security's default `Cache-Control: no-store` keeps a revealed secret out of the browser cache.
- **Size limit.** Secrets are limited to 10,000 characters (`app.secrets.max-length`).

The token is part of the URL path, so a reverse proxy that logs full URLs would record it. Its access log should leave
the path out for `/secrets/*`.

## Tests

```
./mvnw verify
```

18 tests, against a real PostgreSQL 17 that Zonky's `embedded-postgres` runs in-process, so no Docker is needed.

| Class | Covers |
|---|---|
| `SecretFlowTest` | create and reveal once, GET does not use up the secret, 403 for a user without `STANDARD`, redirect to login, expiry, input limits, headers |
| `SecretStorageTest` | no plain text or token in the database, concurrent reveals, a ciphertext moved to another row, cleanup |
| `SecretPropertiesTest` | startup fails without a 32-byte Base64 key |
