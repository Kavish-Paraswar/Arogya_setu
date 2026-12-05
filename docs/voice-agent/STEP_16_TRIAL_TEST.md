# Step 16: one bounded trial call

Preparation does not authorize dialing. Keep the private env file's
VOICE_CALLING_ENABLED=false and the database calling control off until explicit
authorization for the recipient already confirmed in Step 15.

## Prepared configuration

- Synthetic database only, loopback port 13307, backend 5003.
- Exact recipient restriction via `voice.test-recipient`.
- Only PATIENT_SELF_SERVICE jobs may dispatch with this restriction enabled.
- One reservation per UTC day, one patient attempt per UTC day, one concurrent
  call, maximum 180 seconds, and no automatic retry for the requested call.
- English; saved recipient window 09:00–18:00 Asia/Kolkata.
- Signed webhook validation remains enabled. No trial/account upgrade.

## Execution after authorization

1. Recheck the tunnel and recipient consent. Resolve existing active/ambiguous
   synthetic jobs; do not reset usage counters to bypass the one-call budget.
2. Stop only the task-owned connection backend on 5003, then launch:

   ```powershell
   powershell -NoProfile -ExecutionPolicy Bypass -File scripts/start-twilio-connection.ps1 -PrepareLiveTest -TestRecipient <confirmed-E164-number>
   ```

   Startup refuses an unexpected database, occupied port, enabled database
   control or active job. The switch enables the application setting; the
   database control still prevents dispatch. Do not use the mock demo profile.
3. Connect the local portal to backend 5003. As the test administrator enable
   the database calling control; as the synthetic patient request exactly one
   call using Call Me. The portal displays the one-use code. Do not refresh it.
4. Enter the portal code when prompted. For the first smoke test choose 3 for
   village visits, then 9 to end when the main menu is offered. Avoid booking
   during this first connectivity test. All records are synthetic.
5. Observe the job/attempt and Twilio result. A rejected or ambiguous submission
   is a diagnostic result, not permission to retry. Record only redacted error
   codes/statuses; never copy provider credentials or full payloads to logs/chat.
6. After termination or failure, disable the database control and restore the
   connection-only launcher. Verify callingEnabled=false. If interrupted, turn
   the control off immediately and reconcile any provider call before retrying.

Trial sender eligibility, Indian destination eligibility, custom-URL acceptance,
provider-generated signatures, telephone audio and DTMF remain unverified until
this test runs. The Voice Settings screenshot shows an upgrade-gated settings
page, not evidence that this specific destination is prohibited.
