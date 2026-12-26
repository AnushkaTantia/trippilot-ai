# ADR-0003: The Model Chooses, the Code Calculates

- Status: Accepted
- Date: 2026-12-24

## Context

A language model understands "something quiet, my parents don't walk much" well. It is unreliable at sums, opening times
and prices, and text from outside can try to give it instructions.

## Decision

- The model talks to the user, chooses destinations and sights, and calls tools.
- Ordinary code finds offers, builds the timetable and adds up the costs.
- The tools can read and draft. Saving, paying and changing bookings are normal API calls after a click by the user.
- A second model call compares the finished plan with the request.

## Alternatives Considered

- **Let the model write the whole plan.** Quick to build, but with invented trains and wrong totals.
- **Several agents talking to each other.** More calls, cost and ways to fail, without better plans for a task of this size.
- **An agent framework.** It would hide the limits, progress and costs that need control here.

## Consequences

- Plans are repeatable and can be tested without a model.
- Planning works without AI, through a form.
- New abilities need a new tool, not only a new prompt.
- The travel guides are few, so their vectors are kept in memory. A vector database can take over behind the same
  interface.
