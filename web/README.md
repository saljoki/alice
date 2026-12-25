# Alice web

React 19, TypeScript, Vite. In production it is served from the same origin as the API.

```
npm install
npm run dev:mock     # without a backend: http://localhost:5173/?mock=home
npm run dev          # against the backend on localhost:8080
npm run build        # into dist/
npm run typecheck
npm run lint
npm test             # Vitest: rules, API client, contrast of the colours
npm run e2e          # Playwright and axe on the built app, phone and desktop, light and dark
```

`npm run e2e` uses a simulated API. `npm run e2e:backend` runs whole journeys on the real backend, which has to be running with the built web app: `npm run build`, then `./mvnw spring-boot:test-run` in `backend/`.

Both run in Chromium. `E2E_BROWSER=firefox npm run e2e` or `E2E_BROWSER=webkit npm run e2e` takes Firefox or WebKit, the engine of Safari, as an iPhone. A new machine needs the browser first: `npx playwright install chromium`, or `--with-deps webkit`.

**WebKit takes our session cookie only over HTTPS**, also on localhost, so signing in fails on `http://localhost:8080`. Expect the same in Safari. Start the backend with a certificate of your own, as the journeys in [CI](../.github/workflows/ci.yml) do, and set `ALICE_URL=https://localhost:8080` for the tests.

Node 22.22 or newer.

## Where things are

| Folder | What it holds |
|---|---|
| `src/api/` | The contract as types (`types.ts`), one function for each endpoint (`alice.ts`), CSRF, problem codes and retries (`client.ts`) |
| `src/domain/` | Rules without React, for example `standing.ts`: the one place that decides where someone should be |
| `src/queries/` | Every read as a TanStack query, and `useStanding` |
| `src/app/` | Routes, frames, the help and SOS controls, the service worker |
| `src/ui/` | Components. See all of them at `/kit` in development |
| `src/features/` | One folder for each feature, one file for each screen, with its own CSS file in `@layer features` |
| `src/features/player/` | `ActivityPlayer`: plays any activity from "ready" to "finished", wherever it comes from. SOS uses its breathing part |
| `mock/` | The whole API in memory, for development and for states that are hard to reach on the real backend: delays, failures and presets. `e2e-backend/` runs against the real one |

`src/api` and `src/domain` don't import React, so that the mobile app can use them later.

## Building a screen

- Start with `<Page title="…">`. It sets the heading and the tab's title, and moves focus there after a change of screen.
- Read with `<Loaded query={useQuery(queries.week())}>`: it covers loading, failure and another try. After a write, put the answer into the cache with `queryClient.setQueryData(queries.week().queryKey, week)`, or invalidate what changed.
- **Moving on:** after a write that changes where someone should be (profile, last questionnaire, plan accepted), invalidate `me`, `due` or `allocation`. The gate in `App.tsx` then sends them on. After signing in or out, call `startSession`. It tells the other tabs too: they drop everything that belongs to somebody else.
- **Safety notices:** if an answer has `safety` with `display: 'screen'`, call `useShowHelp()({ over: '/next/path' })`. With `card`, invalidate `queries.safetyCard()`.
- **Help and SOS** open on top of the current screen, which keeps its state. `useCovered()` is true meanwhile: a player pauses then. A new address would close them while someone reads. So use `<Redirect>` from `controls.tsx`, never `<Navigate>`, and wrap every move that follows an answer: `moveOn(() => navigate('/'))`. Both wait until the user has closed help or SOS.
- Only reads are repeated automatically. Create the ID of a completion or an SOS use once, before the first try, and send the same one again.
- Space out the fields of a form with `.form-stack`. After a press with something missing, `useFocusOnError` moves the focus to the first field with a problem.
- `hasCode(error, 'invalid_code')` for expected refusals, `problemText(error)` for all others.
- Texts that vary by tone come from `useText()`, which has the neutral wording built in.
- Records that may be lost for a while but not for good (help opened, SOS used) go through `domain/outbox.ts`. Usage events go through `recordEvent` and may be lost.
- **Journal text** stays in the memory of the page. Never put it in storage, a query, an event or an error (D-23, W-1).
- Texts from the backend with `draftWording` or `draftContent` get `<Status tone="draft">`.
- Add the screen to `e2e/screens.spec.ts`. `expectGoodScreen` checks accessibility and that help is within reach.
- Add it to `e2e-backend/screens.spec.ts` too, which does the same with real data.
- Add it to `src/app/laterScreens.ts` unless people need it at once. It then loads when it is opened, and the first download stays small. Help and SOS always start with the app.
- When a step replaces another on the same screen, move the focus: `focusHeading()` does it for the heading of the page.
- A call that can answer `fresh_sign_in_required` (export, deletion): show `<ConfirmItsYou>` and repeat the call from `onConfirmed`.

**Programmes:** `ProgrammeSessionPage` plays the parts of a session one after another with the same `ActivityPlayer` as the week. The rating is part of the completion, so it is asked before saving. Someone who leaves that screen without pressing the button is still counted, without a rating. Questionnaires that belong to a session come after it, on their own screens.

**Public pages** (`src/features/public/`) are outside the gate: privacy notice, terms, exercise, support and account deletion. App stores link to them, so their paths must stay. All but support are marked as drafts. `<ToAdd>` marks what is still missing: search for it before launch.

## Mock states

`?mock=<state>` on any page starts from that state, for example `/?mock=offer`. An unknown name lists them all. `&mock-delay=2000` makes every call slow, `&mock-fail=/plan` breaks matching ones. The sign-in code is always 123456. Every browser and every test has its own state.

## Design

A proposal until the brand toolkit is ready (TBD-DES-01, TBD-DES-02). All values are in `src/styles/tokens.css`.

**The idea:** a British landscape in flat, printed colour, like an old railway poster. Each pillar is a part of the view, and the week is a view that fills with colour as activities get done. There are no streaks and no targets (D-57).

| | Colour | Icon |
|---|---|---|
| Move | Gorse, `--move` | A hill with a path |
| Connect | Heather, `--connect` | Two hills that meet |
| Calm | Water, `--calm`. The SOS button too | Still water |

Help and errors are rowan (`--help`), and nothing else is. Everything else is chalk and slate, so a colour always means something.

- **Type:** Hammersmith One for headings, after Johnston's lettering for the London Underground. Atkinson Hyperlegible Next for the rest, made for people who find reading hard. It also draws the figures in headings, because a Hammersmith "1" looks like a capital "I" in "NHS 111". Both are bundled. Nothing is loaded from elsewhere.
- **Space:** steps of 4 px (`--space-1` to `--space-8`), used through `.stack` and `.row`.
- **Corners:** 10 px on things you press, 20 px on things that hold something. Don't put a card in a card.
- **Motion:** only as an answer to an action. Nothing loops, except a breathing exercise. Off with "reduce motion".
- **Contrast:** at least 4.5 to 1 for text and 3 to 1 for borders in both themes, checked by `tokens.test.ts`. Colour is never the only sign.
- **Layout:** phone first, from 320 px. From 1024 px the bar at the bottom becomes a rail at the side, and joining gets the landscape beside it.

## Offline

`scripts/generate-content.ts` turns the help and consent texts, the SOS exercises and the neutral texts of `config/` into JSON that is part of the app. The build stops if a text is missing. The service worker (`src/app/sw.js`) keeps the app itself on the device, so help opens with no network. It never stores an answer of the API. SOS works offline too.
