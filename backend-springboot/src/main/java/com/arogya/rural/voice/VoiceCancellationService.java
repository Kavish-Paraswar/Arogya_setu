package com.arogya.rural.voice;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.data.domain.PageRequest;
import java.time.Clock;
import java.util.*;

@Service @RequiredArgsConstructor
public class VoiceCancellationService {
    private final CallAttemptRepository attempts;
    private final CallJobRepository jobs;
    private final VoiceControlRepository controls;
    private final VoiceDispatchService dispatch;
    private final VoiceSettings settings;
    private final MockVoiceCallProvider mock;
    private final TwilioVoiceCallProvider twilio;
    private final PlatformTransactionManager transactions;
    private final Clock clock;
    private record Cancellation(Long id,String sid,String mode) {}
    // Independent of dispatch: persisted deadlines survive application restarts.
    @org.springframework.scheduling.annotation.Scheduled(fixedDelayString="${voice.cancellation-poll-milliseconds:1000}", initialDelayString="${voice.initial-delay-milliseconds:30000}")
    public void enforceTrialDeadline() {
        if(settings.isTrialMinimalRequest()) cancelIneligibleCalls();
    }
    public void cancelIneligibleCalls() {
        List<Cancellation> pending=new TransactionTemplate(transactions).execute(tx -> {
            var control=controls.lockControl().orElse(null);
            if(control==null) return List.of();
            List<Cancellation> result=new ArrayList<>();
            for(var a:attempts.findAll((r,q,b)->b.and(b.isNull(r.get("endedAt")),b.isNotNull(r.get("providerCallSid"))),PageRequest.of(0,50))) {
                var j=jobs.findById(a.getJobId()).orElseThrow();
                // Successful business responses are allowed to finish their closing prompt.
                boolean cancel="CANCELLED".equals(j.getState()) || !control.isEnabled() || !settings.isCallingEnabled()
                        || dispatch.invalidReason(j)!=null || durationExceeded(a,clock.instant(),settings.getMaxDurationSeconds());
                if(cancel) result.add(new Cancellation(a.getId(),a.getProviderCallSid(),a.getExecutionMode()));
            }
            return result;
        });
        if(pending==null) return;
        for(var c:pending) try {
            ("mock".equals(c.mode())?mock:twilio).cancelCall(c.sid());
            new TransactionTemplate(transactions).executeWithoutResult(tx -> {
                controls.lockControl(); var a=attempts.findById(c.id()).orElseThrow();
                if(a.getEndedAt()==null) {a.setEndedAt(clock.instant());a.setTransportStatus("CANCELLED");}
                var j=jobs.findById(a.getJobId()).orElseThrow();
                if(VoiceWorkflow.ACTIVE.contains(j.getState())) {j.setState("CANCELLED");j.setCancellationReason("CALL_NO_LONGER_ELIGIBLE");}
            });
        } catch(RuntimeException ignored) { /* Retry cancellation next poll without logging sensitive provider data. */ }
    }
    static boolean durationExceeded(CallAttempt attempt, java.time.Instant now, int seconds) {
        return attempt.getStartedAt()!=null && !now.isBefore(attempt.getStartedAt().plusSeconds(seconds));
    }
}
