# Ratchet Payments Engine

Ratchet is a Java 21 and Spring Boot backend for reserving limited inventory. When two requests compete for the last unit, Ratchet records which one gets the hold and returns expired holds to stock. A transactional outbox records reservation events in PostgreSQL so publication can be retried if the broker is unavailable.

I built the hold lifecycle, optimistic locking and retries for stock updates, the outbox publisher, and deduplication for payment receipts and confirmation events. [Cypher](https://github.com/apugliano-git/Cypher-Auth-Service) issues JWTs, Spring Security verifies them, and Redpanda carries the events over the Kafka protocol.

## Start here

| Engineering decision | Implementation | Verification |
| --- | --- | --- |
| Contend for stock without overselling | [HoldService](reservation-service/src/main/java/com/ratchet/reservation/service/HoldService.java) | [HoldServiceConcurrencyTest](reservation-service/src/test/java/com/ratchet/reservation/HoldServiceConcurrencyTest.java) |
| Write the confirmation and its event together, then publish asynchronously | [HoldService](reservation-service/src/main/java/com/ratchet/reservation/service/HoldService.java) and [OutboxPublisherScheduler](reservation-service/src/main/java/com/ratchet/reservation/scheduler/OutboxPublisherScheduler.java) | [OutboxIntegrationTest](reservation-service/src/test/java/com/ratchet/reservation/outbox/OutboxIntegrationTest.java) and [OutboxFailureIntegrationTest](reservation-service/src/test/java/com/ratchet/reservation/outbox/OutboxFailureIntegrationTest.java) |

## Verify a checkout

The [GitHub Actions run for `b0f077d`](https://github.com/apugliano-git/Ratchet-Payments-Engine/actions/runs/46221324036) passed. A separate local run of that revision passed 57 cases across reservation (41), payment (11), and notification (5). The [workflow history](https://github.com/apugliano-git/Ratchet-Payments-Engine/actions/workflows/verify.yml) shows results by revision.

Install JDK 21 and Maven, start Docker, and run this from the repository root:

```bash
mvn -B -fae clean verify
```

Tests use Testcontainers, EmbeddedKafka on an ephemeral port, and mocks at selected boundaries. Surefire writes reports to each module's `target/surefire-reports/` directory. The test suite can run independently of the Compose stack and Cypher.

The [load-test guide](load-tests/README.md) (Spanish) covers synthetic k6 scenarios for `POST /holds`. Running the API against those scenarios requires the services in [infra/](infra/) and a compatible Cypher instance. The scenarios measure hold creation.

## System boundaries

- **Reservation** stores inventory and holds in PostgreSQL. Redis expiration notifications and a database sweep trigger stock restoration. The outbox publisher delivers events at least once, so consumers must tolerate duplicates.
- **Payment** contains a Mercado Pago webhook prototype and a reconciliation job. Evidence for this revision comes from local tests. Commercial payment authorization and provider verification remain outside the demonstrated scope.
- **Notification** records confirmations by `eventId`. **Inventory** exposes a health check. Run this revision in an isolated environment with synthetic data.

Reservation lifecycle events use topic `reservation.events.v1` and Kafka key `resourceId`. The version 1 envelope contains `eventId`, `eventType`, `eventVersion`, `occurredAt`, `resourceId`, `holderRef`, and `payload`. Event types include `RESERVATION_HOLD_CREATED`, `RESERVATION_CONFIRMED`, `RESERVATION_RELEASED`, `RESERVATION_EXPIRED`, and `RESERVATION_REJECTED`. A rejection represents insufficient stock and omits `holdId`. [Nexa](https://github.com/apugliano-git/Nexa-data-engineering-pipeline) is the related data pipeline.

The [integration changelog](docs/CHANGELOG_payment_integration.md) and [operational audit](docs/OPERATIONAL_AUDIT.md) document earlier revisions in Spanish.
