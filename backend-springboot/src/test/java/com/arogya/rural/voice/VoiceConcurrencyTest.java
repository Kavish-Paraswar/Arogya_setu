package com.arogya.rural.voice;

import com.arogya.rural.entity.*;
import com.arogya.rural.enums.Role;
import com.arogya.rural.repository.*;
import com.arogya.rural.security.UserPrincipal;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:voice_concurrency;MODE=MySQL;DB_CLOSE_DELAY=-1","voice.calling-enabled=true","voice.simulation-enabled=true","voice.deployment=development","voice.initial-delay-milliseconds=3600000"})
@ActiveProfiles("test") @DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_CLASS)
class VoiceConcurrencyTest {
    @DynamicPropertySource static void database(DynamicPropertyRegistry p) {
        String url=System.getenv("VOICE_TEST_MYSQL_URL");
        if(url!=null) {
            if(!url.equals("jdbc:mysql://127.0.0.1:13307/voice_agent_test?serverTimezone=UTC")) throw new IllegalStateException("Unsafe test database");
            p.add("spring.datasource.url",()->url.replace("/voice_agent_test?","/voice_agent_concurrency_test?"));
            p.add("spring.datasource.driver-class-name",()->"com.mysql.cj.jdbc.Driver");p.add("spring.datasource.username",()->"root");p.add("spring.datasource.password",()->"");
        }
    }
    @TestConfiguration static class TimeConfig { @Bean @Primary Clock fixedVoiceClock() {return Clock.fixed(Instant.parse("2027-02-01T10:00:00Z"),ZoneOffset.UTC);} }
    @Autowired VoicePreferenceService preferences;
    @Autowired VoiceWorkflow workflow;
    @Autowired VoiceDispatchService dispatch;
    @Autowired VoiceControlRepository controls;
    @Autowired CallJobRepository jobs;
    @Autowired CallAttemptRepository attempts;
    @Autowired FollowUpTaskRepository followups;
    @Autowired UserRepository users;
    @Autowired PatientRepository patients;
    @Autowired DoctorRepository doctors;
    @Autowired SpecializationRepository specializations;
    @Autowired PlatformTransactionManager manager;
    @Autowired SelfServiceCallService selfService;
    @Autowired SelfServiceCallRepository selfSessions;
    @Autowired AppointmentRepository appointments;
    @Autowired DoctorAvailabilityRepository slots;
    @Autowired VoiceWorker worker;
    Long patientId,doctorId,actor;
    @BeforeEach void setup() {
        new TransactionTemplate(manager).executeWithoutResult(tx->{
            selfSessions.deleteAll();attempts.deleteAll();jobs.deleteAll();followups.deleteAll();appointments.deleteAll();controls.deleteAll();controls.flush();
            var c=new VoiceControl();c.setId(1L);c.setEnabled(true);controls.save(c);
            var u=users.save(new User("Test",UUID.randomUUID()+"@example.test","unused",Role.PATIENT));patientId=patients.save(new Patient(u)).getId();
            preferences.update(new UserPrincipal(u),new VoicePreferenceService.Update("+919876543210","en","UTC",LocalTime.of(9,0),LocalTime.of(18,0),true));preferences.simulateVerification(new UserPrincipal(u));
            var du=users.save(new User("Doctor",UUID.randomUUID()+"@example.test","unused",Role.DOCTOR));actor=du.getId();
            var d=new Doctor(du,specializations.save(new Specialization("Test")));d.setVerificationStatus("verified");doctorId=doctors.save(d).getId();
        });
    }
    @Test void concurrentWorkersClaimOneJobOnce() throws Exception {
        workflow.createFollowup(patientId,doctorId,actor,LocalDate.of(2027,2,1),"Approved follow-up");
        ExecutorService pool=Executors.newFixedThreadPool(4);CountDownLatch start=new CountDownLatch(1);
        try {
            List<Future<Optional<VoiceDispatchService.Dispatch>>> results=new ArrayList<>();
            for(int i=0;i<4;i++) results.add(pool.submit(()->{start.await();return dispatch.claim();}));
            start.countDown();int claimed=0;for(var future:results) if(future.get(20,TimeUnit.SECONDS).isPresent())claimed++;
            assertThat(claimed).isEqualTo(1);assertThat(attempts.count()).isEqualTo(1);
            assertThat(controls.findById(1L).orElseThrow().getReservedToday()).isEqualTo(1);
        } finally {pool.shutdownNow();}
    }
    @Test void twoVerifiedCallsCompetingForOneSlotCreateExactlyOneAppointment() throws Exception {
        var principals=new TransactionTemplate(manager).execute(tx->{
            var first=patients.findByIdWithUser(patientId).orElseThrow();
            var u=users.save(new User("Second patient",UUID.randomUUID()+"@example.test","unused",Role.PATIENT));
            var second=patients.save(new Patient(u));
            for(var patient:List.of(first,second)) {patient.setState("Test State");patient.setDistrict("Test District");patient.setTaluka("Test Taluka");patient.setVillage("Test Village");}
            var principal=new UserPrincipal(u);
            preferences.update(principal,new VoicePreferenceService.Update("+14155552671","en","UTC",LocalTime.of(9,0),LocalTime.of(18,0),true));preferences.simulateVerification(principal);
            var slot=new DoctorAvailability();slot.setDoctor(doctors.findById(doctorId).orElseThrow());slot.setAvailableDate(LocalDate.of(2027,2,4));slot.setStartTime(LocalTime.of(10,0));slot.setEndTime(LocalTime.of(10,30));
            slot.setState("Test State");slot.setDistrict("Test District");slot.setTaluka("Test Taluka");slot.setVillage("Test Village");slots.save(slot);
            return List.of(new UserPrincipal(first.getUser()),principal);
        });
        var first=selfService.request(principals.get(0));var second=selfService.request(principals.get(1));worker.tick();worker.tick();
        var requested=List.of(first,second);
        for(int i=0;i<2;i++) {
            var user=principals.get(i);var call=requested.get(i);
            selfService.simulate(user,call.jobId(),0,call.verificationCode());
            selfService.simulate(user,call.jobId(),1,"2");selfService.simulate(user,call.jobId(),2,"1");
        }
        ExecutorService pool=Executors.newFixedThreadPool(2);CountDownLatch start=new CountDownLatch(1);
        try {
            var f1=pool.submit(()->{start.await();return selfService.simulate(principals.get(0),first.jobId(),3,"1");});
            var f2=pool.submit(()->{start.await();return selfService.simulate(principals.get(1),second.jobId(),3,"1");});start.countDown();
            assertThat(List.of(f1.get(20,TimeUnit.SECONDS).state(),f2.get(20,TimeUnit.SECONDS).state())).containsExactlyInAnyOrder("BOOKED","SLOT_UNAVAILABLE");
            assertThat(appointments.count()).isEqualTo(1);
        } finally {pool.shutdownNow();}
    }
    @Test void rollbackDoesNotLeaveOrphanFollowupOrDispatchJob() {
        assertThatThrownBy(()->new TransactionTemplate(manager).executeWithoutResult(tx->{
            workflow.createFollowup(patientId,doctorId,actor,LocalDate.of(2027,2,1),"Approved follow-up");
            throw new IllegalStateException("synthetic rollback");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(jobs.count()).isZero();assertThat(followups.count()).isZero();
    }
    @Test void oldWorkerCannotDispatchAfterFenceChanges() {
        workflow.createFollowup(patientId,doctorId,actor,LocalDate.of(2027,2,1),"Approved follow-up");
        var dispatchRequest=dispatch.claim().orElseThrow();
        new TransactionTemplate(manager).executeWithoutResult(tx->{var j=jobs.findById(dispatchRequest.jobId()).orElseThrow();j.setLeaseToken("new-owner");});
        assertThat(dispatch.recheck(dispatchRequest)).isFalse();
    }
}
