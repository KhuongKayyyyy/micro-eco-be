# micro-eco-be — AI Knowledge Base (START HERE)

> NOTE: an `api-gateway` (port 8000), JWT auth, and Feign-based pricing/stock lookups now exist. See the "Update" notes in files 02-06.
>
> Generated 2026-12-16 from the ACTUAL source code (branch `feature`, HEAD `7e0f776`).
> Docs `docs/00..17` describe the TARGET design; `docs/claude/*` is an improvement plan.
> When they disagree with this KB, **this KB reflects code** — still verify in code before changing anything.

## What this repo is
Java 17 / Spring Boot 3.5.14-SNAPSHOT e-commerce backend split into 11 independent Maven
services + 1 shared library + a Python data crawler. No parent/aggregator pom: build each service separately.
Persistence = MongoDB (all services). Tracing = Micrometer + Zipkin. Only orderService uses OpenFeign + Resilience4j.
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
- Auth is NOT enforced: callers pass `X-User-Id` header (meant to be injected by a future API gateway).
- Public API `/api/v1/...`, admin `/api/v1/admin/...`, service-to-service `/internal/v1/...`
  (exception: productService Brand/Category/Article controllers have no `/api/v1` prefix).
- Sensitive writes take `Idempotency-Key` header (order checkout, payment intents/create/capture/refund).

## Regenerating this KB
Dump code via Edit Shell Agent (PowerShell grep of `@*Mapping`, `@Document`, `MongoRepository`, enums, pom deps),
then rewrite the tables. Never copy the Mongo Atlas URI/password into the KB.
