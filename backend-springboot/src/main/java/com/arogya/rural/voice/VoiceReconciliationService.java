package com.arogya.rural.voice;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.*;
import java.util.*;

@Service @RequiredArgsConstructor
public class VoiceReconciliationService {
    private final CallAttemptRepository attempts;
    private final CallJobRepository jobs;
    private final VoiceControlRepository controls;
    private final VoiceInteractionService interaction;
    private final TwilioVoiceCallProvider twilio;
    private final VoiceSettings settings;
    private final PlatformTransactionManager transactions;
    private final Clock clock;
    public void reconcile() {
        Instant cutoff=clock.instant().minusSeconds(settings.isTrialMinimalRequest()?5:settings.getMaxDurationSeconds()+120);
        var candidates=attempts.findAll((r,q,b)->b.and(b.isNull(r.get("endedAt")),b.lessThan(r.get("startedAt"),cutoff)),PageRequest.of(0,25));
        for(var a:candidates) {
            if(a.getProviderCallSid()==null) continue; // Unknown creation cannot be retried safely.
            try {
                if("twilio".equals(a.getExecutionMode()) && twilio.configured()) {
                    var info=twilio.fetchCall(a.getProviderCallSid());
                    // Duration lets the dashboard report call length without status callbacks.
                    interaction.status(a.getCorrelation(),a.getProviderCallSid(),info.status(),info.durationSeconds());
                } else if("mock".equals(a.getExecutionMode())) new TransactionTemplate(transactions).executeWithoutResult(tx->{
                    controls.lockControl();var current=attempts.findById(a.getId()).orElseThrow();
                    if(current.getEndedAt()==null) {
                        current.setEndedAt(clock.instant());current.setTransportStatus("COMPLETED");
                        var job=jobs.findById(current.getJobId()).orElseThrow();
                        if(VoiceWorkflow.ACTIVE.contains(job.getState())) {job.setState("EXHAUSTED");job.setCancellationReason("SIMULATION_TIMED_OUT");}
                    }
                });
            } catch(RuntimeException ignored) { /* Keep uncertainty visible; never redial on reconciliation failure. */ }
        }
    }
}
