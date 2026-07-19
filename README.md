# Capstone Project — Microservices Monorepo

A Spring Boot / Spring Cloud microservices system consisting of 6 independent
Maven services. This monorepo was assembled from 6 separate service archives
into a single repository; each service still builds and runs independently.

## Services

| Service | Role | Key dependencies |
|---|---|---|
| `servicediscovery` | Eureka service registry | `spring-cloud-starter-netflix-eureka-server` |
| `ApiGateway` | Routes external traffic to internal services (`/products/*` → ProductService, `/auth/*` → UserService) | `spring-cloud-starter-gateway`, Eureka client, load balancer |
| `UserService` | Auth/identity — OAuth2 authorization server, JWT | `spring-security`, `spring-boot-starter-oauth2-authorization-server`, `jjwt`, MySQL, Flyway |
| `ProductService` | Product catalog | `spring-data-jpa`, MySQL, Flyway, Redis, Eureka client |
| `paymentservice` | Payments via Stripe | `spring-data-jpa`, MySQL, `stripe-java` |
| `EmailService` | Async email sending, consumes from Kafka | `spring-kafka`, `javax.mail` |

Architecture: `ApiGateway` and the business services (`UserService`,
`ProductService`) register with `servicediscovery` (Eureka) and are addressed
by the gateway via `lb://<service-name>`. `paymentservice` and `EmailService`
are standalone-ish (payment/email side effects); `EmailService` listens on
Kafka rather than being called directly through the gateway.

## Prerequisites

- Java 21 for `EmailService`, `ProductService`, `UserService`, `paymentservice`,
  `servicediscovery`; Java 17 for `ApiGateway` (per each `pom.xml`
  `<java.version>`). Spring Boot 3.3.x throughout.
- Maven (or use the bundled `./mvnw` wrapper in each service — no local Maven install needed)
- MySQL (for `UserService`, `ProductService`, `paymentservice`)
- Redis (for `ProductService`)
- Kafka (for `EmailService`)

## Running a service

Each service is self-contained. From inside a service directory:

```bash
./mvnw spring-boot:run
```

Start order that makes sense given the dependencies above:
`servicediscovery` → `ApiGateway`, `UserService`, `ProductService`,
`paymentservice`, `EmailService`.

## Configuration

Most services read connection info from environment variables rather than
hardcoding it:

- `SERVER_PORT` — HTTP port (`ApiGateway`, `UserService`, `ProductService`)
- `DISCOVERY_SERVICE_URL` — Eureka URL (`ApiGateway`, `UserService`)
- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` — MySQL connection (`ProductService`)
- `STRIPE_API_KEY` — Stripe secret key (`paymentservice`)
- `servicediscovery` itself is fixed to port `8761` and does not register with
  itself (`eureka.client.register-with-eureka=false`).

### Known issues (carried over from the original service configs, not fixed by this reorg)

- `ProductService/src/main/resources/application.properties` reads the Eureka
  URL from `SERVICE_DISCOVERY_URL`, while `ApiGateway` and `UserService` read
  it from `DISCOVERY_SERVICE_URL`. Pick one name and set both, or align the
  properties file, before running all services together.
- `UserService/src/main/resources/application.properties` has a **hardcoded
  local MySQL username/password** (`root` / plaintext password) instead of
  using `${DB_USERNAME}`/`${DB_PASSWORD}` like the other services. This was
  left as-is at the user's request when this repo was assembled — rotate that
  password and switch it to env vars before this repo is ever pushed anywhere
  shared.
- `paymentservice`'s actual application code (`PaymentController`,
  `PaymentService`, the Stripe/Razorpay adapters, repositories, models) lives
  under `src/test/java` instead of `src/main/java`. This is how the code
  shipped in the original archive, not something introduced by this reorg,
  but it means the Spring Boot jar built from `src/main` won't include any of
  it — the app as packaged only contains `PaymentserviceApplication`. Move
  that package tree to `src/main/java` for `paymentservice` to actually work.

## Repository layout

```
capstoneProjectZip/
├── ApiGateway/
├── EmailService/
├── ProductService/
├── UserService/
├── paymentservice/
├── servicediscovery/
└── archive/          # original zip files, kept for reference
```
