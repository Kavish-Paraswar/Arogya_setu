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
