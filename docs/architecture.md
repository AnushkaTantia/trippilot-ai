# Architecture

## Services

| Service | Port | Owns | Talks to |
|---|---|---|---|
| core-service (`backend`) | 8080 | Users, trips, plans, bookings, groups | Simulator, OpenAI, Geoapify or OpenStreetMap, Open-Meteo, Wikipedia and Wikimedia Commons, Razorpay, Redis, Kafka |
| notification-service | 8091 | Notifications, reminders | Kafka, mail server |
| provider-simulator | 8090 | Train timetable, usual prices, and bookings of the travel providers | core-service, through webhooks |

Each service has its own database. No service reads another one's tables. Why the split is here and not elsewhere:
[ADR-0002](decisions/0002-hybrid-services.md).

## Modules in core-service

```mermaid
flowchart TD
    ai[ai<br/>agent, tools, reviewer, guides, MCP] --> planning
    planning[planning<br/>conversations, plan assembly] --> places[places<br/>places, routes, weather]
    planning --> travel[travel<br/>offers of the providers]
    booking[booking<br/>own bookings, demo checkout, saga] --> travel
    disruption[disruption<br/>delays] --> booking
    group[group<br/>members, votes, costs]
    group --> booking
    planning --> trip[trip · itinerary]
    booking --> trip
    group --> trip
    disruption --> trip
    booking --> events[events<br/>outbox]
    disruption --> events
```

Providers are behind interfaces (`PlaceProvider`, `PaymentGateway`, `BookingGateway` and one per kind of offer).
Replacing the simulated flights with a real airline API means writing one class.

## Data

MySQL, with the schema managed by Flyway (`backend/src/main/resources/db/migration`).

```mermaid
erDiagram
    users ||--o{ trip_members : ""
    trips ||--|{ trip_members : "owner, editor, viewer"
    planning_sessions ||--o{ planning_messages : ""
    planning_sessions }o--o| trips : "approved as"
    trips ||--o{ itineraries : "versions"
    itineraries ||--|{ itinerary_days : ""
    itinerary_days ||--o{ itinerary_items : ""
    itinerary_items }o--o| travel_offers : ""
    trips ||--o{ checkouts : ""
    checkouts ||--|{ bookings : ""
    bookings }o--|| travel_offers : ""
    trips ||--o{ trip_disruptions : ""
    trips ||--o{ trip_expenses : ""
    trips }o--o{ travellers : "come along"
    users ||--o{ travellers : "saved"
```

- Changing an approved plan writes a new itinerary version; old ones stay.
- Travel times are stored as local Indian times, points in time (created, expires) in UTC. The connection never converts
  between time zones.
- Kafka, Redis and the vector store hold nothing that cannot be rebuilt. MySQL is the only thing to back up.

## Security

| Risk | What is done |
|---|---|
| Stolen logins | Access tokens work for 15 minutes and live only in the page's memory. The next one comes from a cookie that scripts cannot read and other sites cannot send. Its secret changes with every use; a copy that turns up later ends the login. People can end the logins on their other devices, which works at once, because core-service looks up the login with every call. A new password ends all of them |
| Changes by somebody at an open computer | A new password, a new email address and deleting the account need the password again. The mailbox gets a message |
| Guessed passwords and codes | BCrypt, ten attempts per minute and address, five guesses per emailed code |
| Finding out who has an account | Registering, signing in and "forgot password" answer the same for every address. Only its mailbox learns more |
| Accounts with somebody else's address | An account is created once the code from the email is typed, and a code only works for the form it was sent for |
| Reading someone else's trip | Every call checks the trip's members. Without access the answer is 404, so ids reveal nothing |
| Reading a visitor's plan | Plans made without an account have a long random key instead of a number. They are deleted after 7 days, and the key stops working once the plan is in an account |
| Changed prices | The server calculates every amount from stored offers. The browser never sends one |
| Forged webhooks | HMAC signatures for payments and providers |
| Prompt injection | The agent's tools can only read and draft. Saving, booking and changing need the user's click, outside the model |
| AI costs | Limits on steps, time and message length, and a daily token budget per user. The AI chat needs an account |
| Dangerous uploads | Only PDF and pictures, checked by their first bytes, up to 5 MB each and 200 MB per person. Always sent back as a download, only to members of the trip |
| Visitors who plan without end | 60 plans per hour and address. Refused requests are counted in the admin area, so that we see when this is too few |
| Misuse of the admin area | Admins are named in a setting of the server (`ADMIN_EMAILS`), not in the database, so nobody can become one through the website. Changes to a person or payment need the password again and a reason. Every look and every change is kept in `admin_actions`, and people see it in the copy of their data. Tickets, saved travellers and chats are not shown |

## Personal data

People can download what TripPilot knows about them, and delete it.

- **What is deleted:** the account, the profile, preferences, saved travellers, tickets they added, plans, messages to the planner, comments, votes, logins,
  and trips without other members.
- **What others need stays:** a shared trip goes to another member, first to somebody who can edit it. Shared costs,
  bookings of shared trips and payment records stay, on an account without name, address or password.
- **Other services:** an event tells notification-service, which deletes its messages for this address. Events that are
  sent are deleted after 7 days, and those about accounts at once.
- **Not covered:** daily backups keep deleted data for a week, until they expire.

**Saved travellers** belong to one account. On a trip, the other members see name, age, gender and wishes. The date of birth
goes only to owners and editors, who book for all. They leave the trip together with the member who added them. Numbers of ID
cards are not stored, because nothing here needs them: they are typed on the website where the ticket is sold.

**Consent:** the texts are pages of the web app, and `consents` keeps who agreed to which version and when. The version
is the same constant in both (`Consents.VERSION` and `lib/policies.ts`, compared by a test). Raise it when people must
agree again: registering needs the new version, and signed-in people are asked before they go on. They can still download
or delete their data. The privacy policy describes what the software does, so change both together.

**Messages from the contact form** are saved in `contact_messages` for a year, and go to `CONTACT_EMAIL` with the writer
as the address to answer. The writer gets a confirmation without the text, because anybody can type any address.

## Admin area and monitoring

```mermaid
flowchart LR
    requests[every request] --> counts[(request_counts)]
    logs[errors in the log] --> errors[(app_errors)]
    browsers[mistakes in browsers] --> errors
    counts --> watch{{Alarms<br/>every minute}}
    errors --> watch
    work[stuck payments, waiting emails,<br/>providers, AI tokens, disk] --> watch
    watch -->|starts or ends| alarms[(alarms)]
    watch -->|outbox| email[email to the operator]
    alarms --> status["/api/v1/status"]
    outside[AWS health check] -->|every 30 seconds| status
    outside --> aws[email from AWS]
```

- **Errors** are grouped by kind and place, and counted. Email addresses, keys and long numbers are taken out before
  they are stored. One that was marked as repaired comes back when it happens again. They are deleted after 90 days.
- **Alarms** are rows, not messages: one email when a problem starts and one when it is over, and none while it comes and
  goes within an hour.
- **`/api/v1/status`** is open to everybody and says only `OK` or `PROBLEM`. It fails when the database does not answer,
  when the alarms have stopped looking, or when emails are stuck, because then no email could tell about it. That is why
  AWS watches it with its own emails.
- It is all in MySQL, without a monitoring server next to it, which a server with 4 GB could not carry. With more than
  one server, or to see more than hours, `/actuator/metrics` (admins only) has the numbers that Micrometer collects.

**Earlier costs:** when somebody joins, the trip remembers the newest cost of that moment (`trip_members.earlier_costs_until`).
The owner and whoever paid are asked about these costs until one of them answers. Costs added later are never part of the
question.

## When something is down

| Down | What still works |
|---|---|
| OpenAI | Planning with the form, and everything after it |
| Map services | Built-in well-known cities, sample hotels, and days without sights elsewhere |
| Geoapify routing, weather | Planning, with estimated distances or without a forecast |
| Kafka or the notification service | Everything. Events wait in the outbox table and are sent later |
| Redis | Everything, without cached answers and rate limits |
| A travel provider | Offers of the others. Bookings are retried, then undone and refunded |
