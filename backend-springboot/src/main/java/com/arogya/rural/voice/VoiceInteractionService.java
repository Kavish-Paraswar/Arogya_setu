package com.arogya.rural.voice;

import com.arogya.rural.exception.BadRequestException;
import com.arogya.rural.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import java.time.*;
import java.util.*;

@Service @RequiredArgsConstructor @Transactional
public class VoiceInteractionService {
    private final VoiceControlRepository controls;
    private final CallAttemptRepository attempts;
    private final CallJobRepository jobs;
    private final VoiceCallbackRepository callbacks;
    private final NumberSuppressionRepository suppressions;
    private final VoicePreferenceRepository preferences;
    private final FollowUpTaskRepository followups;
    private final VoiceDispatchService dispatch;
    private final VoicePreferenceService audit;
    private final VoiceAccess access;
    private final VoiceSettings settings;
    private final Clock clock;
    private final VoicePrompts prompts;
    private final VoiceTurnRepository turns;
    private final VoiceConversationService conversations;
    private final VoiceRelayProfiles relayProfiles;
    private final SelfServiceCallService selfService;
    private final TwilioVoiceCallProvider twilio;
    private static final Set<String> TERMINAL = Set.of("COMPLETED","BUSY","NO_ANSWER","FAILED","CANCELLED");

    public CallAttempt correlate(String correlation, String sid) {
        controls.lockControl();
        var a=attempts.findByCorrelation(correlation).orElseThrow(() -> new AccessDeniedException("Unknown call"));
        if (!"twilio".equals(a.getExecutionMode()) || sid==null || !sid.matches("CA[0-9a-fA-F]{32}")) throw new AccessDeniedException("Invalid provider call");
        if (a.getProviderCallSid()!=null && !a.getProviderCallSid().equals(sid)) throw new AccessDeniedException("Call mismatch");
        a.setProviderCallSid(sid); return a;
    }
    public String voice(String correlation,String sid,Integer submittedStep,String input) {
        var a=correlate(correlation,sid); var j=jobs.findById(a.getJobId()).orElseThrow();
        // Self-service does not persist rendered medical content in the reminder XML cache.
        if(SelfServiceCallService.PURPOSE.equals(j.getPurpose())) return selfService.handle(a,j,submittedStep,input);
        var c=controls.findById(1L).orElse(null);
        int step=submittedStep==null?-1:submittedStep;
        var cached=turns.findByAttemptIdAndStepNumber(a.getId(),step);
        if(cached.isPresent() && !"CANCELLED".equals(j.getState()) && settings.isCallingEnabled() && c!=null && c.isEnabled()
                && a.getEndedAt()==null && dispatch.invalidReason(j)==null && contactMatches(a)) return cached.get().getResponseXml();
        String response=process(a,j,c,submittedStep,input);
        if(cached.isEmpty()) {var turn=new VoiceTurn();turn.setAttemptId(a.getId());turn.setStepNumber(step);
            // Never persist a one-use relay credential in the response cache.
            turn.setResponseXml(response.contains("<ConversationRelay")?prompts.close(a.getLanguage(),"end"):response);turns.save(turn);}
        return response;
    }
    private String process(CallAttempt a,CallJob j,VoiceControl c,Integer submittedStep,String input) {
        if (!settings.isCallingEnabled() || c==null || !c.isEnabled() || !VoiceWorkflow.ACTIVE.contains(j.getState())
                || a.getEndedAt()!=null || dispatch.invalidReason(j)!=null || !contactMatches(a)) return prompts.close(a.getLanguage(),"end");
        if (submittedStep!=null) {
            if (submittedStep!=a.getInteractionStep()) return render(a,j); // stale/replayed input never mutates
            String digit=normalizeInput(input);
            a.setInteractionStep(a.getInteractionStep()+1);
            if ("9".equals(digit) || "0".equals(digit)) {
                outcome(a,j,"9".equals(digit)?"OPTED_OUT":"WRONG_PERSON");
                return prompts.close(a.getLanguage(),"stop");
            }
            if (!a.isRecipientAcknowledged()) {
                if ("1".equals(digit)) {
                    a.setRecipientAcknowledged(true);
                    if("conversational".equals(settings.getInteractionMode()) && relayProfiles.supports(a.getLanguage())) {
                        var issued=conversations.issue(a);
                        return "<Response><Connect><ConversationRelay url=\""+escape(settings.getRelayUrl())+"\""+relayProfiles.attributes(a.getLanguage())+" welcomeGreeting=\""+escape(relayProfiles.welcome(a.getLanguage()))+"\"><Parameter name=\"token\" value=\""+issued.token()+"\"/></ConversationRelay></Connect><Hangup/></Response>";
                    }
                }
                else a.setReprompts(a.getReprompts()+1);
            } else if (Set.of("1","2","3").contains(digit)) {
                String result="2".equals(digit)?"RESCHEDULE_REQUESTED":"3".equals(digit)?"CALLBACK_REQUESTED":
                        "APPOINTMENT_REMINDER".equals(j.getPurpose())?"ATTENDANCE_CONFIRMED":"FOLLOW_UP_ACKNOWLEDGED";
                outcome(a,j,result);
                return prompts.close(a.getLanguage(),result.endsWith("REQUESTED")?"requested":"ack");
            } else a.setReprompts(a.getReprompts()+1);
            if (a.getReprompts()>=3) {outcome(a,j,"AMBIGUOUS_RESPONSE");return prompts.close(a.getLanguage(),"failed");}
        }
        return render(a,j);
    }
    private boolean contactMatches(CallAttempt a) {
        var p=preferences.findById(a.getPatientId()).orElse(null);
        return p!=null && Objects.equals(p.getPhone(),a.getPhone());
    }
    private static String normalizeInput(String value) {
        String s=value==null?"":value.trim().toLowerCase(Locale.ROOT);
        return switch(s) { case "yes","confirm","one" -> "1"; case "reschedule","two" -> "2"; case "callback","three" -> "3";
            case "stop","opt out","nine" -> "9"; case "wrong person","zero" -> "0"; default -> s; };
    }
    private String render(CallAttempt a, CallJob j) {
        if (!"NO_RESPONSE".equals(a.getOutcome())) return prompts.close(a.getLanguage(),"ack");
        String key=!a.isRecipientAcknowledged()?"open":"APPOINTMENT_REMINDER".equals(j.getPurpose())?"appointment":"FOLLOW_UP_REMINDER".equals(j.getPurpose())?"followup":"leave";
        String input="en".equals(a.getLanguage())?"dtmf speech":"dtmf";
        return "<Response><Gather input=\""+input+"\" language=\"en-IN\" numDigits=\"1\" timeout=\"7\" speechTimeout=\"auto\" actionOnEmptyResult=\"true\" method=\"POST\" action=\""+twilio.getPublicBaseUrl().replace("&","&amp;")+"/api/webhooks/twilio/gather?correlation="+a.getCorrelation()+"&amp;step="+a.getInteractionStep()+"\">"+prompts.prompt(a.getLanguage(),key)+"</Gather></Response>";
    }
    public static String hangup(String text) { return "<Response><Say>"+escape(text)+"</Say><Hangup/></Response>"; }
    private static String escape(String s) { return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&apos;"); }

    public void agentOutcome(CallAttempt a,CallJob j,String result) {
        if(!Set.of("ATTENDANCE_CONFIRMED","CALLBACK_REQUESTED","OPTED_OUT").contains(result)) throw new BadRequestException("Unsupported agent outcome");
        if("OPTED_OUT".equals(result)) a.setOutcome("NO_RESPONSE"); // Opt-out always overrides an earlier acknowledgement.
        if(!"NO_RESPONSE".equals(a.getOutcome()) && !result.equals(a.getOutcome())) throw new BadRequestException("Call already has another outcome");
        outcome(a,j,result);
    }
    public void completeMockConversation(Long attemptId) {
        var a=attempts.findById(attemptId).orElseThrow();
        if(settings.simulationAllowed() && "mock".equals(a.getExecutionMode())) applyStatus(a,"COMPLETED",null);
    }
    private void outcome(CallAttempt a,CallJob j,String outcome) {
        if (!"NO_RESPONSE".equals(a.getOutcome())) return;
        a.setOutcome(outcome); j.setState("SUCCEEDED"); // Business response, not clinical completion.
        if (Set.of("OPTED_OUT","WRONG_PERSON").contains(outcome)) {
            preferences.findById(a.getPatientId()).ifPresent(p->{
                if("OPTED_OUT".equals(outcome)) {p.setConsent(false);p.setOptedOutAt(clock.instant());}
                else {p.setVerifiedAt(null);p.setVerificationMethod(null);}
                p.setUpdatedAt(clock.instant());
            });
            if (!suppressions.existsByPhone(a.getPhone())) {
                var s=new NumberSuppression(); s.setPhone(a.getPhone()); s.setReason(outcome); s.setCreatedAt(clock.instant()); suppressions.save(s);
            }
            for (var pending : jobs.findAll((r,q,b) -> b.and(b.equal(r.get("patientId"),a.getPatientId()),r.get("state").in(VoiceWorkflow.ACTIVE)))) {
                pending.setState("CANCELLED"); pending.setCancellationReason(outcome);
            }
        }
        if (Set.of("CALLBACK_REQUESTED","RESCHEDULE_REQUESTED").contains(outcome) && callbacks.findByAttemptId(a.getId()).isEmpty()) {
            var cb=new VoiceCallback(); cb.setAttemptId(a.getId()); cb.setPatientId(a.getPatientId()); cb.setDoctorId(j.getDoctorId()); cb.setReason(outcome); cb.setRequestedAt(clock.instant()); callbacks.save(cb);
        }
        if (j.getFollowUpTaskId()!=null) followups.findById(j.getFollowUpTaskId()).ifPresent(f -> {
            if (!Set.of("COMPLETED","CANCELLED").contains(f.getStatus()) && Set.of("FOLLOW_UP_ACKNOWLEDGED","CALLBACK_REQUESTED","RESCHEDULE_REQUESTED").contains(outcome))
                f.setStatus(outcome.endsWith("REQUESTED")?"CALLBACK_REQUESTED":"CONTACTED");
        });
        audit.log(a.getPatientId(),null,outcome,a.getId().toString());
    }
    public void status(String correlation,String sid,String status,Integer duration) {
        CallAttempt a=correlate(correlation,sid);
        applyStatus(a,status,duration);
    }
    private void applyStatus(CallAttempt a,String providerStatus,Integer duration) {
        String status=providerStatus==null?"UNKNOWN":providerStatus.toUpperCase(Locale.ROOT).replace('-','_');
        if ("IN_PROGRESS".equals(status)) status="ANSWERED";
        if (TERMINAL.contains(a.getTransportStatus())) return;
        List<String> order=List.of("CREATED","QUEUED","INITIATED","RINGING","ANSWERED");
        if (!TERMINAL.contains(status) && (order.indexOf(status)<0 || order.indexOf(status)<order.indexOf(a.getTransportStatus()))) return;
        a.setTransportStatus(status);
        if("ANSWERED".equals(status) && a.getAnsweredAt()==null) a.setAnsweredAt(clock.instant());
        var j=jobs.findById(a.getJobId()).orElseThrow();
        if (!TERMINAL.contains(status)) {
            if (Set.of("DISPATCHING","DISPATCH_UNKNOWN").contains(j.getState())) { j.setState("IN_PROGRESS"); j.setLeaseExpiresAt(clock.instant().plusSeconds(settings.getMaxDurationSeconds()+120)); }
            return;
        }
        a.setEndedAt(clock.instant()); if (duration!=null && duration>=0) a.setDurationSeconds(duration);
        // A late callback for a previous attempt cannot reschedule a newer attempt.
        if (a.getAttemptNumber()!=j.getAttemptCount() || !VoiceWorkflow.ACTIVE.contains(j.getState())) return;
        if (!"NO_RESPONSE".equals(a.getOutcome())) { j.setState("SUCCEEDED"); return; }
        Instant retry=clock.instant().plus(Duration.ofMinutes((long)settings.getRetryMinutes()*a.getAttemptNumber()));
        if (j.getAttemptCount()<j.getMaxAttempts() && retry.isBefore(j.getExpiresAt()) && dispatch.invalidReason(j)==null) {
            j.setState("RETRY_SCHEDULED"); j.setScheduledAt(retry);
        } else j.setState("EXHAUSTED");
    }
    public void simulate(UserPrincipal user,Long attemptId,String scenario) {
        if (!settings.simulationAllowed()) throw new AccessDeniedException("Simulation unavailable");
        controls.lockControl(); var a=attempts.findById(attemptId).orElseThrow(() -> new BadRequestException("Call not found"));
        access.requirePatientScope(user,a.getPatientId());
        if (!"mock".equals(a.getExecutionMode())) throw new AccessDeniedException("Only simulated attempts can be changed");
        var j=jobs.findById(a.getJobId()).orElseThrow();
        if (a.getEndedAt()!=null) return;
        if(SelfServiceCallService.PURPOSE.equals(j.getPurpose())) throw new BadRequestException("Use the self-service keypad simulator for this call");
        if (!VoiceWorkflow.ACTIVE.contains(j.getState()) || dispatch.invalidReason(j)!=null) throw new BadRequestException("Call is no longer eligible");
        if (Set.of("ATTENDANCE_CONFIRMED","FOLLOW_UP_ACKNOWLEDGED","RESCHEDULE_REQUESTED","CALLBACK_REQUESTED","OPTED_OUT","WRONG_PERSON").contains(scenario)) {
            if ("ATTENDANCE_CONFIRMED".equals(scenario) && !"APPOINTMENT_REMINDER".equals(j.getPurpose())) throw new BadRequestException("Not an appointment reminder");
            a.setAnsweredAt(clock.instant());outcome(a,j,scenario); applyStatus(a,"completed",15);
        } else if (Set.of("BUSY","NO_ANSWER","FAILED","CANCELLED","COMPLETED").contains(scenario)) applyStatus(a,scenario,0);
        else if ("DISPATCH_TIMEOUT".equals(scenario)) { j.setState("DISPATCH_UNKNOWN"); a.setErrorCode("SIMULATED_TIMEOUT"); }
        else throw new BadRequestException("Unsupported simulation outcome");
    }
}
