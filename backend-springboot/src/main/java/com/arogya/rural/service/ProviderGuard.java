package com.arogya.rural.service;
import com.arogya.rural.entity.Doctor;
import org.springframework.security.access.AccessDeniedException;
public final class ProviderGuard {
    private ProviderGuard() {}
    public static void requireActive(Doctor doctor) {
        if (!"verified".equals(doctor.getVerificationStatus()) || !"active".equals(doctor.getUser().getAccountStatus()))
            throw new AccessDeniedException("Doctor must be verified and active for practice operations");
    }
}
