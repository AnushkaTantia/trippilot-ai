# API

The complete, always current description is generated from the code: run core-service and open
http://localhost:8080/swagger-ui.html.

- All addresses start with `/api/v1`.
- Log in with `POST /auth/login` and send the token as `Authorization: Bearer <token>`. It works for 15 minutes.
  `POST /auth/refresh` gives the next one, with the cookie that logging in has set.
- Errors use [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) (`application/problem+json`). Show `detail` to the user.
- Send `X-Request-Id` to find a request in the logs again. Every response has one.

| Status | Meaning |
|---|---|
| 400 | The request is not valid |
| 401 | Not logged in, or wrong email or password |
| 404 | Does not exist, or you have no access to it |
| 409 | Not possible at the moment, for example because prices have expired |
| 429 | Too many requests; `Retry-After` says how many seconds to wait |
| 502 | An outside provider failed |

## Main calls

| Call | |
|---|---|
| `POST /auth/register`, `POST /auth/register/{id}/confirm` | Ask for an account, then confirm it with the code from the email. Logs in too |
| `POST /auth/login`, `POST /auth/refresh`, `POST /auth/logout` | Log in, stay logged in, log out |
| `POST /auth/password/forgot`, `POST /auth/password/reset` | Get a link by email, then choose a new password with it |
| `GET /auth/sessions`, `DELETE /auth/sessions/{id}` | Where somebody is logged in, and how to end it |
| `GET /users/me`, `PUT /users/me` | Name and email address. Fields that are missing stay as they are |
| `POST /auth/account/password` | Change the password. Needs the old one, and ends all other logins |
| `POST /auth/account/email`, `POST /auth/account/email/confirm` | Ask for another email address, then confirm it with the code sent there. Tokens for the old address stop working: call `/auth/refresh` |
| `POST /users/me/agreements` | Agree to the newest terms and privacy policy. `agreedToPolicies` in `GET /users/me` says whether that is needed |
| `GET /support`, `POST /support/messages` | Who runs the website, and writing to them. No login needed |
| `GET /users/me/data` | A copy of everything about this person |
| `POST /auth/account/delete` | Delete the account. Needs the password; 409 while there are demo bookings to cancel |
| `GET /destinations/towns?text=` | Towns while somebody is typing. No login needed |
| `GET /destinations/places`, `POST /destinations/photos` | Sights in a town, and free photos of sights with their credits. No login needed |
| `POST /planning/guest-plans`, `GET /planning/guest-plans/{key}` | Plan from a form without a login. The plan is kept for 7 days |
| `POST /planning/guest-plans/{key}/claim` | Move such a plan into the account of whoever is logged in |
| `POST /planning/plans` | Plan from a form |
| `GET /planning/sessions/{id}/options`, `GET /planning/guest-plans/{key}/options` | Trains, buses, flights, cabs and hotels to choose from |
| `GET /planning/sessions/{id}/places`, `GET /planning/guest-plans/{key}/places` | Sights and restaurants to add to a day |
| `PUT /planning/sessions/{id}/choices`, `PUT /planning/guest-plans/{key}/choices` | Choose, leave something out, or arrange the days by hand |
| `POST /planning/sessions`, `POST /planning/sessions/{id}/messages` | Talk to the agent |
| `POST /planning/sessions/{id}/approve` | Save the plan as a trip |
| `GET /trips/{id}/itinerary` | The plan, day by day |
| `GET /trips/{id}/own-bookings` | What to book on which website, and what is booked |
| `PUT /trips/{id}/own-bookings/offers/{offerId}` | Tick something off, with booking number and price, and for trains `ticketStatus`: `CONFIRMED`, `RAC` or `WAITING` |
| `POST /trips/{id}/own-bookings/{bookingId}/cancel` | It was cancelled on the other website. `refund` is what came back |
| `GET /trips/{id}/files`, `POST ...`, `GET .../{fileId}`, `DELETE .../{fileId}` | Tickets and papers. Upload as a form with `file` and, if it belongs to a booking, `bookingId`: PDF, JPG, PNG or WebP up to 5 MB |
| `GET /users/me/travellers`, `POST ...`, `PUT .../{id}`, `DELETE .../{id}` | People whom somebody saved. `allowed: true` says that they agree |
| `GET /trips/{id}/travellers`, `PUT .../{travellerId}`, `DELETE .../{travellerId}` | Who comes on a trip. Members add their own people; owners and editors can take out anybody |
| `POST /trips/{id}/checkouts` | Demo booking only: start to pay. Needs an `Idempotency-Key` header |
| `POST /checkouts/{id}/payment` | Confirm the payment |
| `GET /trips/{id}/booking` | Offers, prices and the progress of the bookings |
| `POST /checkouts/{id}/cancel`, `POST /checkouts/{id}/bookings/{bookingId}/cancel` | Cancel everything or one booking. `refund` is the sum that the user has seen; 409 if it has changed |
| `GET /trips/{id}/disruptions`, `POST .../{id}/approve` | Delays and suggested changes |
| `POST /trips/{id}/invitations`, `POST /invitations/{token}/accept` | Travel together |
| `GET /trips/{id}/expenses` | Shared costs and who owes whom |
| `GET /notifications` | From notification-service |

## Progress of a plan

Only `origin`, `destination`, `startDate`, `endDate` and `travelers` are needed to plan. `needs` says who travels:

```json
{
  "origin": "Lucknow", "destination": "Agra", "startDate": "2027-02-10", "endDate": "2027-02-13",
  "travelers": 5,
  "needs": { "childAges": [4, 9], "seniors": 1, "walking": "LITTLE", "food": ["VEGETARIAN"], "foodNote": "no nuts" }
}
```

`travelers` counts everybody, also the children. `walking` is `NORMAL`, `LITTLE` or `WHEELCHAIR`. `food` can contain
`VEGETARIAN`, `JAIN`, `VEGAN` and `HALAL`.

The first plan for a town can take a while. With `Accept: text/event-stream`, `POST /planning/plans` and
`POST /planning/guest-plans` answer with server-sent events instead of waiting until the plan is ready.

| Event | Data |
|---|---|
| `step` | What is starting: `TOWNS`, `HOTELS`, `SIGHTS`, `TRAVEL` or `COSTS` |
| `done` | The same answer as without events |
| `error` | Why there is no plan, as a text for the user |

## Choosing

The options of a plan are three lists: `outbound`, `inbound` and `hotels`, the best for this trip first. What is in the
plan has `chosen: true`. A choice is the `key` of a fare or the `id` of a hotel. The answer is the new plan.

```json
{
  "outbound": "TRAIN|2027-02-10T17:35|AC 3 Tier (3A)",
  "inbound": "OWN", "leaveAt": "2027-02-13T15:00",
  "hotel": null,
  "skip": ["FOOD"]
}
```

- `null` or nothing: TripPilot chooses. Send all choices every time, because they replace the ones before.
- `OWN`: they have a ticket, a car or a place to stay. `arriveAt` and `leaveAt` say when they reach and leave the
  destination.
- `skip` can contain `CABS` and `FOOD`.
- What somebody takes care of has the `costSource` `NONE` and no offer, so it is not on the booking list.
- A choice that no longer exists is replaced, and `warnings` says so.
- A plan that is saved as a trip answers with 409.

## Arranging the days by hand

`days` in the choices replaces the days that TripPilot planned. Send every day of the trip: one that is missing is free.
Without `days`, or with an empty list, TripPilot plans them.

```json
{
  "days": [{
    "date": "2027-02-11",
    "stops": [
      { "kind": "VISIT", "placeId": "osm-way-375257537", "title": "Taj Mahal", "start": "07:15", "minutes": 120 },
      { "kind": "LUNCH", "title": "Lunch nearby" },
      { "kind": "EVENT", "title": "Visit Aunt Meera", "start": "16:00" },
      { "kind": "DINNER", "placeId": "osm-node-123", "title": "Dinner at Dasaprakash" }
    ]
  }]
}
```

- The stops stay in this order. Without `start` they begin as soon as people can be there, and without `minutes` they
  take as long as usual.
- `warnings` says when a sight is closed at that time, or when a wanted time is too early to be there.
- A changed day with something that does not fit is refused with status 400 and the reason. If a day becomes too short
  later, because of another train, the stop is left out and `warnings` says so.

## Fees, opening hours and weather in a plan

- `costSource` of an item: `PROVIDER` is an offer, `CHECKED` an entry fee that was looked up, `ESTIMATE` our own guess,
  and `NONE` means there is nothing to pay.
- `place.visit` has the fee for one adult and the opening hours in the
  [OpenStreetMap format](https://wiki.openstreetmap.org/wiki/Key:opening_hours). It is missing if nothing is known.
- `climate` is the usual weather of these days in past years. It is `null` when the forecast
  reaches the whole trip, or when nothing is known.
- A trip to a place that is closed for the season gets status 400 with the reason.

## Messages from the agent

`POST /planning/sessions/{id}/messages` answers with server-sent events.

| Event | Data |
|---|---|
| `status` | What the agent is doing, as text |
| `plan` | The new plan, as JSON |
| `message` | The agent's answer, as text |
| `error` | What went wrong, as text |
| `done` | Always last after a complete answer |

## Webhooks

`POST /webhooks/razorpay` and `POST /webhooks/providers` need no login. The request body is signed with HMAC-SHA256.

## MCP

`POST /mcp` is a stateless [Model Context Protocol](https://modelcontextprotocol.io) server with the planning tools. It
uses the same login token, so an assistant needs a new one every 15 minutes.
