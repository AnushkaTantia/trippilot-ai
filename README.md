# TripPilot AI

[![CI](https://github.com/AnushkaTantia/trippilot-ai/actions/workflows/ci.yml/badge.svg)](https://github.com/AnushkaTantia/trippilot-ai/actions/workflows/ci.yml)

A personal travel manager. Describe a trip in plain words, and TripPilot plans it from your front door and back: cab,
train, bus or flight, hotel, sightseeing, meals and the way home. It keeps the plan within your budget, shows you where
to book each part, and keeps your bookings and costs together.

![The home page with a search box](docs/images/home.jpg)

<sub>Photo of Munnar by Joydeep Chakraborty, [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/), from
Wikimedia Commons</sub>

![One day of a trip with photos, map and price](docs/images/plan.jpg)

<sub>Photo of Amber Fort by Jakub Hałun, [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/), from Wikimedia
Commons. Map © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors</sub>

## What it does

- **Plans with an AI agent.** The agent asks about what is missing, compares destinations, and calls tools for places,
  weather, travel guides and prices. A second model call reviews the plan against what you asked for. The same planner
  works from a form, without any AI.
- **Works without an account.** Visitors plan a whole trip first. Signing up takes the plan with it.
- **Accounts that work.** Stay signed in, confirm the email address with a code, choose a new password by email, and see
  and end the logins on other devices.
- **Your data is yours.** Download everything TripPilot knows about you, or delete it. Trips and costs that you share
  stay right for the others.
- **Help from people.** A help centre with a search, a contact form, and policies in plain words.
- **Easy to follow.** One page for each day with photos, a map with the same numbers, and the price always in view.
- **Calculates, never guesses.** The model chooses; ordinary code builds the timetable and adds up the money. Times and
  prices are shown as the estimates they are.
- **Real trains.** 1,910 long-distance trains with their names, numbers, stops and classes, also with a change on the way,
  and a link to check each of them.
- **Honest prices.** What people usually pay, with a low and a high end and the month it was checked.
- **You choose.** Compare trains, buses, flights, cabs and hotels, pick another one, or leave out what you have
  already, such as your own car. The plan is built again around it.
- **Every day can be changed by hand.** Take out, add, move and re-time what you do. The planner keeps the times, cabs,
  opening hours and costs right, and every change can be undone.
- **Plans for the whole family.** Ages of children, people over 60, walking limits and food change the fares, rooms,
  sights, restaurants and the length of the days.
- **Knows when to go.** Checked entry fees, closed days and opening hours for well-known sights, seasons in which a
  place is closed, and the usual weather.
- **Takes you to the real sites to book.** A checklist of what to book, with links to IRCTC, redBus, Google Flights,
  Booking.com and others, and one place for booking numbers and what you paid.
- **Knows who travels.** Saved names, ages, berth, seat and meal wishes stand next to each ticket, ready to copy. Waiting
  list and RAC are explained in plain words. ID numbers are never asked for.
- **All papers in one place.** Tickets as PDF or photo for the whole group, and a trip sheet to print with every booking
  number.
- **Clear about money.** GST in every price, and what cancelling costs before you decide.
- **Works for groups.** Invite links with roles, everyone's wishes, votes, comments, shared costs and who owes whom.
- **Run by people who can help.** An admin area to find a person or payment, answer messages and see what fails, with
  alarms by email. Every look at an account is written down for its owner.
- **Keeps you informed** in the app and by email, with a reminder the day before.

**Demo booking** (off by default) shows how a whole trip could be booked at once:

- **Everything or nothing.** One payment, then up to a dozen bookings with different providers. If one cannot be made, the
  others are cancelled and the payment is refunded, even if the server restarts half-way.
- **Fair cancelling.** Cancel one booking or all, with charges like in real life and a refund of the rest.
- **Delays.** When a flight is late, TripPilot works out which cabs to move and which tables to cancel. Nothing changes
  until you approve it.

### What is real and what is simulated

| Real | Simulated |
|---|---|
| Any town or village in India, with its sights and hotels (OpenStreetMap, or Geoapify with a key) | Which seats, rooms, cabs and tables are free |
| Forecast and usual weather (Open-Meteo), photos (Wikimedia Commons), how well known a sight is (Wikidata) | Demo bookings and provider delays |
| Entry fees and opening hours of more than 70 well-known sights, each with its source (`backend/src/main/resources/places`) | |
| AI planning (OpenAI) | |
| Names, numbers, stops and classes of trains, with [times from 2016](provider-simulator/timetable) | Times of buses and flights: typical ones |
| [Fares of trains, average prices of flights and hotels](docs/prices.md) | Prices of buses, cabs and meals: estimates |
| Links to the websites where you book | Demo payments, or Razorpay in **test mode**: no money moves |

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
    core --> ext[OpenAI · Geoapify · Open-Meteo<br/>Wikipedia · Wikidata · Razorpay]
    core --> mysql[(MySQL)]
    core --> redis[(Redis)]
    notify --> mysql
    sim --> mysql
```

| Folder | What it is |
|---|---|
| [`backend`](backend) | core-service: a modular Spring Boot application |
| [`notification-service`](notification-service) | Turns events into notifications, emails and reminders |
| [`provider-simulator`](provider-simulator) | Knows the train timetable and usual prices, and stands in for the companies that sell them |
| [`frontend`](frontend) | React web app |
| [`infra`](infra) | Docker Compose and Terraform |

**Read more:** [what is new](CHANGELOG.md) · [architecture](docs/architecture.md) · [design of the main flows](docs/design.md) · [API](docs/api/README.md) ·
[prices](docs/prices.md) · [payments, cancelling and tax](docs/payments.md) · [tests](docs/testing.md) ·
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
`JWT_SECRET`. Without it no emails are sent: set `LOG_ACCOUNT_EMAILS=true` for the backend, and the codes for new
accounts and links for new passwords appear in its log.

### Open the admin area

Set `ADMIN_EMAILS` in `.env` (or for the backend) to the email address of your account and start again. "Admin area" is
then in the menu of your account.

### Try demo booking and a delay

1. Set `DEMO_BOOKING=true` in `.env` (or for the backend) and start again. Plan a trip, save it, and use the demo payment
   on the Booking tab.
2. Open the control panel at http://localhost:8090 and delay the flight.
3. The trip page shows what TripPilot suggests. Approve it, and the cabs and tables are changed.

To see Razorpay's test window instead of the demo payment, follow [these steps](docs/payments.md#try-the-payment-window).

![A suggested change after a flight delay](docs/images/delay.jpg)

## Tests

```bash
mvn verify                          # in backend, notification-service or provider-simulator
npm run lint && npm run build       # in frontend
npm run e2e                         # in frontend: a real browser uses the whole website
```

The integration tests run against a real MySQL in Testcontainers and an embedded Kafka. They cover lost responses from
providers, repeated webhooks, late payments and restarts in the middle of a booking.

The browser tests go through the whole journey as on a computer and as on a phone, and check every page for people who
use a keyboard, a screen reader or large letters. Twenty test conversations show how well the AI planner does:
[more about the tests](docs/testing.md).
