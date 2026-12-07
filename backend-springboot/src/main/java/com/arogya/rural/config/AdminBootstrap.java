package com.arogya.rural.config;
import com.arogya.rural.entity.*;
import com.arogya.rural.enums.Role;
import com.arogya.rural.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
/** Explicit local bootstrap only. Never enabled by the normal application profile. */
@Component @Profile("bootstrap-admin") @RequiredArgsConstructor
public class AdminBootstrap implements CommandLineRunner {
    private final UserRepository users;
    private final DoctorRepository doctors;
    private final SpecializationRepository specializations;
    private final PasswordEncoder encoder;
    @Override @Transactional public void run(String... args) {
        String email=System.getenv("BOOTSTRAP_ADMIN_EMAIL"), password=System.getenv("BOOTSTRAP_ADMIN_PASSWORD");
        String problem = email==null ? "BOOTSTRAP_ADMIN_EMAIL is not set"
                : email.isBlank() ? "BOOTSTRAP_ADMIN_EMAIL is empty"
                : password==null ? "BOOTSTRAP_ADMIN_PASSWORD is not set"
                : password.length()<12 ? "BOOTSTRAP_ADMIN_PASSWORD has "+password.length()+" characters; at least 12 are required"
                : null;
        if(problem!=null) {
            // Report only variable names, never values, so a typo in a key name is visible in the logs.
            var present=System.getenv().keySet().stream().filter(k->k.toUpperCase().contains("BOOTSTRAP")).sorted().toList();
            System.err.println("WARNING: Admin bootstrap skipped: "+problem+". BOOTSTRAP variables present: "+present
                    +". The application keeps running; fix the variable and redeploy to create the administrator.");
            return;
        }
        User admin=users.findByEmailIgnoreCase(email.trim()).orElseGet(()->users.save(new User("Administrator",email.trim().toLowerCase(),encoder.encode(password),Role.ADMIN)));
        if(admin.getRole()!=Role.ADMIN) throw new IllegalStateException("Existing account is not an administrator; bootstrap will not elevate it");
        if("true".equalsIgnoreCase(System.getenv("BOOTSTRAP_DEMO_DOCTOR"))) {
            String demoPassword=System.getenv("BOOTSTRAP_DEMO_PASSWORD");
            if(demoPassword==null || demoPassword.length()<12) throw new IllegalArgumentException("Set BOOTSTRAP_DEMO_PASSWORD of at least 12 characters");
            if(!users.existsByEmailIgnoreCase("demo-doctor@example.invalid")) {
                User u=users.save(new User("Dr DEMO — Fictional", "demo-doctor@example.invalid",encoder.encode(demoPassword),Role.DOCTOR));
                Specialization s=specializations.findByNameIgnoreCase("General Medicine").orElseGet(()->specializations.save(new Specialization("General Medicine")));
                Doctor d=new Doctor(u,s);d.setQualification("DEMO MBBS");d.setExperienceYears(5);d.setConsultationFee(new java.math.BigDecimal("300.00"));d.setMedicalCouncilName("FICTIONAL DEMO Council");d.setMedicalCouncilRegistrationNumber("DEMO-NOT-A-LICENCE-001");d.setRegistrationState("Maharashtra");d.setVerificationStatus("verified");d.setVerifiedAt(java.time.LocalDateTime.now());d.setVerifiedBy(admin.getId());d.setVerificationNote("Fictional demonstration seed; not a licensed medical credential");doctors.saveAndFlush(d);d.setInternalRegistrationId("AR-DR-%d-%06d".formatted(java.time.Year.now().getValue(),d.getId()));
            }
        }
        System.out.println("Controlled admin bootstrap complete. Existing credentials were not changed.");
    }
}
