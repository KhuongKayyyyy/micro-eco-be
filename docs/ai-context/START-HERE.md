# micro-eco-be — AI Knowledge Base (START HERE)

> Generated from the ACTUAL source code (branch `feature`); endpoint tables regenerated 2026-12-17.
> Docs `docs/00..17` describe the TARGET design; `docs/claude/*` is an improvement plan.
> When they disagree with this KB, **this KB reflects code** — still verify in code before changing anything.

## What this repo is
Java 17 / Spring Boot 3.5.14-SNAPSHOT e-commerce backend split into 11 independent Maven
services + 1 shared library + an `api-gateway` (Spring Cloud Gateway, port 8000) + a Python data crawler. No parent/aggregator pom: build each module separately.
Persistence = MongoDB (all services). Tracing = Micrometer + Zipkin. Inter-service HTTP = OpenFeign + Resilience4j (order, cart, product, payment, review).
Clients call the gateway (`http://localhost:8000`); it validates the JWT and forwards `X-User-Id`/`X-User-Role`. Aggregated Swagger UI: `http://localhost:8000/swagger-ui.html`.
Frontend counterpart: `../micro-eco-ui` (Flutter).

## Reading order / which file answers what
| Question | File |
|---|---|
| Which service, port, DB, collections, package? | `01-service-map.md` |
| Which endpoint exists, in which controller/line? | `02-endpoints.md` |
| Entities, collections, enums / status values | `03-data-model.md` |
| Checkout/payment/shipping flow, who calls whom, headers | `04-flows-and-integration.md` |
| application.properties, docker-compose, how to run | `05-config-and-run.md` |
| Known bugs, gaps, docs-vs-code drift | `06-known-issues.md` |
| How cellphones.com.vn is built, what to copy (gateway, JWT, SKU variants, promo, cache) | `07-cellphones-comparison.md` |

## Lookup route (concept -> identifier -> code)
1. Find the endpoint/entity in `02` or `03` -> get `service/.../File.java:line`.
2. Open the controller -> follow to `service/*Service(Impl).java` (all business logic lives there; most DTOs are
   `public static class` inner classes of the Service class, except product/cart/inventory which have a `dto/` package).
3. Repository = `repository/*Repository.java` (Spring Data `MongoRepository`).
4. Cross-cutting behaviour (error envelope, correlation id, log pattern) = `shared/` (see `04`).

## Conventions in code
- Package: `com.example.<serviceName>` with `controller / service[/impl] / repository / entity / dto / exception`.
- Lombok `@Builder/@Data` everywhere; IDs = `UUID.randomUUID().toString()`.
- Auth: userService issues HS256 JWTs; the gateway validates them and sets `X-User-Id`/`X-User-Role`. Services themselves only read `X-User-Id` (they are not reachable safely without the gateway).
- Public API `/api/v1/...`, admin `/api/v1/admin/...`, service-to-service `/internal/v1/...`
  (exception: productService Brand/Category/Article controllers have no `/api/v1` prefix).
- Sensitive writes take `Idempotency-Key` header (order checkout, payment intents/create/capture/refund).

## Regenerating this KB
Dump code via Edit Shell Agent (PowerShell grep of `@*Mapping`, `@Document`, `MongoRepository`, enums, pom deps),
then rewrite the tables. Never copy the Mongo Atlas URI/password into the KB.
