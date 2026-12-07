package com.arogya.rural.voice;

import com.arogya.rural.repository.PatientRepository;
import com.arogya.rural.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Administrator call dashboard: last-30-day activity aggregated in memory (bounded to
 * 2,000 attempts), with recent calls, failures and open callbacks. Phone numbers are
 * shown only as their last four digits.
 */
@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class VoiceDashboardService {
    private static final ZoneId ZONE=ZoneId.of("Asia/Kolkata");
    private static final Set<String> NOT_REACHED=Set.of("NO_ANSWER","BUSY");
    private final CallAttemptRepository attempts;
    private final CallJobRepository jobs;
    private final VoiceCallbackRepository callbacks;
    private final PatientRepository patients;
    private final VoiceControlRepository controls;
    private final VoiceSettings settings;
    private final VoiceAccess access;
    private final Clock clock;

    public Map<String,Object> dashboard(UserPrincipal user) {
        access.admin(user);
        Instant now=clock.instant();
        LocalDate today=LocalDate.now(clock.withZone(ZONE));
        Instant since=today.minusDays(29).atStartOfDay(ZONE).toInstant();
        var rows=attempts.findAll((r,q,b)->b.greaterThanOrEqualTo(r.get("startedAt"),since),
                org.springframework.data.domain.PageRequest.of(0,2000,Sort.by(Sort.Direction.DESC,"startedAt","id"))).getContent();
        Map<Long,CallJob> jobById=jobs.findAllById(rows.stream().map(CallAttempt::getJobId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(CallJob::getId,Function.identity()));
        Set<Long> patientIds=new HashSet<>();rows.forEach(a->patientIds.add(a.getPatientId()));
        var open=callbacks.findAll((r,q,b)->b.notEqual(r.get("status"),"RESOLVED"),Sort.by(Sort.Direction.DESC,"requestedAt"));
        open.forEach(c->patientIds.add(c.getPatientId()));
        Map<Long,String> names=new HashMap<>();
        patients.findAllById(patientIds).forEach(p->names.put(p.getId(),p.getUser()==null?"Patient #"+p.getId():p.getUser().getName()));

        List<Map<String,Object>> calls=rows.stream().map(a->row(a,jobById.get(a.getJobId()),names)).toList();
        Instant weekStart=today.minusDays(6).atStartOfDay(ZONE).toInstant();
        Instant todayStart=today.atStartOfDay(ZONE).toInstant();
        var week=calls.stream().filter(c->!((Instant)c.get("startedAt")).isBefore(weekStart)).toList();

        Map<String,Object> kpis=new LinkedHashMap<>();
        kpis.put("callsToday",calls.stream().filter(c->!((Instant)c.get("startedAt")).isBefore(todayStart)).count());
        kpis.put("callsWeek",week.size());
        long connected=week.stream().filter(c->Boolean.TRUE.equals(c.get("connected"))).count();
        kpis.put("connectedWeek",connected);
        kpis.put("connectRate",week.isEmpty()?null:(double)connected/week.size());
        kpis.put("completedWeek",week.stream().filter(c->"COMPLETED".equals(c.get("category"))).count());
        kpis.put("failedWeek",week.stream().filter(c->Set.of("FAILED","NOT_REACHED").contains(c.get("category"))).count());
        kpis.put("bookedWeek",week.stream().filter(c->"APPOINTMENT_BOOKED".equals(c.get("outcome"))).count());
        var durations=week.stream().map(c->(Integer)c.get("durationSeconds")).filter(Objects::nonNull).toList();
        kpis.put("averageDurationSeconds",durations.isEmpty()?null:durations.stream().mapToInt(Integer::intValue).average().orElse(0));
        kpis.put("openCallbacks",open.size());

        List<Map<String,Object>> daily=new ArrayList<>();
        for(int i=6;i>=0;i--) {
            LocalDate day=today.minusDays(i);
            var dayCalls=week.stream().filter(c->LocalDate.ofInstant((Instant)c.get("startedAt"),ZONE).equals(day)).toList();
            daily.add(Map.of("date",day.toString(),"calls",dayCalls.size(),
                    "connected",dayCalls.stream().filter(c->Boolean.TRUE.equals(c.get("connected"))).count(),
                    "completed",dayCalls.stream().filter(c->"COMPLETED".equals(c.get("category"))).count()));
        }

        Map<String,Object> result=new LinkedHashMap<>();
        result.put("generatedAt",now);
        result.put("calling",Map.of("enabled",settings.isCallingEnabled() && controls.findById(1L).map(VoiceControl::isEnabled).orElse(false),
                "mode",settings.getProvider(),"dailyLimit",settings.getDailyCallLimit(),
                "usedToday",controls.findById(1L).filter(c->now.truncatedTo(java.time.temporal.ChronoUnit.DAYS).equals(c.getUsageDay()))
                        .map(VoiceControl::getReservedToday).orElse(0)));
        result.put("kpis",kpis);
        result.put("daily",daily);
        result.put("categories",count(week,"category"));
        result.put("outcomes",count(week,"outcome"));
        result.put("languages",count(week,"language"));
        result.put("recentCalls",calls.stream().limit(25).toList());
        result.put("failures",calls.stream().filter(c->Set.of("FAILED","NOT_REACHED").contains(c.get("category"))).limit(10).toList());
        result.put("openCallbacks",open.stream().limit(25).map(c->{
            Map<String,Object> m=new LinkedHashMap<>();
            m.put("id",c.getId());m.put("patientId",c.getPatientId());m.put("patientName",names.getOrDefault(c.getPatientId(),"Patient #"+c.getPatientId()));
            m.put("reason",c.getReason());m.put("status",c.getStatus());m.put("requestedAt",c.getRequestedAt());m.put("assignedUserId",c.getAssignedUserId());
            return m;
        }).toList());
        return result;
    }

    private static Map<String,Long> count(List<Map<String,Object>> calls,String key) {
        Map<String,Long> out=new TreeMap<>();
        for(var c:calls) out.merge(String.valueOf(c.get(key)),1L,Long::sum);
        return out;
    }

    private Map<String,Object> row(CallAttempt a,CallJob j,Map<Long,String> names) {
        Integer duration=a.getDurationSeconds();
        if(duration==null && a.getAnsweredAt()!=null && a.getEndedAt()!=null)
            duration=(int)Math.max(0,Duration.between(a.getAnsweredAt(),a.getEndedAt()).getSeconds());
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("attemptId",a.getId());m.put("jobId",a.getJobId());m.put("patientId",a.getPatientId());
        m.put("patientName",names.getOrDefault(a.getPatientId(),"Patient #"+a.getPatientId()));
        m.put("phoneLast4",a.getPhone()==null||a.getPhone().length()<4?null:a.getPhone().substring(a.getPhone().length()-4));
        m.put("purpose",j==null?null:j.getPurpose());m.put("language",a.getLanguage());m.put("mode",a.getExecutionMode());
        m.put("startedAt",a.getStartedAt());m.put("endedAt",a.getEndedAt());m.put("durationSeconds",duration);
        m.put("connected",a.getAnsweredAt()!=null);m.put("transportStatus",a.getTransportStatus());m.put("outcome",a.getOutcome());
        m.put("jobState",j==null?null:j.getState());m.put("reason",j==null?null:j.getCancellationReason());m.put("errorCode",a.getErrorCode());
        m.put("category",category(a,j));
        return m;
    }

    /** One plain status per call for the dashboard. */
    static String category(CallAttempt a,CallJob j) {
        if(a.getEndedAt()==null && j!=null && VoiceWorkflow.ACTIVE.contains(j.getState()) && !"DISPATCH_UNKNOWN".equals(j.getState())) return "IN_PROGRESS";
        if(j!=null && "SUCCEEDED".equals(j.getState())) return "COMPLETED";
        if(NOT_REACHED.contains(a.getTransportStatus())) return "NOT_REACHED";
        if(a.getErrorCode()!=null || "FAILED".equals(a.getTransportStatus()) || j!=null && "DISPATCH_UNKNOWN".equals(j.getState())) return "FAILED";
        if(a.getAnsweredAt()!=null) return "NO_INPUT";
        return "ENDED";
    }
}
