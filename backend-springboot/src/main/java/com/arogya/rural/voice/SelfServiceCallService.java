package com.arogya.rural.voice;

import com.arogya.rural.dto.request.CreateAppointmentRequest;
import com.arogya.rural.entity.DoctorAvailability;
import com.arogya.rural.enums.AppointmentStatus;
import com.arogya.rural.exception.BadRequestException;
import com.arogya.rural.repository.*;
import com.arogya.rural.security.UserPrincipal;
import com.arogya.rural.service.AppointmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.security.SecureRandom;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

/** Patient-initiated keypad calls. All entry points serialize on the existing control row. */
@Service @RequiredArgsConstructor @Transactional
public class SelfServiceCallService {
    public static final String PURPOSE="PATIENT_SELF_SERVICE";
    private static final ZoneId ZONE=ZoneId.of("Asia/Kolkata");
    private static final SecureRandom RANDOM=new SecureRandom();
    private static final BCryptPasswordEncoder CODES=new BCryptPasswordEncoder();
    private final SelfServiceCallRepository sessions;
    private final CallJobRepository jobs;
    private final CallAttemptRepository attempts;
    private final VoiceControlRepository controls;
    private final VoicePreferenceRepository preferences;
    private final VoiceSettings settings;
    private final VoiceAccess access;
    private final VoiceDispatchService dispatch;
    private final VoiceCallbackRepository callbacks;
    private final PatientRepository patients;
    private final DoctorAvailabilityRepository slots;
    private final DoctorRepository doctors;
    private final AppointmentRepository appointments;
    private final MedicalRecordRepository records;
    private final AppointmentService booking;
    private final TwilioVoiceCallProvider twilio;
    private final Clock clock;
    private final jakarta.persistence.EntityManager entityManager;

    public record Requested(Long jobId,String verificationCode,Instant expiresAt,String mode) {}
    public record View(Long jobId,Long attemptId,String mode,String jobState,String state,int step,
                       Instant expiresAt,boolean verified,boolean ended,String prompt,Long appointmentId) {}

    public Requested request(UserPrincipal user) {
        Long patientId=access.patient(user);
        var control=controls.lockControl().orElseThrow(()->new BadRequestException("Calling is unavailable"));
        if(!settings.isCallingEnabled() || !control.isEnabled()) throw new BadRequestException("Calling is disabled");
        if("twilio".equals(settings.getProvider()) && !twilio.configured()) throw new BadRequestException("Twilio setup is incomplete");
        var pref=preferences.findById(patientId).orElseThrow(()->new BadRequestException("Save communication preferences first"));
        if(!"en".equals(pref.getLanguage())) throw new BadRequestException("Self-service calls currently support English. Save English as your call language to continue.");
        Instant now=clock.instant();
        var active=jobs.findAll((r,q,b)->b.and(b.equal(r.get("patientId"),patientId),
                b.equal(r.get("purpose"),PURPOSE),r.get("state").in(VoiceWorkflow.ACTIVE)));
        for(var old:active) {
            if(old.getExpiresAt().isAfter(now)) throw new BadRequestException("A self-service call is already active. Finish or cancel it before requesting another.");
            old.setState("EXPIRED");
        }
        if(!CallingWindow.contains(now,pref)) throw new BadRequestException("Request the call during your saved calling hours");
        if(attempts.countByPatientIdAndStartedAtAfter(patientId,now.truncatedTo(java.time.temporal.ChronoUnit.DAYS))>=settings.getPatientDailyLimit())
            throw new BadRequestException("Your daily call limit has been reached");
        var job=new CallJob(); job.setPatientId(patientId);job.setPurpose(PURPOSE);
        job.setExecutionMode(settings.getProvider());job.setScheduledAt(now);job.setCreatedAt(now);
        job.setExpiresAt(now.plusSeconds(600));job.setMaxAttempts(1);job.setDeduplicationKey("self-service:"+UUID.randomUUID());
        String invalid=dispatch.invalidReason(job);
        if(invalid!=null) throw new BadRequestException("Call unavailable: "+invalid);
        jobs.save(job);
        String code=String.format(Locale.ROOT,"%06d",RANDOM.nextInt(1_000_000));
        var session=new SelfServiceCall();session.setJobId(job.getId());session.setPatientId(patientId);
        session.setCodeHash(CODES.encode(code));session.setExpiresAt(job.getExpiresAt());sessions.save(session);
        return new Requested(job.getId(),code,session.getExpiresAt(),job.getExecutionMode());
    }

    public View view(UserPrincipal user,Long jobId) {
        controls.lockControl();
        var s=owned(user,jobId);var job=jobs.findById(jobId).orElseThrow();
        var a=attempts.findByJobIdOrderByIdDesc(jobId).stream().findFirst().orElse(null);
        var control=controls.findById(1L).orElse(null);
        var pref=preferences.findById(s.getPatientId()).orElse(null);
        boolean ended=!settings.isCallingEnabled() || control==null || !control.isEnabled()
                || !VoiceWorkflow.ACTIVE.contains(job.getState()) || !s.getExpiresAt().isAfter(clock.instant())
                || dispatch.invalidReason(job)!=null || a!=null && (a.getEndedAt()!=null || timeLimitReached(a) || pref==null || !Objects.equals(a.getPhone(),pref.getPhone()));
        // The portal receives prompts only for explicit local simulation, never provider audio/clinical logs.
        String prompt=settings.simulationAllowed() && "mock".equals(job.getExecutionMode()) && !ended && a!=null
                ? prompt(s):"";
        return new View(jobId,a==null?null:a.getId(),job.getExecutionMode(),job.getState(),s.getState(),s.getStep(),
                s.getExpiresAt(),s.getVerifiedAt()!=null,ended,prompt,s.getBookedAppointmentId());
    }

    public View simulate(UserPrincipal user,Long jobId,Integer step,String digits) {
        if(!settings.simulationAllowed()) throw new AccessDeniedException("Simulation unavailable");
        controls.lockControl();owned(user,jobId);
        var job=jobs.findById(jobId).orElseThrow();
        if(!"mock".equals(job.getExecutionMode())) throw new AccessDeniedException("Mock calls only");
        var a=attempts.findByJobIdOrderByIdDesc(jobId).stream().findFirst().orElseThrow(()->new BadRequestException("Call is queued; wait for the worker"));
        handle(a,job,step,digits);return view(user,jobId);
    }

    private SelfServiceCall owned(UserPrincipal user,Long id) {
        Long patient=access.patient(user);
        var s=sessions.findById(id).orElseThrow(()->new BadRequestException("Call not found"));
        if(!patient.equals(s.getPatientId())) throw new AccessDeniedException("Call access denied");
        return s;
    }

    public String handle(CallAttempt a,CallJob job,Integer submittedStep,String digits) {
        var s=sessions.findById(job.getId()).orElseThrow();
        var control=controls.findById(1L).orElse(null);
        var pref=preferences.findById(s.getPatientId()).orElse(null);
        if(!settings.isCallingEnabled() || control==null || !control.isEnabled() || !VoiceWorkflow.ACTIVE.contains(job.getState())
                || a.getEndedAt()!=null || timeLimitReached(a) || !s.getExpiresAt().isAfter(clock.instant()) || dispatch.invalidReason(job)!=null
                || pref==null || !Objects.equals(a.getPhone(),pref.getPhone()) || !"en".equals(pref.getLanguage()))
            return VoiceInteractionService.hangup("This call is no longer available. Please use the patient portal.");
        if(!Objects.equals(a.getPatientId(),s.getPatientId()) || !Objects.equals(a.getJobId(),s.getJobId())) throw new AccessDeniedException("Call mismatch");
        if(s.getAttemptId()==null) s.setAttemptId(a.getId());
        if(!s.getAttemptId().equals(a.getId())) throw new AccessDeniedException("Verification belongs to another call");
        if(a.getAnsweredAt()==null) a.setAnsweredAt(clock.instant());
        if(submittedStep!=null && submittedStep==s.getStep()) {
            String input=digits==null?"":digits.trim();s.setStep(s.getStep()+1);
            if("VERIFY".equals(s.getState())) {
                if(input.matches("[0-9]{6}") && s.getCodeHash()!=null && CODES.matches(input,s.getCodeHash())) {
                    s.setCodeHash(null);s.setVerifiedAt(clock.instant());s.setState("MENU");
                } else {
                    s.setFailedChecks(s.getFailedChecks()+1);
                    if(s.getFailedChecks()>=3) return finish(s,a,job,"VERIFICATION_FAILED","Verification failed. Please request a new call from the portal.");
                }
            } else if("9".equals(input)) return finish(s,a,job,"SELF_SERVICE_ENDED","Thank you. Goodbye.");
            else if("0".equals(input)) {s.setState("MENU");s.setPage(0);s.setOptionIds("");s.setInvalidInputs(0);}
            else if("8".equals(input)) { /* repeat current prompt */ }
            else if(!advance(s,a,job,input)) {
                s.setInvalidInputs(s.getInvalidInputs()+1);
                if(s.getInvalidInputs()>=3) return finish(s,a,job,"NO_VALID_INPUT","No valid selection was received. Goodbye.");
            } else s.setInvalidInputs(0);
        }
        if("ENDED".equals(s.getState())) return VoiceInteractionService.hangup("Your callback request has been saved. Goodbye.");
        String count="VERIFY".equals(s.getState())?"6":"1";
        return "<Response><Gather input=\"dtmf\" numDigits=\""+count+"\" timeout=\"10\" actionOnEmptyResult=\"true\" method=\"POST\" action=\"/api/webhooks/twilio/gather?correlation="
                +a.getCorrelation()+"&amp;step="+s.getStep()+"\"><Say language=\"en-IN\">"+xml(prompt(s))+"</Say></Gather></Response>";
    }

    private boolean advance(SelfServiceCall s,CallAttempt a,CallJob j,String digit) {
        if("MENU".equals(s.getState())) {
            String target=switch(digit){case "1"->"HISTORY";case "2"->"SLOTS";case "3"->"VISITS";case "4"->"APPOINTMENTS";case "5"->"CALLBACK";default->null;};
            if(target==null)return false;
            if("CALLBACK".equals(target)) {
                if(callbacks.findByAttemptId(a.getId()).isEmpty()) {var cb=new VoiceCallback();cb.setAttemptId(a.getId());cb.setPatientId(s.getPatientId());cb.setReason("CALLBACK_REQUESTED");cb.setRequestedAt(clock.instant());callbacks.save(cb);}
                finish(s,a,j,"CALLBACK_REQUESTED","Your callback request has been saved.");return true;
            }
            s.setState(target);s.setPage(0);s.setOptionIds("");return true;
        }
        if(Set.of("HISTORY","SLOTS","VISITS","APPOINTMENTS").contains(s.getState())) {
            if("6".equals(digit) || "7".equals(digit)) {
                int total=options(s).size();
                if("6".equals(digit) && (s.getPage()+1)*5<total) s.setPage(s.getPage()+1);
                else if("7".equals(digit) && s.getPage()>0) s.setPage(s.getPage()-1);
                else return false;
                s.setOptionIds("");return true;
            }
            if(!digit.matches("[1-5]"))return false;
            var ids=parseIds(s.getOptionIds());int index=Integer.parseInt(digit)-1;
            if(index>=ids.size())return false;
            Long id=ids.get(index);
            if("SLOTS".equals(s.getState())) {
                var slot=slots.findById(id).orElse(null);
                if(slot==null || !openSlot(slot)) {s.setOptionIds("");return false;}
                s.setSelectedSlotId(id);s.setSlotFingerprint(fingerprint(slot));s.setState("CONFIRM");
            } else {s.setOptionIds(id.toString());s.setState(s.getState()+"_DETAIL");}
            return true;
        }
        if("CONFIRM".equals(s.getState()) && "1".equals(digit)) {
            var slot=slots.findById(s.getSelectedSlotId()).orElse(null);
            if(slot!=null) {
                var doctor=doctors.lockById(slot.getDoctor().getId()).orElseThrow();
                entityManager.flush();
                entityManager.refresh(doctor);
                entityManager.refresh(slot,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
                // A locking current read avoids a stale repeatable-read snapshot after waiting for the doctor lock.
                if(!appointments.lockSlotBookings(doctor.getId(),slot.getAvailableDate(),slot.getStartTime(),AppointmentStatus.BOOKED).isEmpty()) {
                    s.setState("SLOT_UNAVAILABLE");return true;
                }
            }
            if(slot==null || !openSlot(slot) || !fingerprint(slot).equals(s.getSlotFingerprint())) {s.setState("SLOT_UNAVAILABLE");return true;}
            var patient=patients.findByIdWithUser(s.getPatientId()).orElseThrow();
            var request=new CreateAppointmentRequest();request.setDoctorId(slot.getDoctor().getId());
            request.setAppointmentDate(slot.getAvailableDate());request.setAppointmentTime(slot.getStartTime());request.setReason("Booked through verified patient call");
            // Same transaction as the persisted state transition: retries cannot create a second booking.
            var result=booking.bookAppointment(new UserPrincipal(patient.getUser()),request);
            s.setBookedAppointmentId(result.getId());s.setState("BOOKED");a.setOutcome("APPOINTMENT_BOOKED");return true;
        }
        return false;
    }

    private String finish(SelfServiceCall s,CallAttempt a,CallJob j,String outcome,String message) {
        s.setState("ENDED");s.setCodeHash(null);s.setOptionIds("");
        if("NO_RESPONSE".equals(a.getOutcome()))a.setOutcome(outcome);
        j.setState("SUCCEEDED");
        if("mock".equals(a.getExecutionMode())) {a.setEndedAt(clock.instant());a.setTransportStatus("COMPLETED");}
        return VoiceInteractionService.hangup(message);
    }

    private record Option(Long id,String label) {}
    private List<Option> options(SelfServiceCall s) {
        return switch(s.getState()) {
            case "HISTORY" -> records.search(s.getPatientId(),null,null,null).stream()
                    .map(r->new Option(r.getId(),"Visit on "+r.getVisitDate()+" with doctor "+r.getDoctor().getUser().getName())).toList();
            case "APPOINTMENTS" -> appointments.search(AppointmentStatus.BOOKED,null,null,s.getPatientId()).stream()
                    .filter(a->!a.getAppointmentDate().isBefore(LocalDate.now(clock.withZone(ZONE))))
                    .sorted(Comparator.comparing(com.arogya.rural.entity.Appointment::getAppointmentDate).thenComparing(com.arogya.rural.entity.Appointment::getAppointmentTime))
                    .map(a->new Option(a.getId(),"Doctor "+a.getDoctor().getUser().getName()+", "+a.getAppointmentDate()+" at "+a.getAppointmentTime()+" India time")).toList();
            case "SLOTS","VISITS" -> villageSlots(s).stream().filter(slot->!"SLOTS".equals(s.getState()) || openSlot(slot))
                    .map(slot->new Option(slot.getId(),describe(slot))).toList();
            default -> List.of();
        };
    }

    private List<DoctorAvailability> villageSlots(SelfServiceCall s) {
        var patient=patients.findById(s.getPatientId()).orElseThrow();
        if(blank(patient.getState()) || blank(patient.getDistrict()) || blank(patient.getTaluka()) || blank(patient.getVillage())) return List.of();
        return slots.search(LocalDate.now(clock.withZone(ZONE)).plusDays(90),null,true,null,null,LocalDate.now(clock.withZone(ZONE)),
                patient.getState(),patient.getDistrict(),patient.getTaluka(),patient.getVillage()).stream()
                .filter(slot->slot.getAvailableDate().atTime(slot.getStartTime()).atZone(ZONE).toInstant().isAfter(clock.instant())).toList();
    }

    private boolean openSlot(DoctorAvailability slot) {
        return "available".equals(slot.getStatus()) && "verified".equals(slot.getDoctor().getVerificationStatus())
                && "active".equals(slot.getDoctor().getUser().getAccountStatus())
                && slot.getAvailableDate().atTime(slot.getStartTime()).atZone(ZONE).toInstant().isAfter(clock.instant())
                && !appointments.existsByDoctorIdAndAppointmentDateAndAppointmentTimeAndStatus(slot.getDoctor().getId(),slot.getAvailableDate(),slot.getStartTime(),AppointmentStatus.BOOKED);
    }

    private String prompt(SelfServiceCall s) {
        String navigation=" Press 0 for the main menu, 8 to repeat, or 9 to end this call.";
        if("VERIFY".equals(s.getState()))return (s.getFailedChecks()>0?"The code was not accepted. ":"")+"This is your requested Arogya Rural call. Enter the six digit code shown in your signed-in patient portal. If you did not request this call, hang up.";
        if("MENU".equals(s.getState()))return "Press 1 for previous medical history, 2 to book a village appointment, 3 for village doctor visits, 4 for upcoming appointments, 5 for a staff callback, 8 to repeat, or 9 to end the call.";
        if("CONFIRM".equals(s.getState())) {
            var slot=slots.findById(s.getSelectedSlotId()).orElse(null);
            if(slot==null || !fingerprint(slot).equals(s.getSlotFingerprint()))return "The selected slot has changed. Return to the menu and choose another."+navigation;
            return "You selected "+describe(slot)+". Press 1 to confirm this booking."+navigation;
        }
        if("BOOKED".equals(s.getState()))return "Your appointment was booked successfully. Reference "+s.getBookedAppointmentId()+". You can view it in your patient portal."+navigation;
        if("SLOT_UNAVAILABLE".equals(s.getState()))return "That slot is no longer available. Please return to the main menu and select a new slot."+navigation;
        if(s.getState().endsWith("_DETAIL"))return detail(s)+navigation;
        if("ENDED".equals(s.getState()))return "The call has ended.";
        var available=options(s);
        int start=s.getPage()*5;
        if(start>=available.size()) {s.setPage(0);start=0;}
        var page=available.subList(start,Math.min(start+5,available.size()));
        // Only replace options when entering/paging, never when replaying an already announced menu.
        if(s.getOptionIds().isEmpty())s.setOptionIds(page.stream().map(o->o.id().toString()).collect(Collectors.joining(",")));
        var stored=parseIds(s.getOptionIds());StringBuilder text=new StringBuilder();
        for(int i=0;i<stored.size();i++) {
            Long id=stored.get(i);String label=available.stream().filter(o->o.id().equals(id)).map(Option::label).findFirst().orElse("This option is no longer available");
            text.append("Press ").append(i+1).append(" for ").append(label).append(". ");
        }
        if(stored.isEmpty())text.append("No matching information is available. For village visits, check that your full village location is saved in your profile. ");
        if(start+5<available.size())text.append("Press 6 for more. ");
        if(s.getPage()>0)text.append("Press 7 for the previous page. ");
        return text+navigation;
    }

    private String detail(SelfServiceCall s) {
        Long id=parseIds(s.getOptionIds()).get(0);
        if("HISTORY_DETAIL".equals(s.getState())) {
            var r=records.findByIdWithDetails(id).orElse(null);
            if(r==null || !r.getPatient().getId().equals(s.getPatientId()))return "This record is unavailable.";
            // Never reinterpret clinical advice or read a truncated treatment instruction.
            return "Visit on "+r.getVisitDate()+". Doctor "+r.getDoctor().getUser().getName()+". Recorded diagnosis: "+excerpt(r.getDiagnosis())
                    +". Recorded treatment: "+excerpt(r.getTreatment())+". Review the full record and prescriptions in your patient portal.";
        }
        if("APPOINTMENTS_DETAIL".equals(s.getState())) {
            var a=appointments.findByIdWithDetails(id).orElse(null);
            if(a==null || !a.getPatient().getId().equals(s.getPatientId()))return "This appointment is unavailable.";
            return "Doctor "+a.getDoctor().getUser().getName()+", "+a.getAppointmentDate()+" at "+a.getAppointmentTime()+" India time. Status "+a.getStatus()+".";
        }
        return villageSlots(s).stream().filter(slot->slot.getId().equals(id)).findFirst().map(SelfServiceCallService::describe).orElse("This visit is no longer available.");
    }
    private static String excerpt(String value) {if(blank(value))return "not recorded";return value.length()>350?"This text is too long to read in this call. Please view the complete text in your patient portal":value;}
    private boolean timeLimitReached(CallAttempt a) {return a.getAnsweredAt()!=null && !a.getAnsweredAt().plusSeconds(settings.getMaxDurationSeconds()).isAfter(clock.instant());}
    private static boolean blank(String s) {return s==null || s.isBlank();}
    private static String describe(DoctorAvailability s) {return "Doctor "+s.getDoctor().getUser().getName()+", "+s.getDoctor().getSpecialization().getName()+", "+s.getAvailableDate()+" at "+s.getStartTime()+" India time, "+s.getVillage()+", "+s.getTaluka()+", "+s.getDistrict()+", "+s.getState();}
    private static String fingerprint(DoctorAvailability s) {return s.getId()+":"+s.getDoctor().getId()+":"+s.getAvailableDate()+":"+s.getStartTime()+":"+s.getEndTime()+":"+s.getStatus()+":"+s.getVillage()+":"+s.getTaluka()+":"+s.getDistrict()+":"+s.getState();}
    private static List<Long> parseIds(String value) {return value==null || value.isEmpty()?List.of():Arrays.stream(value.split(",")).map(Long::valueOf).toList();}
    private static String xml(String s) {return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&apos;");}
}
