# Step 16: one bounded trial call

**Status: COMPLETE (2026-12-06).** Job 31 passed the smoke test below on a real
phone. Two trial-specific fixes were needed: unsigned trial webhooks are verified by
REST lookup (`voice.trial-unsigned-webhooks`, trial launcher only), and Gather
actions use absolute URLs. The 180-second application hangup remains unexercised
live. Details: [SELF_SERVICE_CHECKLIST.md](SELF_SERVICE_CHECKLIST.md).

## Capturing a provider rejection

The isolated launcher enables `voice.provider-diagnostics-enabled`. Normal
deployments default this setting to false. After a restart with the updated
code, a failed submission emits one `Voice provider diagnostic` log line with
attempt ID, HTTP/SDK code and a bounded redacted SDK message. It does not log
raw HTTP bodies, authentication headers, exception stacks or details maps.
Known credentials/contact values are removed before output, along with URL,
SID, token and phone-number patterns. Treat runtime logs as private nonetheless.

Inspect only the diagnostic line in the backend log used for that test:

```powershell
Select-String -Path .local-runtime/<test-backend-log>.log -Pattern 'Voice provider diagnostic'
```

The old HTTP 400 message cannot be recovered from the stored numeric code.
Capturing a new rejection requires a separately authorized attempt. If the SDK
message contains no useful explanation, the next diagnostic change must capture
selected redacted response fields at the HTTP layer; do not enable wire logging.

Preparation does not authorize dialing. Keep the private env file's
VOICE_CALLING_ENABLED=false and the database calling control off until explicit
authorization for the recipient already confirmed in Step 15.

## Prepared configuration

The isolated launcher now sets `voice.trial-minimal-request=true`. Calls use
exactly To, From and the call-specific Url, matching the supplied Console
example. Record, TimeLimit, StatusCallback and StatusCallbackEvent are omitted.
Normal deployments default to the original request with provider TimeLimit.

In trial-minimal mode, a separate one-second scheduler checks persisted start
times and requests hangup at 180 seconds from dispatch (including ringing).
Failed hangup requests are retried by the scheduler. Call status is polled by
the existing worker (normally every 30 seconds) instead of depending on callbacks.
Signed requests are still validated; unsigned trial requests require the REST-lookup verifier.

This is a best-effort application deadline, not a hard carrier-side cutoff:
backend downtime, slow requests or provider update restrictions can extend the
call. Do not describe it as a guaranteed three-minute maximum. The recipient
should hang up manually if the call continues beyond that point. Validate trial
call creation, status reads, hangup updates and signed callbacks on the next
separately authorized smoke test; local tests cannot prove trial API eligibility.

- Synthetic database only, loopback port 13307, backend 5003.
- Exact recipient restriction via `voice.test-recipient`.
- Only PATIENT_SELF_SERVICE jobs may dispatch with this restriction enabled.
- Default one reservation per UTC day and one patient attempt per UTC day;
  explicitly authorized additional tests preserve usage and raise only that day's
  launch allowance. One concurrent call, target 180-second duration, no automatic retry.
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
