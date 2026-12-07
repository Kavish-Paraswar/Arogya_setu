package com.arogya.rural.voice;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.util.Map;
import java.util.Set;

/**
 * Opt-in substitute for request signatures, for trial accounts whose webhooks arrive
 * without X-Twilio-Signature. A request is accepted only when its unguessable per-call
 * correlation, the provider call ID saved at creation, and an authenticated REST lookup
 * of that call on our own account (live, our number to the attempt's recipient) all agree.
 * Never enabled outside the isolated trial launcher.
 */
@Component @RequiredArgsConstructor
public class UnsignedTrialWebhookVerifier {
    static final Set<String> LIVE=Set.of("queued","ringing","in-progress");
    private final VoiceSettings settings;
    private final CallAttemptRepository attempts;
    private final TwilioVoiceCallProvider provider;

    public boolean enabled() {
        return settings.isTrialUnsignedWebhooks() && settings.isTrialMinimalRequest();
    }

    public String verify(Map<String,String> form) {
        if (!enabled()) return "UNSIGNED_NOT_ALLOWED";
        String sid=form.get("CallSid"), correlation=form.get("correlation");
        if (sid==null || !sid.matches("CA[0-9a-fA-F]{32}") || correlation==null) return "UNSIGNED_MALFORMED";
        if (!provider.getAccountSid().equals(form.get("AccountSid"))) return "ACCOUNT_MISMATCH";
        var attempt=attempts.findByCorrelation(correlation).orElse(null);
        if (attempt==null || attempt.getEndedAt()!=null || !sid.equals(attempt.getProviderCallSid())) return "UNSIGNED_UNKNOWN_CALL";
        try {
            var call=provider.fetchCall(sid);
            if (!LIVE.contains(call.status())) return "UNSIGNED_CALL_NOT_LIVE";
            if (!attempt.getPhone().equals(call.to()) || !provider.getFromNumber().equals(call.from())) return "UNSIGNED_PARTY_MISMATCH";
        } catch (RuntimeException e) {
            return "UNSIGNED_LOOKUP_FAILED";
        }
        return null;
    }
}
