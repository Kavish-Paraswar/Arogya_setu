package com.arogya.rural.service;
import com.arogya.rural.repository.*;
import com.arogya.rural.dto.request.AdminPasswordResetRequest;
import com.arogya.rural.security.UserPrincipal;
import com.arogya.rural.exception.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
@Service @RequiredArgsConstructor
public class AccountRecoveryService {
    private final UserRepository users;
    private final PatientRepository patients;
    private final DoctorRepository doctors;
    private final PasswordEncoder encoder;
    private final VerificationService verification;
    private final NotificationRepository notifications;
    @Transactional public void reset(UserPrincipal admin,String kind,Long id,AdminPasswordResetRequest request) {
        var actor=users.findById(admin.getId()).orElseThrow();
        if(!encoder.matches(request.adminPassword(),actor.getPasswordHash())) throw new BadRequestException("Administrator password is incorrect");
        var target=kind.equals("doctors")?doctors.findById(id).orElseThrow(()->new ResourceNotFoundException("Doctor not found")).getUser():patients.findById(id).orElseThrow(()->new ResourceNotFoundException("Patient not found")).getUser();
        if(request.newPassword().getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72) throw new BadRequestException("Password exceeds 72 UTF-8 bytes");
        target.setPasswordHash(encoder.encode(request.newPassword()));target.setTokenVersion(target.getTokenVersion()+1);
        verification.audit(admin,"ACCOUNT_PASSWORD_RESET",kind,id,"Account recovery performed; sessions invalidated","","","");
        notifications.save(new com.arogya.rural.entity.Notification(target,"Account recovery","An administrator reset your password. Change it after signing in.","account"));
    }
}
