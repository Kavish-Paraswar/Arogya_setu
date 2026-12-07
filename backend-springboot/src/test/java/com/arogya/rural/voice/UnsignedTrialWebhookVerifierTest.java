package com.arogya.rural.voice;

import org.junit.jupiter.api.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class UnsignedTrialWebhookVerifierTest {
    private final String account="AC"+"a".repeat(32), sid="CA"+"b".repeat(32), from="+14155552671", to="+919999999999";
    private VoiceSettings settings; private CallAttemptRepository attempts; private TwilioVoiceCallProvider provider;
    private UnsignedTrialWebhookVerifier verifier; private CallAttempt attempt;
    @BeforeEach void setup() {
        settings=new VoiceSettings(); settings.setTrialMinimalRequest(true); settings.setTrialUnsignedWebhooks(true);
        attempts=mock(CallAttemptRepository.class); provider=mock(TwilioVoiceCallProvider.class);
        when(provider.getAccountSid()).thenReturn(account); when(provider.getFromNumber()).thenReturn(from);
        attempt=new CallAttempt(); attempt.setProviderCallSid(sid); attempt.setPhone(to);
        when(attempts.findByCorrelation("corr")).thenReturn(Optional.of(attempt));
        when(provider.fetchCall(sid)).thenReturn(new TwilioVoiceCallProvider.CallInfo("in-progress",to,from,null));
        verifier=new UnsignedTrialWebhookVerifier(settings,attempts,provider);
    }
    private Map<String,String> form() { return new HashMap<>(Map.of("AccountSid",account,"CallSid",sid,"correlation","corr")); }
    @Test void acceptsLiveCallConfirmedByProvider() { assertThat(verifier.verify(form())).isNull(); }
    @Test void disabledByDefault() {
        var defaults=new UnsignedTrialWebhookVerifier(new VoiceSettings(),attempts,provider);
        assertThat(defaults.enabled()).isFalse(); assertThat(defaults.verify(form())).isEqualTo("UNSIGNED_NOT_ALLOWED");
        verifyNoInteractions(attempts);
    }
    @Test void requiresTrialMinimalMode() { settings.setTrialMinimalRequest(false); assertThat(verifier.verify(form())).isEqualTo("UNSIGNED_NOT_ALLOWED"); }
    @Test void rejectsWrongAccount() { var f=form(); f.put("AccountSid","AC"+"c".repeat(32)); assertThat(verifier.verify(f)).isEqualTo("ACCOUNT_MISMATCH"); }
    @Test void rejectsUnknownCorrelation() { var f=form(); f.put("correlation","guess"); assertThat(verifier.verify(f)).isEqualTo("UNSIGNED_UNKNOWN_CALL"); }
    @Test void rejectsSidNotSavedForAttempt() { var f=form(); f.put("CallSid","CA"+"d".repeat(32)); assertThat(verifier.verify(f)).isEqualTo("UNSIGNED_UNKNOWN_CALL"); }
    @Test void rejectsBeforeSidSaved() { attempt.setProviderCallSid(null); assertThat(verifier.verify(form())).isEqualTo("UNSIGNED_UNKNOWN_CALL"); }
    @Test void rejectsEndedAttempt() { attempt.setEndedAt(java.time.Instant.now()); assertThat(verifier.verify(form())).isEqualTo("UNSIGNED_UNKNOWN_CALL"); }
    @Test void rejectsCompletedProviderCall() {
        when(provider.fetchCall(sid)).thenReturn(new TwilioVoiceCallProvider.CallInfo("completed",to,from,null));
        assertThat(verifier.verify(form())).isEqualTo("UNSIGNED_CALL_NOT_LIVE");
    }
    @Test void rejectsDifferentRecipient() {
        when(provider.fetchCall(sid)).thenReturn(new TwilioVoiceCallProvider.CallInfo("in-progress","+918888888888",from,null));
        assertThat(verifier.verify(form())).isEqualTo("UNSIGNED_PARTY_MISMATCH");
    }
    @Test void rejectsWhenLookupFails() {
        when(provider.fetchCall(sid)).thenThrow(new RuntimeException("network"));
        assertThat(verifier.verify(form())).isEqualTo("UNSIGNED_LOOKUP_FAILED");
    }
    @Test void rejectsMalformedSid() { var f=form(); f.put("CallSid","nope"); assertThat(verifier.verify(f)).isEqualTo("UNSIGNED_MALFORMED"); }
}
