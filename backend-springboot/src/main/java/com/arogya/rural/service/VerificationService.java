package com.arogya.rural.service;

import com.arogya.rural.entity.*;
import com.arogya.rural.repository.*;
import com.arogya.rural.dto.request.RegisterRequest;
import com.arogya.rural.exception.*;
import com.arogya.rural.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import java.time.LocalDateTime;
import java.util.*;

@Service @RequiredArgsConstructor @Transactional
public class VerificationService {
    private final DoctorRepository doctors;
    private final SpecializationRepository specializations;
    private final DoctorVerificationDocumentRepository documents;
    private final UserRepository users;
    private final AdminAuditLogRepository audits;
    private final NotificationRepository notifications;
    public java.util.List<Specialization> specializationOptions() { return specializations.findAllOrdered(); }
    public Doctor own(UserPrincipal user) {
        return doctors.findByUserIdWithDetails(user.getId()).orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
    }
    public Doctor lock(Long id) {
        if(id==null || id<1) throw new BadRequestException("Invalid doctor ID");
        return doctors.lockById(id).orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
    }
    public void editable(Doctor doctor) {
        if("verified".equals(doctor.getVerificationStatus())) throw new ConflictException("Approved professional details and documents cannot be changed");
    }
    public void update(UserPrincipal user, RegisterRequest r) {
        Doctor d=lock(own(user).getId()); editable(d); ProfessionalDetails.apply(d,r);
        if(r.getSpecializationId()!=null) d.setSpecialization(specializations.findById(r.getSpecializationId()).orElseThrow(() -> new BadRequestException("Invalid specialization")));
        if(doctors.existsByMedicalCouncilNameIgnoreCaseAndMedicalCouncilRegistrationNumberIgnoreCaseAndIdNot(d.getMedicalCouncilName(),d.getMedicalCouncilRegistrationNumber(),d.getId())) throw new ConflictException("Medical council and registration number already registered");
        d.setVerificationSubmittedAt(null);
    }
    public void submit(UserPrincipal user) {
        Doctor d=lock(own(user).getId()); editable(d); ready(d);
        d.setVerificationStatus("pending"); d.setVerificationSubmittedAt(LocalDateTime.now()); d.setRejectionReason(null);
    }
    private void ready(Doctor d) {
        ProfessionalDetails.validate(d);
        if(!documents.existsByDoctorIdAndDocumentType(d.getId(),"registration")) throw new BadRequestException("Medical registration certificate is required");
    }
    public void review(UserPrincipal admin, Long id, boolean approve, Map<String,String> body) {
        Doctor d=lock(id);
        if(approve && "verified".equals(d.getVerificationStatus())) return;
        if(!"pending".equals(d.getVerificationStatus())) throw new ConflictException("Only pending submissions may be reviewed");
        String reason=text(body.get("reason"),2000);
        if(!approve && reason.isBlank()) throw new BadRequestException("A rejection reason is required");
        String previous=d.getVerificationStatus();
        if(approve) {
            ready(d);
            d.setVerificationStatus("verified"); d.setVerifiedAt(LocalDateTime.now()); d.setVerifiedBy(admin.getId());
            if(d.getInternalRegistrationId()==null) d.setInternalRegistrationId("AR-DR-%d-%06d".formatted(java.time.Year.now().getValue(),d.getId()));
            d.setVerificationNote(text(body.get("verificationNote"),2000));
            String url=text(body.get("verificationSourceUrl"),255);
            if(!url.isBlank() && !url.matches("https?://.+")) throw new BadRequestException("Reference URL must use HTTP or HTTPS");
            d.setVerificationSourceUrl(url); d.setRejectionReason(null);
        } else { d.setVerificationStatus("rejected"); d.setRejectionReason(reason); }
        audit(admin,approve?"DOCTOR_VERIFIED":"DOCTOR_REJECTED","doctor",id,approve?"Professional submission approved":"Professional submission rejected",previous,d.getVerificationStatus(),reason);
        notifications.save(new Notification(d.getUser(),approve?"Doctor verified":"Verification rejected",approve?"Your Arogya Rural doctor account has been verified. Your Provider ID is "+d.getInternalRegistrationId():reason,"verification"));
    }
    public void audit(UserPrincipal admin,String action,String type,Long id,String description,String previous,String next,String reason) {
        AdminAuditLog log=new AdminAuditLog(); log.setAdmin(users.getReferenceById(admin.getId())); log.setAction(action); log.setTargetType(type); log.setTargetId(id); log.setDescription(description);
        try { log.setMetadata(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(Map.of("previousStatus",Objects.toString(previous,""),"newStatus",Objects.toString(next,""),"reason",Objects.toString(reason,"")))); }
        catch(Exception e) { throw new IllegalStateException(e); }
        audits.save(log);
    }
    public static String text(String value,int max) {
        String s=value==null?"":value.trim(); if(s.length()>max) throw new BadRequestException("Text exceeds "+max+" characters"); return s;
    }
}
