# ADR-0005: Travellers Book on the Real Sites

- Status: Accepted
- Date: 2026-12-26

## Context

The booking process works end to end, but with simulated providers and test payments. Real tickets can only be sold with
supplier contracts, and rail tickets only by partners of IRCTC. A public website must never let anyone believe that a
simulated ticket is real.

## Decision

TripPilot plans the trip, and travellers book each part on the website of the company that sells it. TripPilot links to
that website, filled in where the site allows it, and keeps the booking numbers and costs together.

Booking everything with one payment stays as a demo. It is off unless `DEMO_BOOKING=true`, always off in the public
environment, and marked as a demo on screen.

## Alternatives Considered

- **Sell bookings ourselves.** Needs a company, contracts, deposits and customer support first. The booking process is
  ready for it: each supplier is one class behind `BookingGateway`.
- **Remove the demo.** It would also remove the working example of how one payment can safely cover many providers.

## Consequences

- TripPilot can be public without handling money or tickets.
- TripPilot does not learn about delays of trips booked elsewhere, so suggested changes only work in the demo for now.
- Prices and times in a plan are estimates. Trains are real ones from an open timetable, and
  [prices](../prices.md) are ranges from published averages. People check both on the website where they book.
