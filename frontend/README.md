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

## Design

- Colours, text sizes and the font are set once, in `src/index.css`: `brand` (peacock) for actions and links, `accent`
  (marigold) for the one most important button on a page.
- Buttons, fields, cards and messages come from `components/ui/basics.tsx`. Use them instead of new styles.
- Icons are from [Lucide](https://lucide.dev), and the font is [Anek Latin](https://fonts.google.com/specimen/Anek+Latin).
  Both are part of the build, so nothing is loaded from another website.
- Every page has a loading, an empty and an error state: `Loading`, `EmptyState`, `Problem` and `FullPageMessage`.
