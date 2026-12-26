# TripPilot web app

React 19, TypeScript, Vite and Tailwind CSS.

```bash
npm install
npm run dev        # http://localhost:5173
npm run lint
npm run build
```

| Variable | Default |
|---|---|
| `VITE_API_BASE_URL` | `http://localhost:8080` |
| `VITE_NOTIFICATION_BASE_URL` | `http://localhost:8091` |

- `pages` has one component per address, `components` the parts they are made of.
- `services` has one function per API call; `lib/api.ts` handles login tokens and errors for all of them.
- `hooks/useLoad` loads data for a component, `hooks/useAction` runs something the user clicked.
