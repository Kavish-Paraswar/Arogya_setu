package com.arogya.rural.voice;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component @RequiredArgsConstructor
public class VoiceWorker {
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger(VoiceWorker.class);
    private final VoiceDispatchService dispatch;
    private final VoiceSettings settings;
    private final MockVoiceCallProvider mock;
    private final TwilioVoiceCallProvider twilio;
    private final VoiceCancellationService cancellations;
    private final VoiceReconciliationService reconciliation;
    @Scheduled(fixedDelayString="${voice.poll-milliseconds:30000}", initialDelayString="${voice.initial-delay-milliseconds:30000}")
    public void tick() {
        cancellations.cancelIneligibleCalls();
        reconciliation.reconcile();
        if (!settings.isCallingEnabled() || ("twilio".equals(settings.getProvider()) && !twilio.configured())) return;
        dispatch.claim().ifPresent(d -> {
            VoiceCallProvider provider="mock".equals(d.mode()) ? mock : twilio;
            // Self-service calls speak via text-to-speech; other purposes need approved audio.
            boolean spoken=dispatch.isSelfService(d) && SelfServicePhrases.supports(d.language());
            if (!spoken && !provider.supportsLanguage(d.language())) { dispatch.unsupported(d); return; }
            if (!dispatch.recheck(d)) return;
            try {
                String sid=provider.createCall(new VoiceCallProvider.Request(d.phone(),d.correlation(),d.language(),settings.getMaxDurationSeconds()));
                if (!dispatch.dispatched(d,sid)) provider.cancelCall(sid);
            } catch (RuntimeException error) {
                // Do not log provider exceptions: they may contain phone numbers or request data.
                dispatch.unknown(d, safeErrorCode(error));
                if (settings.isProviderDiagnosticsEnabled()) {
                    String basic=java.util.Base64.getEncoder().encodeToString((twilio.getAccountSid()+":"+twilio.getAuthToken()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    LOG.warn("Voice provider diagnostic attempt={} code={} message={}", d.attemptId(), safeErrorCode(error),
                        VoiceProviderDiagnostic.message(error, twilio.getAuthToken(), twilio.getAccountSid(),
                            twilio.getFromNumber(), d.phone(), d.correlation(), twilio.getPublicBaseUrl(), basic));
                }
            }
        });
    }
    static String safeErrorCode(RuntimeException error) {
        if (error instanceof com.twilio.exception.ApiException api)
            return "TWILIO_HTTP_"+api.getStatusCode()+"_CODE_"+api.getCode();
        return "PROVIDER_TRANSPORT_OR_INTERNAL_ERROR";
    }
}
