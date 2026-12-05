package com.arogya.rural.voice;

import com.arogya.rural.enums.Role;
import com.arogya.rural.exception.BadRequestException;
import com.arogya.rural.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import java.time.*;
import java.util.*;

@Service @RequiredArgsConstructor @Transactional
public class VoicePortalService {
    private final VoiceAccess access;
    private final VoiceSettings settings;
    private final VoiceControlRepository controls;
    private final CallJobRepository jobs;
    private final CallAttemptRepository attempts;
    private final FollowUpTaskRepository followups;
    private final VoiceCallbackRepository callbacks;
    private final VoicePreferenceService audit;
    private final VoiceDispatchService dispatch;
    private final TwilioVoiceCallProvider twilio;
    private final Clock clock;
    private final NumberSuppressionRepository suppressions;
    private final VoicePreferenceRepository preferences;
    private final com.arogya.rural.repository.UserRepository users;
    private final VoicePrompts prompts;
    private final VoiceConversationService conversations;
    private final VoiceAggregateQueries aggregates;

    private <T> Specification<T> scope(UserPrincipal user) {
        if(user.getRole()==Role.ADMIN) return (r,q,b)->b.conjunction();
        if(user.getRole()==Role.PATIENT) { Long id=access.patient(user); return (r,q,b)->b.equal(r.get("patientId"),id); }
        Long id=access.doctor(user); return (r,q,b)->b.equal(r.get("doctorId"),id);
    }
    public Map<String,Object> overview(UserPrincipal user,int page) {
        var pageable=PageRequest.of(Math.max(0,page),25,Sort.by(Sort.Direction.DESC,"id"));
        var jobPage=jobs.findAll(scope(user),pageable);
        List<Map<String,Object>> result=new ArrayList<>();
        for(var j:jobPage) {
            Map<String,Object> row=new LinkedHashMap<>(); row.put("id",j.getId()); row.put("patientId",j.getPatientId());
            row.put("appointmentId",j.getAppointmentId()); row.put("purpose",j.getPurpose()); row.put("mode",j.getExecutionMode());
            row.put("state",j.getState()); row.put("scheduledAt",j.getScheduledAt()); row.put("reason",j.getCancellationReason());
            row.put("attempts",attempts.findByJobIdOrderByIdDesc(j.getId()).stream().map(a -> {
                Map<String,Object> dto=new LinkedHashMap<>(); dto.put("id",a.getId()); dto.put("status",a.getTransportStatus());
                dto.put("outcome",a.getOutcome()); dto.put("language",a.getLanguage()); dto.put("startedAt",a.getStartedAt());
                dto.put("endedAt",a.getEndedAt()); dto.put("durationSeconds",a.getDurationSeconds()); return dto;
            }).toList()); result.add(row);
        }
        var response=new LinkedHashMap<String,Object>(); response.put("jobs",result); response.put("totalJobs",jobPage.getTotalElements());
        response.put("page",pageable.getPageNumber()); response.put("pages",jobPage.getTotalPages());
        response.put("followups",followups.findAll(scope(user),pageable).getContent());
        response.put("callbacks",callbacks.findAll(scope(user),pageable).getContent());
        response.put("mode",settings.getProvider()); response.put("simulationAllowed",settings.simulationAllowed());
        response.put("callingEnabled",settings.isCallingEnabled() && controls.findById(1L).map(VoiceControl::isEnabled).orElse(false));
        response.put("configured",!"twilio".equals(settings.getProvider()) || twilio.configured());
        response.put("dailyLimit",settings.getDailyCallLimit());
        response.put("supportedLiveLanguages",List.of("en","hi","mr").stream().filter(twilio::supportsLanguage).toList());
        response.put("metrics",metrics(user));
        response.put("proposals",user.getRole()==Role.PATIENT?conversations.pending(user):List.of());
        return response;
    }
    public Map<String,Object> metrics(UserPrincipal user) {
        Map<String,Object> result=new LinkedHashMap<>();
        for(String mode:List.of("mock","twilio")) {
            Specification<CallJob> js=this.<CallJob>scope(user).and((r,q,b)->b.equal(r.get("executionMode"),mode));
            Specification<CallAttempt> as=(r,q,b)->{
                var sub=q.subquery(Long.class);var j=sub.from(CallJob.class);
                var predicate=js.toPredicate(j,q,b);sub.select(j.get("id")).where(predicate);
                return r.get("jobId").in(sub);
            };
            Map<String,Object> data=new LinkedHashMap<>();data.put("jobs",jobs.count(js));data.put("attempts",attempts.count(as));
            long dialled=attempts.count(as.and((r,q,b)->b.isNotNull(r.get("providerCallSid"))));
            long answered=attempts.count(as.and((r,q,b)->b.isNotNull(r.get("answeredAt"))));
            data.put("providerAcceptedAttempts",dialled);data.put("answeredEvents",answered);
            data.put("answerRate",dialled==0?null:(double)answered/dialled);
            Map<String,Long> outcomes=new LinkedHashMap<>();
            for(String outcome:List.of("ATTENDANCE_CONFIRMED","FOLLOW_UP_ACKNOWLEDGED","CALLBACK_REQUESTED","RESCHEDULE_REQUESTED","WRONG_PERSON","OPTED_OUT","NO_RESPONSE"))
                outcomes.put(outcome,attempts.count(as.and((r,q,b)->b.equal(r.get("outcome"),outcome))));
            data.put("outcomes",outcomes);result.put(mode,data);
            Map<String,Long> transport=new LinkedHashMap<>();
            for(String status:List.of("CREATED","QUEUED","INITIATED","RINGING","ANSWERED","COMPLETED","BUSY","NO_ANSWER","FAILED","CANCELLED"))
                transport.put(status,attempts.count(as.and((r,q,b)->b.equal(r.get("transportStatus"),status))));
            data.put("transport",transport);
            Map<String,Long> languages=new LinkedHashMap<>();
            for(String language:List.of("en","hi","mr")) languages.put(language,attempts.count(as.and((r,q,b)->b.equal(r.get("language"),language))));
            data.put("languages",languages);
            // Duration is provider-reported transport time, not verified patient contact time.
            data.put("reportedDurationSeconds",aggregates.sum(CallAttempt.class,as,"durationSeconds"));
            data.put("jobReasons",aggregates.counts(CallJob.class,js,"cancellationReason"));
            long measured=aggregates.sum(CallAttempt.class,as,"measuredResponses");
            data.put("measuredResponses",measured);
            data.put("meanResponseLatencyMs",measured==0?null:(double)aggregates.sum(CallAttempt.class,as,"responseLatencyTotalMs")/measured);
            data.put("conversationLatencyStatus",measured==0?"NOT_MEASURED":"MEASURED_PROMPT_TO_RESPONSE");
            data.put("costStatus","NOT_MEASURED");
            data.put("estimatedTelephonyCost", "twilio".equals(mode) && settings.getEstimatedTelephonyRatePerMinute().signum()>=0
                ? settings.getEstimatedTelephonyRatePerMinute().multiply(java.math.BigDecimal.valueOf((Long)data.get("reportedDurationSeconds"))).divide(java.math.BigDecimal.valueOf(60),4,java.math.RoundingMode.HALF_UP) : null);
            data.put("estimateCurrency",settings.getCostCurrency());
            data.put("estimateBasis","CONFIGURED_RATE_TIMES_REPORTED_SECONDS_EXCLUDES_BILLING_ROUNDING_AI_AND_OTHER_FEES");
        }
        return result;
    }
    public String export(UserPrincipal user) {
        StringBuilder csv=new StringBuilder("mode,metric,value\n");
        metrics(user).forEach((mode,values)->((Map<?,?>)values).forEach((key,value)->{
            if(value instanceof Map<?,?> nested) nested.forEach((k,v)->csv.append(mode).append(',').append(k).append(',').append(v).append('\n'));
            else csv.append(mode).append(',').append(key).append(',').append(value==null?"":value).append('\n');
        }));return csv.toString();
    }
    public void reviewSuppression(UserPrincipal user,Long patientId,String evidence) {
        access.admin(user);controls.lockControl();
        if(evidence==null || evidence.trim().length()<10 || evidence.length()>200) throw new BadRequestException("Provide a non-sensitive review reference of 10-200 characters");
        var p=preferences.findById(patientId).orElseThrow(()->new BadRequestException("Contact preferences not found"));
        if(p.getVerifiedAt()==null || !"STAFF_ATTESTED".equals(p.getVerificationMethod())) throw new BadRequestException("Admin must verify this contact before suppression review");
        suppressions.findByPhone(p.getPhone()).ifPresent(suppressions::delete);
        audit.log(patientId,user.getId(),"NUMBER_SUPPRESSION_REVIEWED",evidence.trim());
    }
    public void assign(UserPrincipal user,Long id,Long assignee) {
        if(user.getRole()==Role.PATIENT) throw new AccessDeniedException("Doctor or admin required");
        var cb=callbacks.findById(id).orElseThrow(()->new BadRequestException("Callback not found"));access.requirePatientScope(user,cb.getPatientId());
        var target=users.findById(assignee).orElseThrow(()->new BadRequestException("Assignee not found"));
        if(target.getRole()==Role.PATIENT) throw new BadRequestException("Assignee must be a doctor or admin");
        access.requirePatientScope(new UserPrincipal(target),cb.getPatientId());
        if("RESOLVED".equals(cb.getStatus())) throw new BadRequestException("Callback is already resolved");
        cb.setAssignedUserId(assignee);cb.setStatus("ASSIGNED");audit.log(cb.getPatientId(),user.getId(),"CALLBACK_ASSIGNED",id+":"+assignee);
    }
    public void toggle(UserPrincipal user,boolean enabled) {
        access.admin(user);
        if(enabled && !settings.isCallingEnabled()) throw new BadRequestException("Deployment calling switch is disabled");
        if(enabled && "twilio".equals(settings.getProvider()) && !twilio.configured()) throw new BadRequestException("Provider is not configured");
        var c=controls.lockControl().orElseThrow(() -> new BadRequestException("Apply voice migration to initialize controls"));
        c.setEnabled(enabled); audit.log(null,user.getId(),enabled?"CALLING_ENABLED":"CALLING_DISABLED","control");
    }
    public void cancel(UserPrincipal user,Long id) {
        var j=jobs.lockById(id).orElseThrow(() -> new BadRequestException("Job not found"));
        access.requirePatientScope(user,j.getPatientId());
        if(VoiceWorkflow.ACTIVE.contains(j.getState())) { j.setState("CANCELLED"); j.setCancellationReason("USER_CANCELLED"); }
        audit.log(j.getPatientId(),user.getId(),"CALL_CANCELLED",id.toString());
    }
    public void retry(UserPrincipal user,Long id) {
        access.admin(user); controls.lockControl();
        var j=jobs.findById(id).orElseThrow(() -> new BadRequestException("Job not found"));
        if(!Set.of("SKIPPED","RETRY_SCHEDULED").contains(j.getState()) || j.getAttemptCount()>=j.getMaxAttempts())
            throw new BadRequestException("This job cannot be retried safely");
        String reason=dispatch.invalidReason(j); if(reason!=null) throw new BadRequestException(reason);
        j.setState("PENDING"); j.setScheduledAt(clock.instant()); j.setCancellationReason(null);
        audit.log(j.getPatientId(),user.getId(),"RETRY_REQUESTED",id.toString());
    }
    public void resolve(UserPrincipal user,Long id,String note) {
        if(user.getRole()==Role.PATIENT) throw new AccessDeniedException("Doctor or admin required");
        var cb=callbacks.findById(id).orElseThrow(() -> new BadRequestException("Callback not found"));
        access.requirePatientScope(user,cb.getPatientId());
        if(note==null || note.trim().isEmpty() || note.length()>500) throw new BadRequestException("A resolution note of up to 500 characters is required");
        if("RESOLVED".equals(cb.getStatus())) return;
        cb.setAssignedUserId(user.getId()); cb.setStatus("RESOLVED"); cb.setResolutionNote(note.trim()); cb.setResolvedAt(clock.instant());
        audit.log(cb.getPatientId(),user.getId(),"CALLBACK_RESOLVED",id.toString());
    }
}
