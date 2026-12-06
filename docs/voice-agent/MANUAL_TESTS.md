# Manual keypad test checklist

Use synthetic records. Steps 15 and 16 are complete (2026-12-06): the live
smoke test passed on a real phone (see SELF_SERVICE_CHECKLIST.md). Calling control
stays off between tests; every further live call needs explicit authorization.
Each new call displays a fresh code in the portal; old codes are invalid.

## Functional tests

Run these in the guarded mock demo first. Only the initial smoke test is intended
for one future authorized real call; separate live cases need separate permission
and available trial quota. Calling hours are 09:00–18:00 Asia/Kolkata.

| Test | Manual action | Expected result |
| --- | --- | --- |
| Disabled calling | Open Communications while calling is off | Clear unavailable state; no call request is dispatched |
| Consent | In mock mode withdraw consent, then request a call | Request blocked; restore consent before other cases |
| Fresh verification | Click Call Me; enter the newly displayed six-digit code | Menu unlocks; no medical details before verification |
| Wrong code | In a separate mock call enter three wrong codes | Call ends; no protected information |
| History | Press 1, then select an offered visit | Only this synthetic patient's saved visit is read |
| Village visits | From main menu press 3 | Upcoming village visits, or clear no-visits message |
| Appointments | From main menu press 4 | Own upcoming bookings, or clear empty state |
| Booking | Press 2, choose an offered slot; confirm only after hearing details | One appointment saved for the exact chosen slot |
| Duplicate input | Repeat booking confirmation in mock mode | No duplicate appointment |
| Navigation | Use 0 from a submenu; 8 from main menu | Main menu returns; main menu repeats |
| Callback | In separate mock call press 5 | One callback request recorded; call ends |
| Hangup | Press 9 at main menu | Call ends; consent remains enabled |
| Patient isolation | Sign in as a different synthetic patient | Cannot read or control the first patient's call |

First real smoke test: answer, enter fresh portal code, select 3, return to main
menu with 0 if offered, then 9 to end. Record audio clarity, keypad response,
terminal call status and duration. Do not book during this smoke test. Afterwards
disable calling and confirm no retry was queued.
