package com.arogya.rural.voice;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component @RequiredArgsConstructor
public class VoiceWorker {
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
            if (!provider.supportsLanguage(d.language())) { dispatch.unsupported(d); return; }
            if (!dispatch.recheck(d)) return;
            try {
                String sid=provider.createCall(new VoiceCallProvider.Request(d.phone(),d.correlation(),d.language(),settings.getMaxDurationSeconds()));
                if (!dispatch.dispatched(d,sid)) provider.cancelCall(sid);
            } catch (RuntimeException ignored) {
                // Do not log provider exceptions: they may contain phone numbers or request data.
                dispatch.unknown(d);
            }
        });
    }
}
