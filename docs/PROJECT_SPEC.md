# TripPilot AI — Project Specification v2

| Field | Value |
|---|---|
| Version | 2.0 (in progress) |
| Started | 2026-12-14 |
| Replaces | Project Specification v1.0 (30 Oct 2026) |
| Status | Section 1 approved; sections 2–7 to be written |

---

## 1. Product vision and user journeys

### 1.1 Problem

Planning a trip in India today means doing a project manager's job yourself:

- searching for flights or trains, hotels, cabs and restaurants in separate apps
- comparing prices
- checking that the timings fit together (does the train arrive before hotel check-in?)
- tracking the budget
- booking and paying several times
- handling disruptions during the trip on your own

Existing apps help users **search**. None of them **plan and manage the whole trip**.

### 1.2 Vision

> **TripPilot AI is a personal travel manager.** You say what you want in plain language. TripPilot plans the whole trip door to door, shows you the full cost, books everything with one approval, and keeps managing the trip until you are back home.

**One-line pitch:** *Like having a personal assistant who plans, books and manages your entire trip, from your doorstep and back.*

### 1.3 Target users

| Persona | Example need | Cares most about |
|---|---|---|
| **Family planner** (primary) | "Trip for my parents, not much walking, temples" | Comfort, safety, accessibility, no stress |
| **Busy professional** | "Long weekend in Goa, plan everything, I have no time" | Speed, convenience, one-click booking |
| **Friends group** | "4 of us, ₹10k each, beaches or mountains" | Low cost, deciding together, fair cost splitting |

The primary persona drives demo scenarios and design trade-offs.

### 1.4 How TripPilot differs from existing travel apps

| Today's apps | TripPilot |
|---|---|
| The user searches for each item | The user states a goal; TripPilot plans |
| Each booking is separate | The whole trip is one plan |
| The budget is the user's problem | Plans fit the budget, with a full cost breakdown |
| The user checks that timings fit | TripPilot checks feasibility (arrivals, check-ins, travel times) |
| Many payments | One approval, one checkout |
| Help ends at booking | TripPilot keeps managing during the trip |
| Group trips are coordinated in chat apps | Groups plan, vote and split costs inside TripPilot |

### 1.5 Product principles

1. **The user is in control.** TripPilot never books, pays for, changes or cancels anything without the user's explicit approval. This also applies during the trip: it proposes, the user approves. (An optional auto-approve limit may come later.)
2. **No invented facts.** Prices, availability and timings come from providers or are clearly labeled as estimates.
3. **The AI plans; the backend decides.** The AI proposes; backend services validate, authorize and carry out actions.
4. **Honest about simulation.** Test-mode payments and simulated providers are clearly labeled.
5. **India first, global-ready.** INR and Indian travel modes now, with no hard-coded country or currency assumptions.

### 1.6 User journeys

**J1. Plan a trip to a chosen destination**
> "Plan a 6-day Kerala trip for my parents from Bhubaneswar, ₹60,000, nature and temples, limited walking."

1. TripPilot extracts the requirements: origin, destination, dates, budget, travelers, interests and constraints.
2. It asks only for missing essentials (for example, the travel dates).
3. It builds a door-to-door plan:
   - home → station or airport
   - train or flight
   - cab to the hotel
   - hotels
   - day-by-day sightseeing, paced to the constraints
   - meals
   - the return journey
4. It shows a cost breakdown (transport, stays, local travel, food, entry fees) against the budget, plus 1–2 alternatives (cheaper, more comfortable).

**J2. "Suggest me a place"**
> "3 days, ₹10k each, from Pune, beaches or mountains."

TripPilot recommends about 3 destinations, each with why it fits, the estimated cost and the best way to get there. The user picks one, and the flow continues as in J1.

**J3. Change the plan by talking**
> "Make day 3 more relaxed." / "Cheaper hotel." / "Swap the flight for a train."

TripPilot updates only the affected part, recalculates the costs and shows what changed.

**J4. Approve, book and pay**
1. The user reviews and approves the final plan.
2. One checkout (Razorpay, test mode).
3. TripPilot books every item.
4. If a booking fails (for example, the hotel sells out), TripPilot offers alternatives or cancels the other bookings. The user is never left with a half-booked trip.
5. All confirmations and references are kept in one trip dashboard.

**J5. Plan together as a group**
1. The organizer creates a trip and invites friends with a link.
2. Each member adds their preferences and personal budget.
3. TripPilot builds a plan that fits the group: the budget per person, and interests that overlap.
4. Members comment on options and vote (for example, choosing between two hotels).
5. The organizer approves the final plan.
6. Costs are split per person, and each member sees their own share. (How payment works for groups is decided in the booking section.)

**J6. During the trip (trip-manager mode)**
- Reminders: "Your cab arrives at 6:30 AM", "Check-out today by 11."
- Disruptions: "Your train is delayed 2 hours. I can move your pickup cab to 9:00. Approve?"
- On-the-spot requests: "Find a good lunch place near me."
- Every change needs the user's approval before it is applied.

**J7. After the trip**
Actual spending is compared with the budget, and the trip goes into history. The user can rate the trip, and TripPilot remembers preferences only with the user's consent.

### 1.7 Non-goals for now

- Real-money payments and real IRCTC, airline, hotel or cab bookings (test mode and simulated providers instead)
- Countries outside India
- Native mobile apps (a responsive web app instead)
- Visa and passport processing
- Acting without the user's approval

---

## 2. Feature list and what is real vs simulated
*To be written.*

## 3. Architecture
*To be written.*

## 4. Data model
*To be written.*

## 5. AI agent design
*To be written.*

## 6. Security, privacy and production readiness
*To be written.*

## 7. Milestones and roadmap
*To be written.*
