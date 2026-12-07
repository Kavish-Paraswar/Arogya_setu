# Frontend Redesign Prompt: Arogya Rural

> Paste this whole file into a coding agent (Claude Code) opened at the repository root.
> It is written for the agent. Work through it in order and reason step by step as described in Section 4.

---

## 0. Your role and the goal

You are a senior full-stack engineer and product designer. You have shipped healthcare software for low-bandwidth,
multilingual users. Your job is to make the **Arogya Rural** React frontend look and feel like a real, crafted product
rather than a generated template. It also has to become more interactive and pleasant to use.

**Success means:**
- A first-time visitor would believe a small, careful team designed it for rural Maharashtra.
- Every existing workflow works exactly as before: the same API calls, routes, permissions, feature flags, validation
  and translations.
- There are zero new bugs, zero new console errors or warnings, and zero broken connections to the backend.
- Every existing test still passes, and the new components have tests of their own.

This is a **presentation-layer** project. You change how things look, read, move and respond. You do not change what the
app does or what data it exchanges.

---

## 1. Hard rules (do not break any of these)

1. **Git.**
   - Create a new local branch `feature/frontend-redesign` from the current `feature/improvements` HEAD.
   - Commit locally after each step, one logical change per commit. End each commit message with
     `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
   - **Never run `git push`**, never open a pull request, and never touch `main`. The user will review and push.
2. **Frontend only.** Do not modify `backend-springboot/`, `ai-service/`, `scripts/`, `render.yaml` or any `.env*` file.
3. **No behaviour changes.** Do not change any of the following:
   - **Data layer:** `src/api/*.js` (endpoints, params, payloads, timeouts) and the logic in `src/state/*` (AuthContext,
     LocaleContext, useFeatures, useSpecializations).
   - **Logic utilities:** `src/utils/*` (apiError, formatters, registration, allergyCheck,
     notificationDestination).
   - **Routes and gating:** the route table in `src/App.jsx` (paths, roles, redirects) and the feature-flag gating
     conditions (`features.explain`, `features.previsitSummary`, `features.noShow`, `features.demandForecast`,
     `features.triageTrends`, `features.allergyCheck`).
   - **Validation and form semantics:** the rules and form field `name`/`value` semantics.
   - **What is submitted, and when.**
   - **AI calls:** when an AI call happens. Calls stay on explicit user action where they are today.

   You may move JSX around, split large components into smaller presentational pieces, and add purely visual state such as
   open/closed, hover, active tab or animation.
4. **API calls must be identical.** For every flow in Section 7.3, the set of HTTP requests (method + path) the browser
   makes must be the same before and after your work. You will measure this; do not guess.
5. **Translations.** Never remove or rename keys in `src/i18n/messages.js`, `copy.js`, `voice.js` or `voiceTerms.js`. When
   you write a new English string, add Hindi and Marathi entries in the same commit. Use the existing `LocalizedText`
   component or `useLocale().translate`. Clinical text entered by users is never translated.
6. **Voice and calling screens get a light touch.** These are `CommunicationPage`, `SelfServiceCallPanel`,
   `AdminCallDashboard`, `VoiceOperations`, `VoiceMetrics` and `src/i18n/voice*`.
   - They may inherit the new look through shared primitives and tokens.
   - Do not restructure their markup, text, labels, roles, `window.confirm` calls or control flow.
   - Their tests and the Playwright specs in `frontend/tests/browser/` pin them closely.
7. **Dependencies.**
   - Add **no new runtime npm dependencies.** Use React 18, Tailwind 3.4, `clsx`, `lucide-react`, `dayjs` and
     hand-written SVG/CSS.
   - Do not upgrade Tailwind, React, Vite or React Router.
   - If you believe a dependency is truly necessary, stop and explain why in your report instead of adding it.
8. **Honesty.** "Real" means credible, not fabricated.
   - **Never invent** statistics ("10,000+ patients served"), testimonials, partner logos, awards, doctor names, or
     ratings.
   - The landing page may only state true facts about the product: three languages, village-wise schedules, verified
     doctors, records linked to visits, AI that is advisory, and 108 for emergencies.
   - No lorem ipsum. No new AI-generated photos. You may draw simple SVG illustrations and motifs yourself.
9. **Accessibility is a requirement, not a polish item.**
   - WCAG 2.1 AA contrast, visible focus on every interactive element, and fully keyboard-operable menus, drawers, tabs
     and dialogs.
   - `prefers-reduced-motion` must be respected, touch targets must be at least 44px on mobile, and `lang` must be correct
     for Devanagari text.
10. **Performance.**
    - The production bundle (sum of JS assets reported by `npm run build`) may grow by at most **15%** over baseline.
    - No layout shift on load.
    - Images keep their dimensions or aspect ratio.
    - Fonts load once with `display=swap`.
11. **Stop and report rather than improvise.** If a change would require touching something rule 3 forbids, or a test
    would have to change its *meaning*, stop that task. Record why in the report and move on.

---

## 2. Facts about the current frontend (verified by review)

### 2.1 Stack and structure
- Vite 6, React 18, React Router 7, Tailwind 3.4 (`tailwind.config.js` defines `brand` teal, `earth` orange, `field` green,
  `shadow-soft` and `shadow-card`), `lucide-react` icons, `clsx` and `dayjs`.
- Fonts: Inter + Space Grotesk. They are loaded **twice**: a `<link>` in `index.html` and an `@import` in `src/index.css`.
- `index.html` sets `<body class="bg-slate-50">`, while `src/index.css` paints a cream `#fbf8f1` gradient, which is
  inconsistent.
- Shell: `src/layouts/DashboardLayout.jsx` contains `Sidebar` (desktop), `TopBar` (greeting, language, notifications bell
  with unread count, profile, logout, mobile menu) and a fixed bottom nav on mobile that shows the first 5 sidebar items.
- Primitives: `Button`, `Card`, `SectionCard`, `StatCard`, `Badge`, `PageHeader`, `EmptyState`, `LoadingState`
  (`LoadingSpinner`, `SkeletonCard`, used in only ~4 places), `ProfileAvatar`, `Brand`, `ConfirmActionModal` (native
  `<dialog>`), `LanguageSelector` and `LocalizedText`.
- Pages: Landing, Login, Register (4-step), PatientDashboard, DoctorDashboard (contains the Complete Visit form with the AI
  assistants), AppointmentPage plus AppointmentForm, DoctorsPage, DoctorDetailsPage, VillageVisitsPage (patient and doctor
  modes), MedicalRecordsPage, PrescriptionsPage, NotificationsPage, ReceiptsPage, AIAssistantPage, ProfilePage,
  CommunicationPage, NotFound, and admin pages (`AdminShell`, `AdminOverviewPage` also used as Reports, `AdminListPage`,
  `AdminDetailPage`).
- Opt-in feature components (hidden unless a backend flag is on): `AiExplain`, `PreVisitSummary`, `AdminInsights`,
  `AllergyWarnings`, `Sparkline` and `TrendChart`.

### 2.2 Why it currently reads as AI-generated
Address every point below.
1. **One recipe repeated everywhere.** A small green "eyebrow" line, a Space Grotesk heading, then a grid of identical white
   cards, each with a lucide icon in the top-left corner. The landing page stacks this recipe four times in a row (problem,
   how it works, features, AI).
2. **No visual hierarchy.**
   - Almost every surface is `rounded-lg border border-slate-200 bg-white shadow-card` (about 180 `rounded-*` usages).
   - Primary, secondary and tertiary content all carry the same weight.
3. **Decorative icons.** Icons appear on nearly every label and card, whether or not they carry meaning. The patient
   sidebar reuses `Bell` twice and `FileText` twice.
4. **Default pairings.** Inter + Space Grotesk on cream with teal is the stock "AI startup" look. Neither font contains
   Devanagari, so Hindi and Marathi fall back to an unstyled system font. That is a quality problem for the core audience.
5. **Specification-style copy.** Examples: "Interface structure supports English, Hindi, and Marathi expansion"; "The
   location hierarchy is not a side field. It is the core of the patient experience."; "Users can receive appointment and
   record updates."
6. **Dashboards repeat themselves.**
   - The TopBar says "Good morning, Name", and the patient PageHeader says "Good morning, Name" again.
   - Stat cards are icon boxes with a number.
   - Sections are stacked `SectionCard`s with no sense of "what do I do next".
7. **Admin pages are raw.**
   - Table headers come from camelCase field names (`label()` in `AdminListPage`).
   - Empty values print "Not provided" in every cell.
   - The filter grid is plain bordered inputs.
   - The `AdminShell` pill nav duplicates the sidebar.
   - Most of the markup is written as single very long lines.
8. **Flat states.**
   - Loading is mostly plain text ("Loading summary…", "Loading records…").
   - Success messages are inline green text.
   - There is little feedback on hover or press, and no transitions between states.
9. **Native widgets left unstyled.** For example, "Forgot password?" on Login is a default `<details>`/`<summary>` with a
   browser triangle.

### 2.3 Concrete bugs found during review (fix these, each with a test)
1. **Register stepper key bug.**
   - In `src/pages/RegisterPage.jsx` the step pills use `key=<LocalizedText text={label} />`. That passes a React
     element as the key, so every step gets the same key and React logs duplicate-key warnings.
   - On mobile (390px) the number and label render jammed together as "1Account".
   - Fix the key (use `label` or the index) and redesign the stepper.
2. **Fonts loaded twice.** Load fonts once, from `index.html`.
3. **Background mismatch.** `body` is `bg-slate-50` in `index.html` while the app paints cream. Pick one token.
4. **Mobile header crowding.**
   - On the 390px landing and register pages, the brand tagline wraps onto two lines next to the language control.
   - The header must fit on one row at 360px.
5. **Duplicate greeting** on the patient dashboard (TopBar and PageHeader).
6. **Duplicate sidebar icons** (Bell ×2, FileText ×2 in the patient nav). Each destination needs a distinct icon.
7. **Mobile bottom nav** shows the first five items of a long list. That includes "Calls & follow-ups" for every role,
   which is not the five most important destinations.
   - Choose per-role primary destinations, and put the rest in a "More" sheet.
   - Keep every route reachable.

Look for more issues while you work: console warnings, overflow at 360px, unreadable contrast, focus traps. Log each one
in the report with its fix.

### 2.4 Things tests depend on (keep them exactly)
Run `grep -rhoE "(getBy|findBy|queryBy|getAllBy)[A-Za-z]+\('[^']+'" frontend/tests` to refresh this list before you start.

**Visible text and accessible names that must stay** (in English, and in Hindi where a test switches language):

| Area | Pinned text and accessible names |
|---|---|
| Symptom assistant | `Analyze Symptoms` / `लक्षणों का विश्लेषण करें`; `Call 108` link with `href="tel:108"` / `108 पर कॉल करें`; `Emergency` / `आपातकाल`; `Low urgency`; the emergency banner has `role="alert"`; the symptoms field is the only `textbox` in that component |
| Prescriptions | the disabled `Explain simply` button when the explain flag is off; `Explain in my language` when it is on |
| Pre-visit summary | `Show history summary` |
| Allergy warnings | `Recorded allergies: …` in one paragraph; `None recorded`; `A reminder only. You can still save the visit.`; a `role="alert"` only when there are warnings |
| Admin insights | the cell text `5 / 2` must keep the class `text-rose-700` when over capacity, and `4 / 6` must not have it; `72% · HIGH`; `Unusual`; `Advisory only.`; `Symptom check trends` |
| Charts | `Sparkline` renders an `svg` with `role="img"` and an `aria-label` such as `Wadi: weekly appointments`; `TrendChart` draws exactly one `<rect>` per non-zero value plus a `table` for screen readers |
| Records page | the keyword input is the first `textbox`; the export `SEARCH_DEBOUNCE_MS` stays |
| Voice screens | everything in `CommunicationPage.test.jsx`, `SelfServiceCallPanel.test.jsx` and `AdminCallDashboard.test.jsx` (for example `Call Me`, `Verify demo call`, `Press 9`, `Save preferences`, `Withdraw calling consent`, `Resolve request`, `Patient ID`, `Phone with country code`, the radio buttons `हिन्दी` and `मराठी`) |

**Module paths and exports that tests import or mock (do not move or rename):**
- `src/components/SectionCard` stays a default export taking `{ title, children }`.
- `src/layouts/DashboardLayout` stays a default export taking `{ children }`.
- These components keep their current paths: `PrescriptionCard`, `RecordCard`, `PreVisitSummary`, `AdminInsights`,
  `AiSymptomAssistant`, `AllergyWarnings`, `TrendChart`, `SelfServiceCallPanel`, `AdminCallDashboard`.
- `src/pages/MedicalRecordsPage`, `src/pages/CommunicationPage`.
- `src/state/LocaleContext` (`LocaleProvider`), `src/state/useFeatures`.
- `src/api/ai`, `src/api/admin`, `src/api/records`, `src/api/client`.
- `src/utils/allergyCheck`, plus the util and i18n modules used by `tests/workflows.test.js`.

You may change classes, wrappers and layout around this pinned content. Keep the content, roles and names themselves.

---

## 3. Design direction

### 3.1 Concept: "the village health notice board, made trustworthy"
The product is about one moment: *"Is the doctor coming to my village, and when?"*
- Design it like a well-run public-health service: warm paper surfaces, confident ink typography, and a single strong
  accent.
- Information should feel **posted**, like dated schedule cards and clear notices.
- Avoid both clinical sterility and startup gloss.
- Calm, legible and dense where staff need density (doctor and admin); generous and reassuring where patients need
  reassurance.

### 3.2 Design tokens
Implement these in `tailwind.config.js` and as CSS variables in `src/index.css`.
- **Keep the existing color names** (`brand`, `earth`, `field`) so current classes keep working. Retune their values only if
  contrast requires it.
- **Add these tokens:**
  - `ink` (text): 900 `#14211e`, 700 `#33433f`, 500 `#5d6b67`
  - `paper` (surfaces): `#fbf8f1` app background, `#ffffff` raised, `#f4efe4` sunken/tonal
  - `line` (borders): `#e6dfd0`
  - `turmeric` (highlight): `#e0a526`, used sparingly for "today/next" markers
  - Semantic colors: `success`, `warning`, `danger`, `info`
- **Keep the accent single.** Brand teal is the action color. Earth orange is reserved for doctor-facing calls to action and
  warm highlights. Never use more than two accent colors in one view.
- **Type.**
  - Load in `index.html` only: **Mukta** (weights 400, 500, 600, 700; Latin and Devanagari) for UI and body text, and
    **Fraunces** (variable `opsz`, weight 600) for page titles and landing headlines.
  - Display stack: `"Fraunces", "Mukta", serif`, so Devanagari headings fall through to Mukta automatically.
  - Body stack: `"Mukta", system-ui, sans-serif`.
  - Remove Inter and Space Grotesk.
  - Set a modular scale (12/14/16/18/22/28/36/48) and line heights. Use at most three sizes per card.
- **Radius.** Choose deliberately: 6px for inputs and buttons, 10px for cards, 16px for hero and feature panels, and full
  for avatars and status dots. Do not round everything the same.
- **Elevation.** Default to borders and tonal fills. Reserve `shadow-soft` for floating things: dropdowns, sheets,
  dialogs and toasts.
- **Spacing.** Use a 4px grid. Dashboards use 16 and 24 px gaps, and the landing page uses 64 to 96 px section rhythm.
- **Motion.** 150 to 220 ms `ease-out`, animating only opacity and transform. No bouncing. Everything is disabled under
  `prefers-reduced-motion` (a rule already exists in `index.css`; keep it).
- **Iconography.** Use an icon only when it adds meaning: navigation, status, or an action whose meaning the icon
  clarifies. Remove decorative icons from headings and generic cards. Use one stroke width (1.75) and two sizes (16, 20).
- **Illustration.**
  - Draw two or three small inline-SVG motifs by hand: a dotted route line ending in a map pin, a simple village roofline,
    and a calendar tear-off.
  - Keep them monochrome in `brand`/`line` colors and use them on the landing page, empty states and the 404 page.
  - Keep the existing hero photo.

---

## 4. How to work: the per-task reasoning routine

For **every** task below, think through these steps in order and write a short note of each in your scratch notes.
Summarise them in the commit message body where useful.

1. **Restate** the task in one sentence, and state what must not change.
2. **Read** the component, every file that imports it (`grep -rn "ComponentName" frontend/src frontend/tests`), and every
   test that touches it.
3. **List the pinned contract:** text, roles, labels, classes, props, exports and feature-flag conditions from
   Section 2.4 that apply here.
4. **Design the smallest change** that achieves the visual goal. Prefer changing shared primitives over one-off classes.
   Prefer adding optional props over changing existing ones.
5. **Predict breakage.** Name which tests, pages or flows could break and why, and how you will check each.
6. **Implement.** Keep components readable: break the long one-line JSX you touch into formatted multi-line JSX. Keep
   behaviour-bearing code (handlers, effects, API calls) byte-for-byte identical unless moving it is unavoidable. If you
   must move it, move it without editing it.
7. **Verify.**
   - Run `npm test` and `npm run test:ui`.
   - Run `npm run build` and compare bundle size.
   - Take screenshots at 1440×900 and 390×844, in English **and** Hindi.
   - Do a keyboard pass: tab through everything, check focus is visible, and check Escape closes overlays.
   - Confirm there are no console warnings.
8. **Translate** any new strings (hi and mr) in `messages.js`.
9. **Commit** locally, one logical change per commit.
10. **Log** one line in `docs/FRONTEND_REDESIGN_CHANGELOG.md`: task id, what changed, files touched, tests added, and any
    known limitation.

---

## 5. Phase 0: baseline (do this before changing anything)

1. Create the branch: `git switch -c feature/frontend-redesign`.
2. Record baselines in your scratch notes:
   - `npm test` pass count (17 at the time of writing).
   - `npm run test:ui` file and test counts (11 files, 45 tests at the time of writing).
   - `npm run build` output, including each JS asset size and the total.
3. **Run the whole stack** so you can see logged-in screens. Follow the README "Quick Start":
   - MySQL.
   - The backend from `backend-springboot` with the `local` profile on port 5001.
   - The AI service on port 8000 (optional; AI panels show their own unavailable state without it).
   - `npm run dev` in `frontend`.

   Create test accounts:
   - **Admin:** run the backend once with `-Dspring-boot.run.profiles=bootstrap-admin` and `BOOTSTRAP_ADMIN_EMAIL` /
     `BOOTSTRAP_ADMIN_PASSWORD`. Optionally add `BOOTSTRAP_DEMO_DOCTOR=true` with `BOOTSTRAP_DEMO_PASSWORD` for a verified
     demo doctor. Then restart normally.
   - **Patient and doctor:** register them through the UI.
   - **Sample data:** as the doctor, publish two or three village slots; as the patient, book one; as the doctor, complete
     one visit with a prescription.
   - Use only fictional names and `@example.invalid` emails. Never use real personal data.
4. **Capture "before" screenshots** of every route in Section 6 for each role, at 1440 and 390 wide.
   - Use Playwright from `frontend`. Its bundled browser may not be installed; use the system Edge with
     `chromium.launch({ channel: 'msedge' })` rather than downloading browsers.
   - Save the screenshots to a scratch folder outside the repository.
   - Write the script to that scratch folder. Copy it into `frontend/` only to run it (so it can resolve
     `@playwright/test`), and delete it afterwards.
5. **Capture the API request log** per flow. Use Playwright `page.on('request')` filtered to `/api/` and record
   `METHOD path` with ids normalised to `:id`. Run it for the flows in Section 7.3. This is the contract you compare against
   at the end.
6. Write the baseline numbers and the list of extra issues you spot at the top of
   `docs/FRONTEND_REDESIGN_CHANGELOG.md`.

---

## 6. Implementation plan (in this order)

### Phase 1: foundation (tokens, fonts, global CSS)
- **1.1** Fonts: one `<link>` in `index.html` for Mukta + Fraunces with `display=swap` and `preconnect`. Remove the
  `@import` from `index.css` and update `fontFamily` in Tailwind. Check that Hindi and Marathi render in Mukta (inspect the
  computed font in a screenshot of a Hindi page).
- **1.2** Tokens: add `ink`, `paper`, `line`, `turmeric` and semantic colors, the radius scale and the shadow tokens. Map
  CSS variables. Make `index.html` body and `:root` use the same background.
- **1.3** Base styles in `@layer base`:
  - headings use the display font with tighter tracking;
  - body uses `ink-900` on `paper`;
  - consistent focus ring (keep the existing 3px focus outline rule, re-coloured to the token);
  - `::selection` color;
  - scrollbar styling that degrades safely.
- **1.4** Utility classes in `@layer components`: `.surface`, `.surface-sunken`, `.eyebrow` (replacing ad-hoc green
  eyebrows), `.kbd`, `.divider`, `.skeleton` (shimmer, disabled under reduced motion).

### Phase 2: primitives
Upgrade these in place with backward-compatible props, each with a Vitest test.
- **2.1 `Button`:** keep `as`, `variant`, `size`, `icon` and `type`. Add a `loading` prop (spinner plus `aria-busy`; the
  label stays for accessible name stability) and pressed and disabled states. Add a `ghost` variant. Do not change what
  existing variants mean.
- **2.2 `Card` and `SectionCard`:** new radius, border and tonal options. `SectionCard` gains optional `description` and
  `tone` (`default | sunken | highlight`) props. It must still render `title` and `children` exactly as before for existing
  callers, and stay a default export.
- **2.3 `StatCard`:** a cleaner number-first layout. Add optional `hint`, `to` (renders as a link card) and `trend`
  (`up | down | flat` with text). Drop the coloured icon box by default; show the icon only if passed and small.
- **2.4 `Badge`:** add a status-dot style. Keep every existing `variant` key and its meaning. Map `booked`, `completed`,
  `cancelled`, `pending`, `verified`, `rejected`, `paid`, `unpaid` and `waived` to semantic tokens.
- **2.5 `PageHeader`:** title, optional description, optional actions and optional breadcrumb. Remove the duplicated
  greeting pattern.
- **2.6 `EmptyState`:** an optional SVG motif and an optional primary action. Copy should be one short line plus a next
  step.
- **2.7 Loading:**
  - Add `Skeleton` building blocks (line, block, card, table rows) and use them wherever content loads.
  - Replace plain "Loading…" text with skeletons that match the final layout. Keep a visually hidden `role="status"` label
    for screen readers.
  - Keep any text that a test asserts.
- **2.8 New `Toast` (no dependency):**
  - A tiny context plus portal, `aria-live="polite"`, auto-dismiss at 4 s, pause on hover and focus, and dismiss on
    Escape.
  - Use it **in addition to**, not instead of, existing inline messages where tests assert inline text. Never use it to
    report errors that previously blocked an action.
- **2.9 New form fields:** `Field`, `TextInput`, `Select`, `Textarea`.
  - Each wraps a native element with label, hint, error and `aria-describedby`.
  - Native `name`, `value`, `onChange`, `required`, `min`, `max` and `type` pass straight through.
  - Adopt them page by page in Phase 4 without changing any validation.
- **2.10 New `Tabs`** (roving tabindex, arrow keys) and **`Sheet`/`Drawer`** (native `<dialog>`, focus return, Escape)
  for the mobile "More" navigation and long filter panels.
- **2.11 `ProfileAvatar` and `Brand`:**
  - Avatar uses a deterministic soft colour from the name, initials, and a `rounded-full` option.
  - Brand gets a refined mark (simplify the pin-plus-heart overlay into one clean SVG mark). It also gets a compact mode
    that never wraps.

### Phase 3: app shell
- **3.1 `Sidebar`:**
  - Group items under small section labels: *Care*, *Records*, *Account* for patients, and equivalents for doctors and
    admins.
  - Give each destination a distinct icon and a clear active state (a left indicator bar plus a tonal background).
  - Show the unread count next to Notifications using the existing unread-count fetch; reuse the TopBar logic without
    adding a second request.
  - Show the user block at the bottom.
  - **Keep the `navConfig` export and its `to` values.** You may add fields such as `group` and `primary`.
- **3.2 `TopBar`:**
  - Show the page title plus an optional breadcrumb. The greeting appears only on role home pages, and only once.
  - Keep the language selector, the notifications link with `aria-label="Notifications"`, the profile link and logout.
  - Replace the mobile grid menu with the new `Sheet`.
- **3.3 Mobile bottom nav:**
  - Four primary destinations per role plus **More**, which opens the `Sheet` with every remaining route.
  - Patient: Home, Find Doctors, Appointments, Records. Doctor: Dashboard, Village Schedule, Appointments, Patient
    Records. Admin: Overview, Doctor Verification, Appointments, Reports.
  - Respect the safe-area inset.
- **3.4 Page transitions:**
  - A subtle fade or slide-up on route content (CSS only, reduced-motion safe).
  - Make the `Suspense` fallback in `App.jsx` a skeleton of the shell instead of plain text.
  - Keep `role="status"`.
- **3.5 Admin shell:** remove the duplicated pill nav in `AdminShell`, or replace it with breadcrumbs. The sidebar already
  carries these links. Every link target must stay reachable from the sidebar or the More sheet.

### Phase 4: pages
For each page, apply the routine in Section 4. Acceptance criteria are listed; meet all of them.

- **4.1 Landing (`LandingPage.jsx`).** Break the repeated "eyebrow + three cards" recipe.
  - **Hero:** a Fraunces headline and the existing photo, cropped with care. Add a small "posted notice" card overlapping
    the photo showing a sample village visit (clearly an illustration of the UI: generic village, date and time, no real
    doctor name).
  - **Problem section:** an editorial layout, for example one large statement with a route-line SVG that shows "20–30 km"
    as text from the existing copy, instead of three identical cards.
  - **How it works:** a horizontal timeline with connected steps and tear-off calendar motifs, rather than numbered boxes.
  - **Features:** a bento grid with mixed sizes. Two large tiles show real UI fragments rebuilt in JSX (a village schedule
    card, a prescription card); four small tiles are text-only.
  - **AI section:** keep the advisory disclaimer verbatim. Show the emergency rule ("call 108") prominently.
  - **Doctor CTA:** a strip in earth orange.
  - **Footer:** links to Login and Register, the language selector, and the disclaimer.
  - Rewrite copy in plain, human sentences, translated into hi and mr.
  - The header fits in one row at 360px.
- **4.2 Login.**
  - A refined split layout. On mobile, show a short brand band instead of hiding everything.
  - Inputs use the new `Field`, with a password visibility toggle (a purely visual `type` switch with an accessible label).
  - Replace the native `details` "Forgot password?" with an accessible disclosure button that keeps the same text and
    message.
  - The submit button uses `loading`.
  - Keep the `navigate` and redirect logic untouched.
- **4.3 Register.**
  - A new stepper: numbered circles joined by a line, current and completed states, and `aria-current="step"`.
  - Fix the key bug from 2.3.1. Labels must never jam into the number at 360px.
  - Role choice becomes large radio cards (native radio inputs inside labels).
  - Location selection shows a live "Your village" preview card.
  - The review step becomes a formatted summary list with human labels instead of camelCase keys. Use a display-only label
    map; the payload is unchanged.
  - Keep `registrationErrors` and the submit flow untouched.
- **4.4 Patient dashboard.**
  - One greeting.
  - A **"Next for you" hero card:** the next booked appointment with doctor, village, date and relative time via `dayjs`
    ("in 2 days"), plus quick actions to view or reschedule using existing routes. If nothing is booked, show the next
    village visit with a Book action.
  - A **14-day strip of village visits** (dates with dots where visits exist, built from data already fetched).
  - Number-first stat cards with links.
  - Recent records as a compact list.
  - Same fetches, same data.
- **4.5 Doctor dashboard.**
  - **"Today" timeline:** appointments ordered by time, a "now" marker, a status per row, and the *Start visit* action
    (existing handler).
  - **Next patient card.**
  - The **Complete Visit** panel becomes a focused two-column workspace on desktop: form on the left, AI assistants and
    the pre-visit summary in a right rail with collapsible sections.
  - Keep every prop, handler and the feature-flag conditions for `PreVisitSummary` and `AllergyWarnings`.
  - Inputs use `Field`, with the same names, values and `required` flags.
  - The save button uses `loading`.
- **4.6 Appointments and AppointmentForm.**
  - Slot picker becomes a grid of time chips grouped by date. Selected, booked and past slots are visually distinct and
    announced to screen readers.
  - Appointment cards get a clear status, date block and actions.
  - Booking, rescheduling and cancelling call exactly the same functions.
- **4.7 Doctors list and details.**
  - A sticky filter bar with specialization chips. Use `useSpecializations`, unchanged.
  - Doctor cards: avatar, specialization, fee, verified status and the next visit if already loaded.
  - The details page gets a schedule section grouped by village and date.
- **4.8 Village visits (patient and doctor modes).**
  - A week strip and list grouped by day, with "today" and "next" markers in turmeric.
  - The doctor-mode publishing form uses `Field` with the same validation.
- **4.9 Medical records.**
  - A timeline grouped by month, with `RecordCard` redesigned as a dated entry: date block, diagnosis headline,
    treatment, notes, and attached prescriptions as sub-items.
  - Keep `RecordCard` and `PrescriptionCard` props, the print function, `AiExplain` placement and the flag-off disabled
    `Explain simply` button.
  - The keyword input stays the first `textbox`. Keep the debounce.
- **4.10 Prescriptions:** a medicine-first layout: medicine names prominent, dosage in a readable schedule style, print
  action. Same contract as 4.9.
- **4.11 Notifications:**
  - Group by day (Today, Yesterday, Earlier), with unread dots and hover or focus actions.
  - Keep the existing mark-read calls and `notificationDestination` logic.
  - Dispatch the same `arogya:notifications` event if the code does today.
- **4.12 Receipts:** clean invoice cards with amount, status badge and date, printable.
- **4.13 AI assistant page and `AiSymptomAssistant`.**
  - A conversational, step-by-step layout: describe → (optional) record voice → review → result.
  - Urgency is shown as a coloured level meter with words. The emergency banner stays `role="alert"` with the `tel:108`
    link.
  - Doctors list as compact cards.
  - Keep every pinned string from Section 2.4. Keep the symptoms field the only `textbox` in the component.
  - Do not change when `analyzeSymptoms` or `transcribeVoice` are called.
- **4.14 Profile and AccountSettings:**
  - A two-column settings layout (Profile, Language, Password) using `Field`.
  - Human labels replace camelCase. Use a display map, not a change to `key` values.
  - The allergies field appears only when `features.allergyCheck` is on (keep that condition).
- **4.15 Admin overview and reports.**
  - A KPI row (number-first `StatCard` with links via the existing `summaryPath`).
  - `TrendChart` restyled with tokens (keep its pinned structure).
  - Specialization and village summaries become small bar lists.
  - Recent activity panels show proper rows and empty states.
  - Keep `AdminInsights` gating and its pinned classes and text.
- **4.16 Admin list and detail.** Build a reusable presentational `DataTable`:
  - sticky header;
  - human column labels: extend `label()` with a display map and keep the exported function's existing outputs for keys
    tests or other code use;
  - formatting for dates (`formatDate`), currency (`formatCurrency`) and statuses (`Badge`);
  - an em dash "—" with a visually hidden "Not provided" for empty cells;
  - row hover and focus;
  - horizontal scroll with a fixed first column on mobile;
  - a better pagination component.

  The filters panel gets clear labels, active-filter chips with remove buttons, and Clear all. The URL search-param
  behaviour stays identical. The detail page gets sectioned key-value layouts and a clear action bar for
  verify/reject/suspend using the existing `ConfirmActionModal`.
- **4.17 NotFound** gets an SVG motif, a clear message and a link to the right home for the current role. Add a styled
  error state in any `ProtectedRoute` loading or redirect that shows text today.
- **4.18 Voice screens (light touch):** confirm they look coherent with the new tokens through shared primitives only.
  Run their tests and the Playwright voice specs if the environment allows. Make no markup or text changes.

### Phase 5: interaction polish (only where it helps)
- Hover and press feedback on cards that are links. Focus-visible on all of them.
- Skeleton-to-content crossfade.
- Toasts for successful saves (profile saved, visit completed, appointment booked) **in addition to** existing inline
  messages.
- Keyboard: `/` focuses the search box on Doctors, Records and admin lists, ignored while typing in a field. Escape closes
  sheets and dialogs.
- Smooth in-page anchor scrolling on the landing page (CSS, reduced-motion safe).
- Optional: remember sidebar group collapse state in `localStorage` under a new `arogya-ui-*` key. Never touch the auth
  keys `shr-token` or `shr-user`, or `arogya-language`.

---

## 7. Verification (all must pass before you finish)

### 7.1 Automated
- `npm test`: at least the baseline pass count, 0 failures.
- `npm run test:ui`: at least the baseline count, 0 failures. Add tests for:
  - every new primitive (Button loading, Toast, Tabs keyboard, Sheet focus return, Field aria wiring, DataTable
    formatting and empty cells, Stepper `aria-current`);
  - the Register key fix (no duplicate-key warning: spy on `console.error`);
  - the mobile "More" sheet listing every route of the role.
- `npm run build` succeeds, and the bundle grows by 15% or less over baseline (report the numbers).

### 7.2 Visual and accessibility
- After screenshots for every route and role at 1440×900 and 390×844, plus 360px for Landing, Login, Register and the
  patient dashboard, in English and Hindi. Put them side by side with the "before" set and review them yourself.
- No horizontal overflow at 360px. No clipped Devanagari. Text contrast at least 4.5:1 for body text and 3:1 for large
  text and UI.
- A keyboard-only pass through: login, register, booking, completing a visit, the admin verify dialog and the mobile
  More sheet.
- Zero React warnings and zero errors in the browser console on every route.

### 7.3 Behaviour and connections (the API contract)
Repeat the Phase 0 request log for these flows and compare. **The sets of `METHOD path` must match exactly.**
1. **Patient:** register → login → dashboard → find doctors → book slot → appointments → records → prescriptions →
   notifications → AI assistant (one analysis) → profile save → logout.
2. **Doctor:** login → dashboard → publish village slot → start and complete visit with prescription → records →
   logout.
3. **Admin:** login → overview → reports → doctors list with a filter → doctor detail → verify (or open the dialog and
   cancel) → appointments list paging → CSV export → logout.
4. **Language switch** (en → hi → mr) on the dashboard and Landing.

If a set differs, find out why and fix your code; never adjust the contract. Also confirm the feature-flag-off state:
with all `FEATURE_*` off, no opt-in UI appears.

---

## 8. Things you must not do
- Do not push, open pull requests, or commit to `main`.
- Do not edit the backend, the AI service, deployment files or env files.
- Do not change API modules, request payloads, routes, auth storage, validation rules or feature-flag conditions.
- Do not delete or rename i18n keys, pinned strings, exported components or module paths that tests use.
- Do not add npm dependencies, upgrade frameworks, or switch styling systems (no CSS-in-JS, no Tailwind v4).
- Do not invent statistics, testimonials, logos or reviews. Do not add generated photos.
- Do not translate or restyle clinical text entered by users beyond typography.
- Do not restructure voice and calling screens.
- Do not weaken tests to make them pass.

---

## 9. Final report (write it in your last message; do not push)
1. **Summary:** what changed visually, in a few sentences, with the design concept.
2. **Task table:** id, status (done / partial / skipped), commit hash(es), tests added.
3. **Before/after:** the path to the screenshot folder, and the three most improved screens with one sentence each.
4. **Bugs fixed:** every bug from 2.3, plus any you found, each with its test.
5. **Numbers:**
   - test counts before and after (node and Vitest);
   - bundle size before and after (total JS and the largest chunk);
   - the API contract comparison result per flow (identical / differences explained and fixed).
6. **Accessibility:** contrast checks done, keyboard flows verified, and known gaps.
7. **Skipped or partial items** and why: especially anything blocked by rule 3 or by pinned tests.
8. **Follow-ups** you recommend but did not do. For example: self-hosting fonts for offline clinics, a service worker,
   dark mode, or moving the token from `localStorage` to an HttpOnly cookie (the backend change from README "Security").
9. A confirmation line: "Branch `feature/frontend-redesign`, N local commits, nothing pushed."
