# Java Advanced: Backend Services homework

| Module | Project | Homework |
|---|---|---|
| 1. Spring Boot | `hello-world/` | task 1 |
| 1. Spring Boot | `crud-app/` | tasks 2, 3, 4, 5, 6, 7 |
| 2. RPC protocols and data formats | `grpc-ping/` | gRPC part, see [grpc-ping/README.md](grpc-ping/README.md) |
| 2. RPC protocols and data formats | `avro-kafka/` | Avro part, see [avro-kafka/README.md](avro-kafka/README.md) |
| 3. Reactive programming | `reactive-sports/` | tasks 1, 2, 3, see [reactive-sports/README.md](reactive-sports/README.md) |
| 4. Security applications | `security-app/` | tasks 1 to 11, see [security-app/README.md](security-app/README.md) |
| 4. Security applications | `secret-providers/` | tasks 12 to 14, see [secret-providers/README.md](secret-providers/README.md) |

Every project is a separate build with its own wrapper: Maven for modules 1, 2 and 4, Gradle for module 3, which the
module 3 homework asks for. Modules 1 and 3 need Java 25, modules 2 and 4 Java 21 or newer. The rest of this file describes module 1, where both projects were generated
with Spring Initializr (Spring Boot 4.1.2).

## Task 1: hello-world

`HelloWorldApplication` implements `CommandLineRunner` and prints `hello world` once the context has started.

```
cd hello-world
./mvnw spring-boot:run     # prints "hello world" after the Spring banner
./mvnw test                # HelloWorldApplicationTests checks the output
```

## crud-app

A REST API for a `Product` entity (`id`, `name`, `description`, `price`, `stock`, `createdAt`, `updatedAt`), stored
with Spring Data JPA. Spring Data REST is not used.

```
cd crud-app
./mvnw spring-boot:run                                  # local profile, H2 file in ./data
./mvnw test                                             # all 27 tests
./mvnw test -Dtest=ProductControllerTest                # one class
./mvnw test -Dtest='ProductServiceTest#deleteRemovesExistingProduct'   # one method
```

### Endpoints (task 2)

| Method | Path | Role | Result |
|---|---|---|---|
| POST | `/auth/token` | any user, HTTP Basic | `{"access_token", "token_type": "Bearer", "expires_in"}` |
| GET | `/api/products?name=` | USER or ADMIN | list, optionally filtered by name |
| GET | `/api/products/{id}` | USER or ADMIN | one product, 404 if missing |
| POST | `/api/products` | ADMIN | 201 with `Location` header |
| PUT | `/api/products/{id}` | ADMIN | replaced product |
| DELETE | `/api/products/{id}` | ADMIN | 204 |

Invalid bodies return 400 and unknown ids return 404, both as RFC 9457 problem JSON.

cURL session against the local profile:

```
TOKEN=$(curl -s -u admin:admin-password -X POST localhost:8080/auth/token | jq -r .access_token)

curl -i -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
     -d '{"name":"Desk lamp","description":"LED","price":39.99,"stock":4}' localhost:8080/api/products
curl -H "Authorization: Bearer $TOKEN" localhost:8080/api/products
curl -X PUT -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
     -d '{"name":"Desk lamp","price":44.50,"stock":0}' localhost:8080/api/products/1
curl -X DELETE -H "Authorization: Bearer $TOKEN" localhost:8080/api/products/1
```

### Security (task 3)

`SecurityConfig` defines two filter chains:

1. `/auth/token` takes HTTP Basic credentials, checks them against the `app_user` table (bcrypt passwords) and returns
   a JWT signed with HS256. The token has `iss`, `sub`, `exp` and a `roles` claim such as `["USER","ADMIN"]`.
2. Every other path is an OAuth2 resource server (`spring-boot-starter-security-oauth2-resource-server`). It accepts only
   a Bearer JWT with a valid signature, issuer and expiry, and maps `roles` to `ROLE_USER` / `ROLE_ADMIN`.

The application issues its own tokens, so there is no separate authorization server. Sessions are stateless and CSRF is
off because no cookies are used.

The local, dev and test profiles seed two accounts from `db/seed/R__seed_demo_users.sql`:

| Username | Password | Roles |
|---|---|---|
| `user` | `user-password` | USER |
| `admin` | `admin-password` | USER, ADMIN |

stg and prod do not load the seed file. Accounts there have to be inserted into `app_user` and `app_user_role`.

### Profiles (task 4)

`application.yml` holds shared settings and sets `spring.profiles.default: local`. Each environment file sets its own
database:

| Profile | Database | Notes |
|---|---|---|
| `local` | H2 file `./data/crud-local` | default, demo users, DEBUG logging |
| `dev` | PostgreSQL `localhost:5432/crud_dev` | demo users, SQL logging, pool size 5 |
| `stg` | PostgreSQL from `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | pool size 10, needs `JWT_SECRET` |
| `prod` | PostgreSQL from `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | pool size 20, 15 minute tokens, needs `JWT_SECRET` |

stg and prod have no default credentials, so they fail at startup when the variables are missing.

`/actuator/info` reports the active profile. Running the dev profile with the bundled PostgreSQL:

```
docker compose up -d
SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run
curl localhost:8080/actuator/info        # {"app":{"name":"crud-app","profile":"dev"}}
docker compose down
```

If port 5432 is already in use, start the database with `POSTGRES_PORT=55432 docker compose up -d` and run the app with
`DB_URL=jdbc:postgresql://localhost:55432/crud_dev`.

### Migrations (task 5)

Flyway runs at startup. Hibernate is set to `ddl-auto: validate`, so it only checks the entities against the schema
that Flyway built.

| Script | Change |
|---|---|
| `db/migration/V1__create_product_table.sql` | `product` table |
| `db/migration/V2__add_product_stock.sql` | adds `stock` column and a non-negative check |
| `db/migration/V3__create_user_tables.sql` | `app_user` and `app_user_role` |
| `db/seed/R__seed_demo_users.sql` | demo accounts (repeatable, idempotent inserts) |

The same scripts run on H2 and on PostgreSQL 17.

### Actuator (task 6)

Exposed endpoints: `health`, `info`, `metrics`, `prometheus`. `health`, `info` and `prometheus` are public. `metrics`
needs ADMIN, and health component details are shown only to ADMIN.

Custom health indicators, in `com.example.crud.monitoring`:

| Component | Check |
|---|---|
| `productCatalog` | queries the product table; details are the product count and out-of-stock count |
| `jwtSigning` | signs a test token and decodes it with the application's encoder and decoder |

Custom metrics at `/actuator/prometheus`:

| Metric | Meaning |
|---|---|
| `products_operations_total{operation="create\|update\|delete"}` | successful writes |
| `products_catalog_size` | number of products |
| `auth_tokens_issued_total` | JWTs issued by `/auth/token` |

### Tests (task 7)

Tests run with the `test` profile (`src/test/resources/application-test.yml`): in-memory H2 with the Flyway
migrations and demo users.

| Class | Type | Covers |
|---|---|---|
| `ProductRepositoryTest` | `@DataJpaTest` | timestamps, name search, out-of-stock count |
| `ProductServiceTest` | Mockito unit test | CRUD logic, not-found cases, operation counters |
| `ProductControllerTest` | `@WebMvcTest` + MockMvc | status codes, validation, role rules with mocked JWTs |
| `CrudAppIntegrationTest` | `@SpringBootTest` + MockMvc | real tokens from `/auth/token`, full CRUD cycle, forged token, health, Prometheus |
