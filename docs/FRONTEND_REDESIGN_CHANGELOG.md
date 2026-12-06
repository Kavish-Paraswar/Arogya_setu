# Frontend redesign changelog

Branch `feature/frontend-redesign`, local only. Frontend files only; no API, state, utils, route or flag logic changed.

## Baseline (commit 7ba8860, before any change)

| Check | Baseline |
|---|---|
| `npm test` (node) | 17 pass |
| `npm run test:ui` (Vitest) | 11 files, 45 tests pass |
| `npm run build`, total JS | 610.2 kB (largest chunk `index` 303.5 kB); CSS 33.8 kB |
| Budget (+15 %) | 701.7 kB JS |
| API contract, distinct `METHOD path` | patient 21, doctor 17, admin 9, language 8 |
| Console warnings over all flows | 45, all from one Register page issue (duplicate React key) |
| Horizontal overflow at 390 px | none found on 36 routes |

The baseline was taken from a separate worktree at `7ba8860` that ran against the same demo backend and database (fictional `@example.invalid` accounts only). Screenshots and the request logs are kept outside the repository.

### Issues found in the baseline (beyond the review list)

1. The `index.html` favicon link pointed at `/favicon.svg`, which did not exist (404 on every page load).
2. The `earth-600` text colour measured 4.1:1 on white, below WCAG AA for small text.
3. The `LocalizedText` key bug on the Register stepper was the only source of console warnings in every flow.

## What changed

The concept is a village health notice board: warm paper and ink colours, Mukta for text, Fraunces for display headings (Hindi and Marathi fall back to Mukta), flat surfaces with borders instead of stacked shadows, and dates shown as tear-off blocks.

| Area | Change |
|---|---|
| Foundation | Warm grey palette replaces `slate`; tokens for ink, paper, line, turmeric, earth and success/warning/danger/info. Fonts load once from `index.html`. Reduced motion is respected everywhere. |
| Primitives | `Button` (variants, sizes, `loading`), `Field`/`TextInput`/`Select`/`Textarea`, `Tabs` (arrow/Home/End keys), `Sheet` (native `<dialog>`, focus returns to opener), `ToastProvider`/`useToast` (polite live region), skeletons, `Brand`, `ProfileAvatar`, `DateBlock`/`DayStrip`/`RelativeDay`, `EmptyState` with line-drawn motifs, `useSlashFocus` (`/` focuses search). |
| App shell | Grouped sidebar with a distinct icon per destination, quieter top bar with the page's single `h1`, mobile bottom nav with four primary items plus a More sheet, an app-shaped loading skeleton. |
| Public pages | Landing page rebuilt around a posted visit notice, a schedule fragment and a prescription fragment; call-108 panel. Login has a split layout, show-password toggle and a recovery disclosure. Register has a real stepper (`aria-current="step"`), role cards and a village preview. |
| Patient | Dashboard with a "Next for you" card and a 14-day strip. Booking uses slot chips instead of a select. Doctor search has a sticky filter bar with specialization chips. Village visits grouped by day. Records grouped by month on a timeline. Medicine-first prescriptions. Notifications grouped by day with unread markers. Receipt cards. The symptom assistant has an urgency meter. Account settings use a two-column layout with readable field labels. |
| Doctor | Dashboard with a "Today" timeline, a "now" marker and a "Start visit" action that opens the visit workspace; the assistants sit in a right rail. Verified doctors see their verification details collapsed. |
| Admin | KPI cards link to filtered lists. Trend chart restyled (same SVG structure and table). Bar lists for specializations and villages. List pages have a filter panel, active-filter chips, a sticky table header, a dash for empty cells (with "Not provided" for screen readers) and clearer pagination. The review page is laid out in sections, with a sticky action bar. |
| 404 | Route motif, the path that was opened, and a link back to the signed-in user's home. |
| i18n | 166 new English strings, each with Hindi and Marathi. No existing key removed or renamed. |

Kept as they were: everything in `src/api`, the logic in `src/state` and `src/utils`, routes, feature-flag gating, form field names and values, what is submitted and when, AI call timing, and the voice screens (`CommunicationPage`, `SelfServiceCallPanel`, `AdminCallDashboard`, `VoiceOperations`, `VoiceMetrics`, `i18n/voice*`).

## Issues fixed

1. Register stepper used a duplicate React key (the source of all 45 baseline console warnings).
2. Missing `/favicon.svg` (404 on every load); added.
3. `earth-600` text failed AA contrast (4.1:1); retuned to `#a84f10`.
4. Fonts were requested twice (CSS `@import` and `index.html`).
5. Pages rendered two `h1`s (top bar and page header); the page header is now an `h2`, and the admin review title is an `h2`.
6. The sidebar background stopped part-way down long pages.
7. Several sidebar destinations shared the same icon.
8. The mobile header was crowded, and the greeting appeared twice on dashboards.
9. Admin tables could push the page wider than the screen (screen-reader-only text escaping the scroll area); fixed.
10. Raw English in new `aria-label`s and labels; now translated.

## Verification (after)

| Check | Before | After |
|---|---|---|
| `npm test` (node) | 17 pass | 17 pass |
| `npm run test:ui` (Vitest) | 11 files, 45 tests | 13 files, 52 tests (new: primitives, register stepper) |
| `npm run test:dev` (needs the dev server) | — | pass |
| Total JS | 610.2 kB | 700.0 kB (+14.7 %, budget 701.7 kB) |
| Largest chunk (`index`) | 303.5 kB | 339.0 kB |
| CSS | 33.8 kB (6.8 kB gzip) | 56.9 kB (10.7 kB gzip) |
| API contract, distinct `METHOD path` | patient 21, doctor 17, admin 9, language 8 | identical sets in all four flows |
| Console warnings and errors over all flows | 45 | 0 |
| Screenshots, 36 routes × 1440/390 px, English and Hindi | — | no console issues, no horizontal overflow |

The Playwright voice specs need a voice-enabled demo backend on port 5002 with their own seeded accounts, which was not available. Their shell-level locators were replayed against this build instead: the email/password labels and "Sign in" button, a single "Call Agent" heading and a single checkbox on `/communications`, no overflow at 390 px, one `Language` combobox, and the Hindi `h1` "कॉल और फॉलो-अप".

## Skipped or partial

- Voice screens: checked only, as required. No markup or text changes.
- To stay inside the bundle budget: dayjs was replaced by native `Date` in `DateBlock`, some new landing and auth copy was shortened, and icons already in the bundle were reused.
- Admin column headers and filter labels still come from `label()`, unchanged, so their outputs (and anything keyed on them) stay the same. Most are not translated, as before.
- The "Explain simply" button, the urgency labels, the emergency banner, the charts and the records search keep the exact text and structure the tests rely on.
