package com.arogya.rural.service;

import com.arogya.rural.entity.*;
import com.arogya.rural.enums.AppointmentStatus;
import com.arogya.rural.exception.*;
import jakarta.persistence.*;
import jakarta.persistence.criteria.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Service @Transactional(readOnly=true)
public class AdminQueryService {
    @PersistenceContext private EntityManager em;
    @org.springframework.beans.factory.annotation.Autowired private com.arogya.rural.config.ClinicTime clinicTime;
    @org.springframework.beans.factory.annotation.Autowired private com.arogya.rural.config.InsightsProperties insights;
    public static Map<String,Object> map(Object... pairs) {
        Map<String,Object> m=new LinkedHashMap<>(); for(int i=0;i<pairs.length;i+=2) m.put(pairs[i].toString(),pairs[i+1]); return m;
    }
    public Class<?> type(String kind) {
        return switch(kind) { case "doctors"->Doctor.class; case "patients"->Patient.class; case "appointments"->Appointment.class; case "schedules"->DoctorAvailability.class; case "invoices"->ConsultationInvoice.class; case "audit-logs"->AdminAuditLog.class; default->throw new ResourceNotFoundException("Unknown admin collection"); };
    }
    private Path<?> path(Path<?> root,String field) { Path<?> p=root; for(String part:field.split("\\.")) p=p.get(part); return p; }
    private List<Predicate> predicates(CriteriaBuilder cb,Root<?> r,String kind,Map<String,String> f) {
        List<Predicate> p=new ArrayList<>(); Map<String,String> fields=new LinkedHashMap<>();
        switch(kind) {
            case "doctors" -> { fields.put("verificationStatus","verificationStatus"); fields.put("accountStatus","user.accountStatus"); fields.put("specialization","specialization.name"); }
            case "patients" -> { fields.put("accountStatus","user.accountStatus"); for(String k:List.of("state","district","taluka","village")) fields.put(k,k); }
            case "appointments","schedules","invoices" -> { fields.put("doctorId","doctor.id"); if(!kind.equals("schedules")) fields.put("patientId","patient.id"); if(kind.equals("appointments")) fields.put("status","status"); if(kind.equals("invoices")) fields.put("paymentStatus","paymentStatus"); for(String k:List.of("state","district","taluka","village")) { if(kind.equals("schedules")) fields.put(k,k); } }
            case "audit-logs" -> { fields.put("action","action"); fields.put("targetType","targetType"); fields.put("adminId","admin.id"); }
        }
        for(var entry:fields.entrySet()) {
            String value=f.get(entry.getKey()); if(value==null || value.isBlank()) continue;
            Object v=value.trim(); if(entry.getValue().endsWith(".id")) v=positive(value); if(entry.getValue().equals("status")) v=AppointmentStatus.fromValue(value);
            Path<?> field=path(r,entry.getValue()); p.add(v instanceof String?cb.equal(cb.lower(field.as(String.class)),value.trim().toLowerCase(Locale.ROOT)):cb.equal(field,v));
        }
        if(kind.equals("appointments") || kind.equals("invoices")) {
            for(String key:List.of("state","district","taluka","village")) if(f.containsKey(key) && !f.get(key).isBlank()) {
                Path<?> ap=kind.equals("invoices")?r.get("appointment"):r;
                p.add(cb.equal(cb.lower(ap.get(key).as(String.class)),f.get(key).trim().toLowerCase(Locale.ROOT)));
            }
        }
        String dateField=switch(kind) {case "appointments"->"appointmentDate"; case "schedules"->"availableDate"; case "invoices"->"appointment.appointmentDate"; case "audit-logs"->"createdAt"; default->"user.createdAt";};
        boolean timestamp=dateField.endsWith("createdAt");
        if(f.containsKey("date") && !f.get("date").isBlank()) { LocalDate date=LocalDate.parse(f.get("date")); if(timestamp) { p.add(cb.greaterThanOrEqualTo(path(r,dateField).as(LocalDateTime.class),date.atStartOfDay())); p.add(cb.lessThan(path(r,dateField).as(LocalDateTime.class),date.plusDays(1).atStartOfDay())); } else p.add(cb.equal(path(r,dateField),date)); }
        LocalDate from=parseDate(f.get("from")),to=parseDate(f.get("to")); if(from!=null && to!=null && from.isAfter(to)) throw new BadRequestException("From date must precede to date");
        if(from!=null) p.add(timestamp?cb.greaterThanOrEqualTo(path(r,dateField).as(LocalDateTime.class),from.atStartOfDay()):cb.greaterThanOrEqualTo(path(r,dateField).as(LocalDate.class),from));
        if(to!=null) p.add(timestamp?cb.lessThan(path(r,dateField).as(LocalDateTime.class),to.plusDays(1).atStartOfDay()):cb.lessThanOrEqualTo(path(r,dateField).as(LocalDate.class),to));
        if(kind.equals("schedules") && "upcoming".equals(f.get("period"))) p.add(cb.greaterThanOrEqualTo(r.get("availableDate"),clinicTime.today()));
        if(kind.equals("schedules") && "past".equals(f.get("period"))) p.add(cb.lessThan(r.get("availableDate"),clinicTime.today()));
        String q=f.get("q"); if(q!=null && !q.isBlank()) {
            List<String> search=switch(kind) {case "doctors"->List.of("user.name","user.email","medicalCouncilRegistrationNumber","internalRegistrationId"); case "patients"->List.of("user.name","user.email","village","taluka"); case "invoices"->List.of("invoiceNumber","doctorProviderIdSnapshot"); case "audit-logs"->List.of("description","action","admin.name"); default->List.of("doctor.user.name");};
            String escaped=q.trim().toLowerCase(Locale.ROOT).replace("\\","\\\\").replace("%","\\%").replace("_","\\_");
            p.add(cb.or(search.stream().map(field->cb.like(cb.lower(path(r,field).as(String.class)),"%"+escaped+"%",'\\')).toArray(Predicate[]::new)));
        }
        return p;
    }
    private LocalDate parseDate(String s) { return s==null || s.isBlank()?null:LocalDate.parse(s); }
    public static long positive(String s) { try { long v=Long.parseLong(s); if(v>0) return v; } catch(NumberFormatException ignored) {} throw new BadRequestException("IDs and pagination must be positive integers"); }
    public Map<String,Object> list(String kind,Map<String,String> filters) {
        int page=(int)Math.min(positive(filters.getOrDefault("page","1")),1000000); int limit=(int)Math.min(positive(filters.getOrDefault("limit","20")),100);
        CriteriaBuilder cb=em.getCriteriaBuilder(); CriteriaQuery<Object> query=cb.createQuery(Object.class); Root<?> root=query.from(type(kind));
        if(kind.equals("doctors")) { root.fetch("user"); root.fetch("specialization"); }
        if(kind.equals("patients")) root.fetch("user");
        if(List.of("appointments","schedules","invoices").contains(kind)) { var d=root.fetch("doctor"); d.fetch("user"); d.fetch("specialization"); }
        if(List.of("appointments","invoices").contains(kind)) root.fetch("patient").fetch("user");
        if(kind.equals("invoices")) root.fetch("appointment");
        if(kind.equals("audit-logs")) root.fetch("admin");
        query.select(root).where(predicates(cb,root,kind,filters).toArray(Predicate[]::new)).orderBy(cb.desc(root.get("id")));
        List<Map<String,Object>> rows=em.createQuery(query).setFirstResult((page-1)*limit).setMaxResults(limit).getResultList().stream().map(this::row).toList();
        long total=count(kind,filters); return map("items",rows,"page",page,"limit",limit,"total",total,"totalPages",(total+limit-1)/limit);
    }
    public long count(String kind,Map<String,String> f) {
        CriteriaBuilder cb=em.getCriteriaBuilder(); CriteriaQuery<Long> q=cb.createQuery(Long.class); Root<?> r=q.from(type(kind)); q.select(cb.count(r)).where(predicates(cb,r,kind,f).toArray(Predicate[]::new)); return em.createQuery(q).getSingleResult();
    }
    public Map<String,Object> detail(String kind,Long id) {
        if(id<1) throw new BadRequestException("Invalid ID"); Object e=em.find(type(kind),id); if(e==null) throw new ResourceNotFoundException("Record not found"); Map<String,Object> m=row(e);
        if(e instanceof Doctor d) {
            m.put("documents",em.createQuery("from DoctorVerificationDocument where doctor.id=:id",DoctorVerificationDocument.class).setParameter("id",id).getResultList());
            m.put("verifiedBy",d.getVerifiedBy()==null?null:em.find(User.class,d.getVerifiedBy()).getName());
            m.put("totalSchedules",count("schedules",Map.of("doctorId",id.toString()))); m.put("upcomingSchedules",count("schedules",Map.of("doctorId",id.toString(),"period","upcoming")));
            m.put("totalMedicalRecords",em.createQuery("select count(r) from MedicalRecord r where r.doctor.id=:id",Long.class).setParameter("id",id).getSingleResult());
            m.put("futureBookedAppointments",count("appointments",Map.of("doctorId",id.toString(),"status","booked","from",clinicTime.today().toString())));
        }
        if(e instanceof Doctor || e instanceof Patient) {
            String key=e instanceof Doctor?"doctorId":"patientId"; m.put("totalAppointments",count("appointments",Map.of(key,id.toString())));
            for(String status:List.of("booked","completed","cancelled")) m.put(status+"Appointments",count("appointments",Map.of(key,id.toString(),"status",status)));
        }
        return m;
    }
    public Map<String,Object> row(Object e) {
        if(e instanceof Doctor d) return map("id",d.getId(),"name",d.getUser().getName(),"email",d.getUser().getEmail(),"createdAt",d.getUser().getCreatedAt(),"accountStatus",d.getUser().getAccountStatus(),"specialization",d.getSpecialization().getName(),"specializationId",d.getSpecialization().getId(),"qualification",d.getQualification(),"experienceYears",d.getExperienceYears(),"consultationFee",d.getConsultationFee(),"medicalCouncilName",d.getMedicalCouncilName(),"medicalCouncilRegistrationNumber",d.getMedicalCouncilRegistrationNumber(),"registrationState",d.getRegistrationState(),"registrationYear",d.getRegistrationYear(),"verificationStatus",d.getVerificationStatus(),"verificationSubmittedAt",d.getVerificationSubmittedAt(),"verifiedAt",d.getVerifiedAt(),"internalRegistrationId",d.getInternalRegistrationId(),"verificationNote",d.getVerificationNote(),"verificationSourceUrl",d.getVerificationSourceUrl(),"rejectionReason",d.getRejectionReason());
        if(e instanceof Patient p) return map("id",p.getId(),"name",p.getUser().getName(),"email",p.getUser().getEmail(),"createdAt",p.getUser().getCreatedAt(),"accountStatus",p.getUser().getAccountStatus(),"age",p.getAge(),"gender",p.getGender(),"phone",p.getPhone(),"address",p.getAddress(),"bloodGroup",p.getBloodGroup(),"state",p.getState(),"district",p.getDistrict(),"taluka",p.getTaluka(),"village",p.getVillage());
        if(e instanceof DoctorAvailability a) return map("id",a.getId(),"doctorId",a.getDoctor().getId(),"doctor",a.getDoctor().getUser().getName(),"internalRegistrationId",a.getDoctor().getInternalRegistrationId(),"verificationStatus",a.getDoctor().getVerificationStatus(),"accountStatus",a.getDoctor().getUser().getAccountStatus(),"status",a.getStatus(),"cancellationReason",a.getCancellationReason(),"date",a.getAvailableDate(),"startTime",a.getStartTime(),"endTime",a.getEndTime(),"state",a.getState(),"district",a.getDistrict(),"taluka",a.getTaluka(),"village",a.getVillage());
        if(e instanceof Appointment a) return map("id",a.getId(),"patientId",a.getPatient().getId(),"patient",a.getPatient().getUser().getName(),"doctorId",a.getDoctor().getId(),"doctor",a.getDoctor().getUser().getName(),"internalRegistrationId",a.getDoctor().getInternalRegistrationId(),"specialization",a.getDoctor().getSpecialization().getName(),"date",a.getAppointmentDate(),"time",a.getAppointmentTime(),"status",a.getStatus().getValue(),"createdAt",a.getCreatedAt(),"location",location(a));
        if(e instanceof ConsultationInvoice i) return map("id",i.getId(),"invoiceNumber",i.getInvoiceNumber(),"appointmentId",i.getAppointment().getId(),"patient",i.getPatient().getUser().getName(),"doctor",i.getDoctor().getUser().getName(),"doctorProviderIdSnapshot",i.getDoctorProviderIdSnapshot(),"medicalCouncilRegistrationNumber",i.getDoctor().getMedicalCouncilRegistrationNumber(),"specialization",i.getDoctor().getSpecialization().getName(),"date",i.getAppointment().getAppointmentDate(),"location",location(i.getAppointment()),"consultationFeeSnapshot",i.getConsultationFeeSnapshot(),"amount",i.getAmount(),"paymentStatus",i.getPaymentStatus(),"generatedAt",i.getGeneratedAt());
        if(e instanceof AdminAuditLog a) return map("id",a.getId(),"admin",a.getAdmin().getName(),"adminId",a.getAdmin().getId(),"action",a.getAction(),"targetType",a.getTargetType(),"targetId",a.getTargetId(),"description",a.getDescription(),"metadata",a.getMetadata(),"createdAt",a.getCreatedAt());
        throw new IllegalArgumentException("Unsupported row");
    }
    private String location(Appointment a) {
        if(a.getVillage()==null) return "Not recorded";
        return String.join(", ",List.of(Objects.toString(a.getVillage(),""),Objects.toString(a.getTaluka(),""),Objects.toString(a.getDistrict(),"")));

    }
    public Map<String,Object> summary(Map<String,String> f) {
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("totalPatients",count("patients",f)); result.put("activePatients",count("patients",plus(f,"accountStatus","active"))); result.put("totalDoctors",count("doctors",f));
        for(String status:List.of("pending","verified","rejected")) result.put(status+"Doctors",count("doctors",plus(f,"verificationStatus",status)));
        result.put("suspendedAccounts",count("patients",plus(f,"accountStatus","suspended"))+count("doctors",plus(f,"accountStatus","suspended")));
        for(String status:List.of("booked","completed","cancelled")) result.put(status+"Appointments",count("appointments",plus(f,"status",status)));
        result.put("upcomingSchedules",count("schedules",plus(f,"period","upcoming")));
        result.put("totalMedicalRecords",em.createQuery("select count(r) from MedicalRecord r",Long.class).getSingleResult());
        result.put("medicalRecordsInRange",medicalRecordsInRange(parseDate(f.get("from")),parseDate(f.get("to"))));
        result.put("billsGenerated",count("invoices",f));
        for(String status:List.of("paid","unpaid","waived")) {
            Map<String,String> filter=plus(f,"paymentStatus",status); result.put(status+"Bills",count("invoices",filter));
            CriteriaBuilder cb=em.getCriteriaBuilder(); CriteriaQuery<java.math.BigDecimal> q=cb.createQuery(java.math.BigDecimal.class); Root<ConsultationInvoice> r=q.from(ConsultationInvoice.class);
            q.select(cb.coalesce(cb.sum(r.<java.math.BigDecimal>get("amount")),java.math.BigDecimal.ZERO)).where(predicates(cb,r,"invoices",filter).toArray(Predicate[]::new)); result.put(status+"Amount",em.createQuery(q).getSingleResult());
        }
        result.put("totalGeneratedAmount",((java.math.BigDecimal)result.get("paidAmount")).add((java.math.BigDecimal)result.get("unpaidAmount")).add((java.math.BigDecimal)result.get("waivedAmount")));
        result.put("bySpecialization",em.createQuery("select d.specialization.name,count(d) from Doctor d group by d.specialization.name",Object[].class).getResultList().stream().map(x->map("name",x[0],"doctors",x[1])).toList());
        CriteriaBuilder cb=em.getCriteriaBuilder(); CriteriaQuery<Object[]> groups=cb.createQuery(Object[].class); Root<DoctorAvailability> schedule=groups.from(DoctorAvailability.class);
        groups.multiselect(schedule.get("village"),cb.count(schedule)).where(predicates(cb,schedule,"schedules",f).toArray(Predicate[]::new)).groupBy(schedule.get("village"));
        result.put("byVillage",em.createQuery(groups).getResultList().stream().map(x->map("village",x[0],"schedules",x[1])).toList());
        CriteriaQuery<Long> distinct=cb.createQuery(Long.class); Root<DoctorAvailability> scheduled=distinct.from(DoctorAvailability.class);
        distinct.select(cb.countDistinct(scheduled.get("doctor"))).where(predicates(cb,scheduled,"schedules",f).toArray(Predicate[]::new));
        result.put("doctorsWithSchedules",em.createQuery(distinct).getSingleResult());
        long booked=((Number)result.get("bookedAppointments")).longValue(),completed=((Number)result.get("completedAppointments")).longValue(),cancelled=((Number)result.get("cancelledAppointments")).longValue();
        long total=booked+completed+cancelled;
        result.put("completionRate",total==0?null:100.0*completed/total);
        result.put("cancellationRate",total==0?null:100.0*cancelled/total);
        result.put("rateDenominator",total);
        result.put("pendingOverSevenDays",em.createQuery("select count(d) from Doctor d where d.verificationStatus='pending' and d.verificationSubmittedAt<:cutoff",Long.class).setParameter("cutoff",LocalDateTime.now().minusDays(7)).getSingleResult());
        result.put("metricNotes","Rates use all booked/completed/cancelled appointments in the selected consultation-date range. Pending-over-seven-days is current, submitted queue age; total medical record count is all-time; medical records in range use visit dates.");
        result.put("trends",weeklyTrends());
        return result;
    }
    /** Appointments per consultation week for the last insights.dashboard.trend-weeks weeks including this one, split by status. Additive, read-only. */
    Map<String,Object> weeklyTrends() {
        int trendWeeks=insights.getDashboard().getTrendWeeks();
        LocalDate thisWeek=clinicTime.today().with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
        LocalDate start=thisWeek.minusWeeks(trendWeeks-1);
        long[] booked=new long[trendWeeks],completed=new long[trendWeeks],cancelled=new long[trendWeeks];
        List<Object[]> rows=em.createQuery("select a.appointmentDate,a.status,count(a) from Appointment a where a.appointmentDate between :from and :to group by a.appointmentDate,a.status",Object[].class)
                .setParameter("from",start).setParameter("to",thisWeek.plusDays(6)).getResultList();
        for(Object[] row:rows) {
            int week=(int)java.time.temporal.ChronoUnit.WEEKS.between(start,((LocalDate)row[0]).with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)));
            long n=((Number)row[2]).longValue();
            switch(String.valueOf(row[1])) { case "COMPLETED" -> completed[week]+=n; case "CANCELLED" -> cancelled[week]+=n; default -> booked[week]+=n; }
        }
        List<String> weeks=new ArrayList<>(); for(int i=0;i<trendWeeks;i++) weeks.add(start.plusWeeks(i).toString());
        Map<String,Object> trends=new LinkedHashMap<>();
        trends.put("weeks",weeks); trends.put("booked",booked); trends.put("completed",completed); trends.put("cancelled",cancelled);
        return trends;
    }
    private Long medicalRecordsInRange(LocalDate from,LocalDate to) {
        if(from==null && to==null) return null;
        StringBuilder jpql=new StringBuilder("select count(r) from MedicalRecord r where 1=1");
        if(from!=null) jpql.append(" and r.visitDate>=:from");
        if(to!=null) jpql.append(" and r.visitDate<=:to");
        var query=em.createQuery(jpql.toString(),Long.class);
        if(from!=null) query.setParameter("from",from);
        if(to!=null) query.setParameter("to",to);
        return query.getSingleResult();
    }
    private Map<String,String> plus(Map<String,String> f,String key,String value) { Map<String,String> copy=new HashMap<>(f); copy.put(key,value); return copy; }
}
