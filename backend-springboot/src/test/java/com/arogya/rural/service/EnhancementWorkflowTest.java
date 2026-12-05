package com.arogya.rural.service;
import com.arogya.rural.entity.*;
import com.arogya.rural.repository.*;
import com.arogya.rural.dto.request.*;
import com.arogya.rural.enums.*;
import com.arogya.rural.security.*;
import com.arogya.rural.exception.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:enhancement_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1","app.auth.rate-limit=100"})
@AutoConfigureMockMvc @ActiveProfiles("test") @Transactional @DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_CLASS)
class EnhancementWorkflowTest {
 @Autowired UserRepository users; @Autowired PatientRepository patients; @Autowired DoctorRepository doctors; @Autowired SpecializationRepository specializations;
 @Autowired AppointmentRepository appointmentRepo; @Autowired DoctorAvailabilityRepository slots; @Autowired NotificationRepository notifications;
 @Autowired AppointmentService appointments; @Autowired AvailabilityService availability; @Autowired AccountService accounts; @Autowired DoctorLeaveService leave;
 @Autowired NotificationService notificationService; @Autowired PatientReceiptService receipts; @Autowired ConsultationInvoiceRepository invoices;
 @Autowired JwtService jwt; @Autowired PasswordEncoder encoder; @Autowired MockMvc mvc;
 UserPrincipal provider,person; Doctor doctor; Patient patient;
 @BeforeEach void fixture(){
  String suffix=UUID.randomUUID().toString();
  User d=users.save(new User("DEMO doctor","d"+suffix+"@example.invalid",encoder.encode("DemoPassword123!"),Role.DOCTOR));
  doctor=new Doctor(d,specializations.save(new Specialization("DEMO "+suffix)));doctor.setVerificationStatus("verified");doctor.setConsultationFee(new BigDecimal("300"));doctor=doctors.save(doctor);provider=new UserPrincipal(d);
  User p=users.save(new User("DEMO patient","p"+suffix+"@example.invalid",encoder.encode("DemoPassword123!"),Role.PATIENT));patient=new Patient(p);patient.setVillage("Mundikota");patient=patients.save(patient);person=new UserPrincipal(p);
 }
 CreateAvailabilityRequest slot(int hour){var r=new CreateAvailabilityRequest();r.setAvailableDate(LocalDate.now().plusDays(2));r.setStartTime(LocalTime.of(hour,0));r.setEndTime(LocalTime.of(hour,30));r.setState("Maharashtra");r.setDistrict("Gondia");r.setTaluka("Tirora");r.setVillage("Mundikota");return r;}
 CreateAppointmentRequest booking(int hour){var r=new CreateAppointmentRequest();r.setDoctorId(doctor.getId());r.setAppointmentDate(slot(hour).getAvailableDate());r.setAppointmentTime(slot(hour).getStartTime());return r;}
 String token(){return "Bearer "+jwt.generateToken(users.findById(person.getId()).orElseThrow());}
 @Test void passwordChangeInvalidatesOldSessions()throws Exception{
  String old=token();accounts.changePassword(person,new PasswordChangeRequest("DemoPassword123!","NewPassword123!"));
  mvc.perform(get("/api/auth/me").header("Authorization",old)).andExpect(status().isUnauthorized());
  assertThat(encoder.matches("NewPassword123!",users.findById(person.getId()).orElseThrow().getPasswordHash())).isTrue();
 }
 @Test void incorrectCurrentPasswordIsRejected(){assertThatThrownBy(()->accounts.changePassword(person,new PasswordChangeRequest("wrong","NewPassword123!"))).isInstanceOf(BadRequestException.class);}
 @Test void malformedTokenControlledAndStaleTokenDoesNotBlockLogin()throws Exception{
  mvc.perform(get("/api/auth/me").header("Authorization","Bearer broken")).andExpect(status().isUnauthorized());
  mvc.perform(post("/api/auth/login").header("Authorization","Bearer broken").contentType("application/json").content("{\"email\":\"missing@example.invalid\",\"password\":\"wrong\"}")).andExpect(status().isUnauthorized());
 }
 @Test void validationReturnsFieldErrors()throws Exception {mvc.perform(post("/api/auth/register").contentType("application/json").content("{}")).andExpect(status().isBadRequest()).andExpect(jsonPath("code").value("VALIDATION_ERROR")).andExpect(jsonPath("fieldErrors.email").exists());}
 @Test void profileUpdatesAreAllowlistedAndKeepLocationHistory()throws Exception{
  availability.createAvailability(provider,slot(10));Long id=appointments.bookAppointment(person,booking(10)).getId();
  mvc.perform(patch("/api/account/profile").header("Authorization",token()).contentType("application/json").content("{\"name\":\"Updated patient\",\"role\":\"admin\",\"state\":\"Maharashtra\",\"district\":\"Gondia\",\"taluka\":\"Tirora\",\"village\":\"Different village\"}")).andExpect(status().isOk());
  assertThat(users.findById(person.getId()).orElseThrow().getRole()).isEqualTo(Role.PATIENT);assertThat(appointmentRepo.findById(id).orElseThrow().getVillage()).isEqualTo("Mundikota");
 }
 @Test void cancellationReleasesSlotAndPreservesHistory(){availability.createAvailability(provider,slot(10));Long id=appointments.bookAppointment(person,booking(10)).getId();var update=new UpdateAppointmentRequest();update.setStatus("cancelled");appointments.updateAppointment(person,id,update);assertThat(appointments.bookAppointment(person,booking(10)).getId()).isNotEqualTo(id);assertThat(appointmentRepo.findById(id)).isPresent();}
 @Test void failedReschedulePreservesOriginal(){availability.createAvailability(provider,slot(10));availability.createAvailability(provider,slot(11));Long original=appointments.bookAppointment(person,booking(10)).getId();appointments.bookAppointment(person,booking(11));var r=new UpdateAppointmentRequest();r.setAppointmentTime(LocalTime.of(11,0));assertThatThrownBy(()->appointments.updateAppointment(person,original,r)).isInstanceOf(ConflictException.class);assertThat(appointmentRepo.findById(original).orElseThrow().getAppointmentTime()).isEqualTo(LocalTime.of(10,0));}
 @Test void rescheduleReleasesOldSlot(){availability.createAvailability(provider,slot(10));availability.createAvailability(provider,slot(11));Long id=appointments.bookAppointment(person,booking(10)).getId();var r=new UpdateAppointmentRequest();r.setAppointmentTime(LocalTime.of(11,0));appointments.updateAppointment(person,id,r);assertThat(appointments.bookAppointment(person,booking(10)).getId()).isNotEqualTo(id);}
 @Test void pastTimeRejected(){var r=booking(10);r.setAppointmentDate(LocalDate.now().minusDays(1));assertThatThrownBy(()->appointments.bookAppointment(person,r)).isInstanceOf(BadRequestException.class);}
 @Test void leaveNeedsExplicitBookingDecisionAndIsIdempotent(){availability.createAvailability(provider,slot(10));appointments.bookAppointment(person,booking(10));var date=slot(10).getAvailableDate();assertThatThrownBy(()->leave.apply(provider,new LeaveRequest(date,date,"DEMO leave",false))).isInstanceOf(ConflictException.class);leave.apply(provider,new LeaveRequest(date,date,"DEMO leave",true));long count=notifications.count();leave.apply(provider,new LeaveRequest(date,date,"DEMO leave",true));assertThat(notifications.count()).isEqualTo(count);assertThatThrownBy(()->appointments.bookAppointment(person,booking(10))).isInstanceOf(ConflictException.class);assertThatThrownBy(()->availability.createAvailability(provider,slot(11))).isInstanceOf(ConflictException.class);}
 @Test void notificationsAreScopedAndMarkAllIsIdempotent(){notifications.save(new Notification(patient.getUser(),"DEMO","demo","account"));notifications.save(new Notification(doctor.getUser(),"DEMO","demo","account"));assertThat(notificationService.unread(person)).isEqualTo(1);notificationService.readAll(person);notificationService.readAll(person);assertThat(notificationService.unread(person)).isZero();assertThat(notificationService.unread(provider)).isEqualTo(1);}
 @Test void receiptsCannotBeReadByAnotherPatient(){availability.createAvailability(provider,slot(10));Long id=appointments.bookAppointment(person,booking(10)).getId();var r=new UpdateAppointmentRequest();r.setStatus("completed");appointments.updateAppointment(provider,id,r);Long invoice=invoices.findAll().get(0).getId();assertThat(receipts.detail(person,invoice)).isNotNull();User other=users.save(new User("Other","other"+UUID.randomUUID()+"@example.invalid","hash",Role.PATIENT));assertThatThrownBy(()->receipts.detail(new UserPrincipal(other),invoice)).isInstanceOf(ResourceNotFoundException.class);}
 @Test @Transactional(propagation=Propagation.NOT_SUPPORTED) void concurrentBookingsHaveExactlyOneWinner()throws Exception{
  availability.createAvailability(provider,slot(10));ExecutorService pool=Executors.newFixedThreadPool(2);CountDownLatch start=new CountDownLatch(1);
  try {Callable<Boolean> attempt=()->{start.await();try{appointments.bookAppointment(person,booking(10));return true;}catch(ConflictException|org.springframework.dao.DataIntegrityViolationException e){return false;}};
   var first=pool.submit(attempt);var second=pool.submit(attempt);start.countDown();int winners=(first.get(15,TimeUnit.SECONDS)?1:0)+(second.get(15,TimeUnit.SECONDS)?1:0);assertThat(winners).isEqualTo(1);
  } finally{pool.shutdownNow();}
 }
 @Test void rateLimitReturns429WithoutTrustingForwardedHeader()throws Exception{
  var filter=new AuthRateLimitFilter();org.springframework.test.util.ReflectionTestUtils.setField(filter,"limit",2);
  for(int i=0;i<3;i++){var request=new org.springframework.mock.web.MockHttpServletRequest("POST","/api/auth/login");request.setServletPath("/api/auth/login");request.setRemoteAddr("127.0.0.1");request.addHeader("X-Forwarded-For","random-"+i);var response=new org.springframework.mock.web.MockHttpServletResponse();filter.doFilter(request,response,new org.springframework.mock.web.MockFilterChain());assertThat(response.getStatus()).isEqualTo(i==2?429:200);}
 }
 @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
 @Test void databaseConstraintRejectsDuplicateAndNullActiveMarkerEvenWithoutService(){
  availability.createAvailability(provider,slot(10));Long id=appointments.bookAppointment(person,booking(10)).getId();
  assertThatThrownBy(()->jdbc.update("insert into appointments(patient_id,doctor_id,appointment_date,appointment_time,status,active_slot_marker) select patient_id,doctor_id,appointment_date,appointment_time,status,active_slot_marker from appointments where id=?",id)).isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
  assertThatThrownBy(()->jdbc.update("update appointments set active_slot_marker=null where id=?",id)).isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
 }

 @Test void nameOnlyProfilePatchPreservesUnspecifiedPatientFields(){
  patient.setAge(42);patients.saveAndFlush(patient);
  var request=new ProfileUpdateRequest();request.setName("Updated fictional patient");accounts.update(person,request);
  assertThat(patients.findById(patient.getId()).orElseThrow().getAge()).isEqualTo(42);
  request.setAge(null);accounts.update(person,request);
  assertThat(patients.findById(patient.getId()).orElseThrow().getAge()).isNull();
 }

}
