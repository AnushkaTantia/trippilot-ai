# ADR-0001: Adopt Modular Monolith Architecture

- Status: Accepted
- Date: 2026-11-22

## Context

TripPilot AI will contain multiple business capabilities including
authentication, users, trips, destinations, places, routes, weather,
itineraries, budgets, AI orchestration, conversations, recommendations,
knowledge retrieval, documents, bookings, expenses, and notifications.

Starting with independently deployed microservices would introduce
unnecessary infrastructure and operational complexity during initial
development.

At the same time, a simple monolithic codebase without module boundaries
could become difficult to maintain as the application grows.

## Decision

We will implement TripPilot AI using a modular monolith architecture.

The backend will initially run as one Spring Boot application but will
be organized into domain-oriented modules with clear responsibilities
and controlled dependencies.

## Alternatives Considered

### Microservices

Advantages:
- Independent deployment
- Independent scaling
- Service-level isolation

Disadvantages:
- More infrastructure
- Distributed communication
- More operational complexity
- More complicated local development
- Distributed transactions and failure handling

Not selected for the initial development stage.

### Traditional Layered Monolith

Advantages:
- Simple initial setup
- Familiar structure

Disadvantages:
- Domain boundaries can become unclear
- Business capabilities can become tightly coupled
- Difficult to isolate domain functionality as the project grows

Not selected as our primary organization strategy.

## Consequences

Positive:
- Easier development and debugging
- Simpler deployment
- Lower initial infrastructure cost
- Clearer domain boundaries
- Easier testing
- Future service extraction remains possible

Negative:
- Module boundaries must be actively maintained
- Modules share the same deployment and runtime
- A failure in the application can affect multiple capabilities

## Future Re-evaluation

We may extract modules into independent services if justified by
measurable requirements such as scaling, deployment independence,
operational isolation, or organizational needs.