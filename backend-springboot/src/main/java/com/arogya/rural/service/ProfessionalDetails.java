package com.arogya.rural.service;
import com.arogya.rural.entity.Doctor;
import com.arogya.rural.dto.request.RegisterRequest;
import com.arogya.rural.exception.BadRequestException;
import java.time.Year;
public final class ProfessionalDetails {
    private ProfessionalDetails() {}
    public static String required(String s) {
        if(s==null || s.isBlank() || s.trim().length()>255) throw new BadRequestException("Professional fields are required and must be at most 255 characters");
        return s.trim();
    }
    public static void apply(Doctor d, RegisterRequest r) {
        d.setQualification(required(r.getQualification()));
        d.setMedicalCouncilName(required(r.getMedicalCouncilName()));
        d.setMedicalCouncilRegistrationNumber(required(r.getMedicalCouncilRegistrationNumber()));
        d.setRegistrationState(required(r.getRegistrationState()));
        if(r.getExperienceYears()==null || r.getExperienceYears()<0 || r.getExperienceYears()>100) throw new BadRequestException("Experience must be 0–100 years");
        if(r.getConsultationFee()==null || r.getConsultationFee().signum()<0 || r.getConsultationFee().scale()>2 || r.getConsultationFee().precision()>10) throw new BadRequestException("A valid consultation fee is required");
        if(r.getRegistrationYear()!=null && (r.getRegistrationYear()<1900 || r.getRegistrationYear()>Year.now().getValue())) throw new BadRequestException("Invalid registration year");
        d.setExperienceYears(r.getExperienceYears()); d.setConsultationFee(r.getConsultationFee()); d.setRegistrationYear(r.getRegistrationYear());
    }
    public static void validate(Doctor d) {
        required(d.getQualification()); required(d.getMedicalCouncilName()); required(d.getMedicalCouncilRegistrationNumber()); required(d.getRegistrationState());
        if(d.getSpecialization()==null || d.getExperienceYears()==null || d.getConsultationFee()==null) throw new BadRequestException("Professional details are incomplete");
    }
}
