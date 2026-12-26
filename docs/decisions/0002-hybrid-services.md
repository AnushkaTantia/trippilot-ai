# ADR-0002: Separate the Services That Fail and Change Differently

- Status: Accepted
- Date: 2026-12-24
- Extends: [ADR-0001](0001-modular-monolith.md)

## Context

Planning, booking and groups work on the same data and change together. Notifications do not: sending an email is slow, may
fail, and must never hold up a booking. The travel providers are outside companies, and have to behave like that.

## Decision

- Planning, booking and groups stay together as modules of core-service.
- notification-service is separate and learns what happened from Kafka.
- provider-simulator is separate, with its own API keys, webhooks and failures.
- core-service publishes events through a transactional outbox.

## Alternatives Considered

- **A service per module.** A checkout would need trips, offers and members from three services. That adds network
  failures without adding independence.
- **One application.** A slow mail server would share threads and restarts with bookings, and a simulator in the same
  process would hide exactly the failures the booking process exists for.
- **REST calls to notification-service.** Bookings would then depend on it being up.

## Consequences

- Bookings work while notifications are down, and nothing is lost.
- Events can arrive twice, so consumers must recognise them.
- Three applications to run and watch instead of one.
