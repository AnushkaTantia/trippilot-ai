# TripPilot AI

[![CI](https://github.com/AnushkaTantia/trippilot-ai/actions/workflows/ci.yml/badge.svg)](https://github.com/AnushkaTantia/trippilot-ai/actions/workflows/ci.yml)

A personal travel manager. Describe a trip in plain words, and TripPilot plans it from your front door and back: cab,
train or flight, hotel, sightseeing, meals and the way home. It keeps the plan within your budget, books everything with
one payment after you approve it, and suggests a new plan when a flight is late.

![A planned trip with costs and map](docs/images/plan.jpg)

## What it does

- **Plans with an AI agent.** The agent asks about what is missing, compares destinations, and calls tools for places,
  weather, travel guides and prices. A second model call reviews the plan against what you asked for. The same planner
  works from a form, without any AI.
- **Calculates, never guesses.** The model chooses; ordinary code builds the timetable and adds up the money. Every cost
  is marked as a provider's price or an estimate.
- **Books everything or nothing.** One payment, then up to a dozen bookings with different providers. If one cannot be
  made, the others are cancelled and the payment is refunded, even if the server restarts half-way.
- **Looks after the trip.** When a flight is delayed, TripPilot works out which cabs to move and which tables to cancel.
  Nothing changes until you approve it.
- **Works for groups.** Invite links with roles, everyone's wishes, votes, comments, shared costs and who owes whom.
- **Keeps you informed** in the app and by email, with a reminder the day before.

### What is real and what is simulated

| Real | Simulated |
|---|---|
| Any town or village in India, with its sights and hotels (OpenStreetMap, or Geoapify with a key) | Trains, flights, rooms, cabs and tables, and their prices |
| Weather (Open-Meteo) | Bookings and provider delays |
| AI planning (OpenAI) | |
| Razorpay payments in **test mode**: no money moves | |

The travel providers are a separate application with its own API, database and control panel. It can be told to fail, to
run out of rooms or to delay a flight, which is how the failure handling is tested. Without API keys, TripPilot uses the
free OpenStreetMap services for places and demo payments.

## Architecture

```mermaid
flowchart LR
    web[React web app] -->|REST, SSE| core
    web --> notify
    ai[Other AI assistants] -->|MCP| core

    subgraph TripPilot
        core[core-service<br/>planning · AI agent · booking · groups]
        notify[notification-service<br/>in-app and email]
        kafka{{Kafka}}
        core -->|outbox| kafka --> notify
    end

    core <-->|REST, signed webhooks| sim[provider-simulator]
    core --> ext[OpenAI · Geoapify<br/>Open-Meteo · Razorpay]
    core --> mysql[(MySQL)]
    core --> redis[(Redis)]
    notify --> mysql
    sim --> mysql
```

| Folder | What it is |
|---|---|
| [`backend`](backend) | core-service: a modular Spring Boot application |
| [`notification-service`](notification-service) | Turns events into notifications, emails and reminders |
| [`provider-simulator`](provider-simulator) | Stands in for airlines, railways, hotels, cabs and restaurants |
| [`frontend`](frontend) | React web app |
| [`infra`](infra) | Docker Compose and Terraform |

**Read more:** [architecture](docs/architecture.md) · [design of the main flows](docs/design.md) · [API](docs/api/README.md) ·
[deployment and operations](docs/deployment.md) · [decision records](docs/decisions)

**Built with** Java 21, Spring Boot 4, Spring AI, Spring Security, MySQL, Flyway, Kafka, Redis, Resilience4j, React 19,
TypeScript, Tailwind CSS, Leaflet, Docker, GitHub Actions and Terraform.

## Run it

### Everything with Docker

Needs Docker with about 4 GB of memory.

```bash
cp .env.example .env        # then set JWT_SECRET, at least 32 characters
docker compose --env-file .env -f infra/docker/docker-compose.yml --profile apps up -d --build
```

| Address | |
|---|---|
| http://localhost:5173 | TripPilot |
| http://localhost:8090 | Control panel of the simulated providers (key: `dev-admin-key`) |
| http://localhost:8025 | Emails |
| http://localhost:8080/swagger-ui.html | API documentation |

API keys in `.env` are optional and switch on the AI planner, real places and the Razorpay test window.

### For development

Needs Java 21, Maven and Node.js 24.

```bash
docker compose -f infra/docker/docker-compose.yml up -d     # MySQL; add "--profile infra" for Kafka, Redis and Mailpit
export JWT_SECRET=$(openssl rand -hex 32)

(cd provider-simulator && mvn spring-boot:run)              # each in its own terminal
(cd backend && mvn spring-boot:run)
(cd frontend && npm install && npm run dev)
```

Kafka, Redis and the notification service are optional here. To use them, start the `infra` profile, set
`EVENTS_ENABLED=true` and `REDIS_ENABLED=true` for the backend, and run `notification-service` with the same
`JWT_SECRET`.

### Try a delay

1. Plan, approve and book a trip.
2. Open the control panel at http://localhost:8090 and delay the flight.
3. The trip page shows what TripPilot suggests. Approve it, and the cabs and tables are changed.

![A suggested change after a flight delay](docs/images/delay.jpg)

## Tests

```bash
mvn verify                          # in backend, notification-service or provider-simulator
npm run lint && npm run build       # in frontend
```

The integration tests run against a real MySQL in Testcontainers and an embedded Kafka. They cover lost responses from
providers, repeated webhooks, late payments and restarts in the middle of a booking.
