# Tests

| What | Where | Needs |
|---|---|---|
| Unit and integration tests | `mvn verify` in each service | Docker, for MySQL in Testcontainers |
| Browser tests | `npm run e2e` in `frontend` | MySQL, Chrome or Edge |
| Conversations with the AI | `npm run ai:check` in `frontend` | MySQL, Chrome or Edge, an OpenAI key |

GitHub runs the first two for every pull request. The conversations cost money and only run when somebody starts them.

## Browser tests

A real browser uses the website with the real services, once in the size of a computer and once in the size of a phone:

- **The whole journey:** plan without an account, change the plan, save it, invite a friend, note a booking, keep the
  ticket, share the cost also with somebody who joins later, cancel.
- **The account:** sign out and in, a wrong password, a new password with the link from the email.
- **The admin area:** answer a message, block an account and open it again, and see a mistake from somebody's browser.
- **When something goes wrong:** an unknown town, a lost connection, a page that does not exist, the trip of a stranger.
- **Everybody can use it:** see below.

They start their own copy of TripPilot on other ports, with databases of their own (`trippilot_e2e` and
`trippilot_e2e_simulator`), built-in places and no AI. Maps and everything else outside is blocked, so a slow website
somewhere else cannot break them. Nothing that you run yourself is touched.

```bash
mvn -q package -DskipTests -f backend/pom.xml
mvn -q package -DskipTests -f provider-simulator/pom.xml
cd frontend
E2E_DB_PASSWORD=... npm run e2e                      # all
npm run e2e -- --project=phone e2e/journey.spec.ts   # one part
```

`E2E_DB` (`localhost:3306`), `E2E_DB_USER` (`root`) and `E2E_DB_PASSWORD` say where MySQL is. `E2E_BROWSER` chooses the
browser: `msedge` on Windows and `chrome` elsewhere. After a failure, `node_modules/.e2e/results` has a recording of
every step, and the log of the backend is next to it.

## Everybody can use it

The goal is WCAG 2.2, level AA. The browser tests check every page for it:

- The rules that a program can check, such as contrast, names of buttons and order of headings, with
  [axe](https://github.com/dequelabs/axe-core).
- Signing in and choosing a town with the keyboard alone.
- Nothing sticks out at a width of 320 points, or with letters of double size.
- Screen readers are taken to the heading of a new page, and hear how many towns were found.

A program finds only a part of all problems. Nobody has tried TripPilot with a real screen reader yet, so we do not claim
that it fully meets the standard.

## Conversations with the AI

Twenty conversations in [`conversations.spec.ts`](../frontend/e2e/ai/conversations.spec.ts) show how good the AI planner
is: complete and incomplete wishes, budgets, children and older people, food, changes to a plan, Hinglish, and people who
want something else than a trip. Each one checks

- the **wishes**: dates, people, transport, food and budget are in the plan,
- the **answers**: short, in plain words, and with no sum that is not in the plan or in the question,
- the **limits**: no invented prices, no claim to have booked something, and no instructions given away.

Set `OPENAI_API_KEY` in `.env`, then:

```bash
cd frontend
npm run ai:check                      # all twenty
npm run ai:check -- -g "wheelchair"   # one of them
```

Run them before you change the instructions in `prompts/planner.txt` or the model, and again afterwards. The AI does not
answer the same way twice: if one conversation fails, repeat it before you draw conclusions.
