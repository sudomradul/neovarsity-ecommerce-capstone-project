# Plan: Build monorepo from service zips

## Goal
Turn 6 standalone zip archives into one working git monorepo.

## Services found
- ApiGateway-main.zip → Spring Cloud Gateway
- EmailService-main.zip → Spring Boot + consumers (likely Kafka/RabbitMQ)
- ProductService-main.zip → Spring Boot + JPA (has dataSources.xml, so uses a DB)
- UserService-main.zip → Spring Boot
- paymentservice-main.zip → Spring Boot
- servicediscovery-main.zip → Spring Cloud Eureka (service registry)

## Steps
1. Unzip each archive; strip the `-main` suffix so folders become
   `ApiGateway/`, `EmailService/`, `ProductService/`, `UserService/`,
   `paymentservice/`, `servicediscovery/` at repo root.
2. Move the original `.zip` files into `archive/` (kept, not deleted).
3. Strip IDE cruft that shouldn't be versioned (`.idea/`, `.jpb/`) from
   each service and rely on `.gitignore` to keep it out going forward.
4. Add a root `.gitignore` (OS/IDE files) — each service already ships
   its own Maven `.gitignore` for `target/` etc., which we keep.
5. Write a root `README.md` describing the architecture (6 services,
   how they relate — gateway, discovery, and 4 business services) and
   how to build/run each one.
6. `git init` at repo root, commit everything as the initial commit.
7. Verify: run `mvn -q compile` (via each service's `mvnw`) for every
   service to confirm they actually build after the move — not just
   that files exist.

## Open question
Each zip's top-level comment shows a git commit SHA, suggesting these
came from separate GitHub repos. I will NOT try to preserve per-service
git history (that would require the original repos/remotes, which we
don't have) — the monorepo starts fresh at commit 1. Flagging this so
it's not a surprise later.
