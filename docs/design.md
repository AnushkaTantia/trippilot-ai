# Design of the main flows

## Planning with the agent

```mermaid
sequenceDiagram
    actor User
    participant Agent
    participant Model
    participant Tools
    participant Reviewer
    User->>Agent: "4 days at the sea from Pune, under ₹40,000"
    loop at most 10 steps or 2 minutes
        Agent->>Model: conversation and tools
        Model-->>Agent: call compare_destinations, build_plan...
        Agent->>Tools: run them
        Tools-->>Agent: real places, weather, prices
        Agent-->>User: what it is doing (SSE)
    end
    Agent->>Reviewer: request and draft plan
    Reviewer-->>Agent: problems, if any
    Agent-->>User: plan and explanation
    User->>Agent: approve
```

The loop is written by hand (`PlannerAgent`) instead of using a framework, because the limits, the progress messages, the
cost records and the review step are the interesting part of it.

| Tool | |
|---|---|
| `get_my_preferences` | Saved preferences |
| `search_places` | Finds a town or sight |
| `get_weather` | Forecast |
| `search_travel_guides` | Searches written guides by meaning (retrieval-augmented generation) |
| `compare_destinations` | Plans several destinations and compares their totals |
| `build_plan` | Makes the complete plan |

**The model never does arithmetic.** `build_plan` hands the choices to `PlanAssembler`, plain code that finds offers,
starts each day with a well-known sight and goes on to the nearest ones, builds a timetable and adds up the costs. If the
plan is over budget, it tries the next cheaper comfort level. The planning form uses the same code, so it works without AI
and is easy to test.

**Trains** come from an open timetable that `provider-simulator` keeps in memory. `Timetable` looks for stations near both
towns, takes the best pair for each train, and combines two trains if none goes the whole way. In a big city people can
change from one station to another, with more time. A kilometre to the station counts like four minutes on the train, so a
far station only wins if it saves a lot of time.

The planning tools are also offered through the Model Context Protocol at `/mcp`, so another assistant can plan with
TripPilot. Saving and booking are not.

## Booking

Travellers book on the real websites ([ADR-0005](decisions/0005-book-on-the-real-sites.md)). `OwnBookingService` turns the
plan into a checklist with links and keeps what was booked. A booking is stored with its own copy of the title and time,
not as a link to the plan. If the plan changes, a booking that still fits stays ticked, and one that does not is shown
separately instead of disappearing.

## Demo booking

One payment pays for many bookings with different providers, and there is no transaction across them. A saga takes its
place: each step is saved before the next begins, and there is a way back from every step.

```mermaid
stateDiagram-v2
    [*] --> PENDING_PAYMENT
    PENDING_PAYMENT --> PAID: payment confirmed
    PENDING_PAYMENT --> EXPIRED: not paid in time
    PAID --> BOOKING
    BOOKING --> CONFIRMED: everything booked
    BOOKING --> COMPENSATING: a booking is not possible
    COMPENSATING --> REFUNDED: others cancelled, money back
    CONFIRMED --> CANCELLING: user cancels
    CANCELLING --> CONFIRMED: other bookings are left
    CANCELLING --> CANCELLED: nothing is left
```

What can go wrong, and what happens:

- **The user clicks twice.** The checkout has an idempotency key; both clicks get the same one.
- **The provider books, but its answer gets lost.** Each booking has a fixed key. Repeating the request returns the
  booking that exists. If we give up, we cancel by that key, whether or not we know that the booking was made.
- **The server stops half-way.** Whoever works on a checkout holds a lease that runs out. Another run then continues from
  the last saved step.
- **The payment arrives after the checkout expired.** It is refunded, even if the trip has been deleted since. Payment
  records are never deleted with a trip.
- **The browser closes after paying.** Razorpay's webhook confirms the payment as well. Whichever comes first counts.
- **The charge changes while the user decides.** The request says which refund was on the screen. If it is not the same any
  more, nothing is cancelled.
- **A refund is sent twice.** Several refunds can belong to one payment, so we ask for "refunded up to this sum" and first
  look at what has been paid back.
- **Cancelling fails.** Booking gives up after a few tries; undoing never does.

## Events

```mermaid
flowchart LR
    subgraph one transaction
        change[booking confirmed] --- outbox[(outbox_events)]
    end
    outbox --> relay[relay] --> kafka{{Kafka}} --> consumer --> done[(processed_events)]
    consumer --> notification[(notification)]
    consumer -->|failed 3 times| dlt{{dead-letter topic}}
```

Writing to the database and to Kafka cannot be one transaction. So the event is saved with the change, and a relay sends
it afterwards. It may be sent twice, so the consumer remembers the ids it has handled in the same transaction as the
notification. Events of one trip share a key, which keeps them in order.

## Delays

A provider reports a delay through a signed webhook. `DelayPlanner` looks at everything between the old arrival and an
hour and a half after the new one: cabs and the hotel check-in move, tables are cancelled,
sights are skipped. The result is a proposal. On
approval the bookings are changed with the providers. If one of them fails, the proposal stays open and can be approved
again. A newer message about the same flight replaces the older proposal.

This is code and not AI on purpose: it must be quick, predictable and testable.

## Sharing costs

Bookings appear as costs paid by the trip's owner and shared by everyone who was a member at the time. Amounts are split to the paisa, and the left-over paise go to the first
people in the list, so shares always add up. To settle, the person who owes most pays the person who is owed most, until
nobody owes anything. That needs at most one payment fewer than there are people.
