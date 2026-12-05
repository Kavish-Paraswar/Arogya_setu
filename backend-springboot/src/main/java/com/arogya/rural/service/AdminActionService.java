package com.arogya.rural.service;
import com.arogya.rural.entity.*;
import com.arogya.rural.repository.*;
import com.arogya.rural.security.UserPrincipal;
import com.arogya.rural.exception.*;
import jakarta.persistence.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
@Service @RequiredArgsConstructor @Transactional
public class AdminActionService {
    @PersistenceContext private EntityManager em;
    private final VerificationService verification;
    private final NotificationRepository notifications;
    public void account(UserPrincipal admin,String kind,Long id,boolean suspend,String reason) {
        if(id<1) throw new BadRequestException("Invalid ID");
        User user;
        if(kind.equals("doctors")) user=verification.lock(id).getUser();
        else if(kind.equals("patients")) { Patient p=em.find(Patient.class,id); if(p==null) throw new ResourceNotFoundException("Patient not found"); user=p.getUser(); }
        else throw new BadRequestException("Invalid account type");
        em.lock(user,LockModeType.PESSIMISTIC_WRITE); String previous=user.getAccountStatus(), next=suspend?"suspended":"active"; if(previous.equals(next)) return;
        reason=VerificationService.text(reason,2000); user.setAccountStatus(next);
        verification.audit(admin,(kind.equals("doctors")?"DOCTOR":"PATIENT")+(suspend?"_SUSPENDED":"_REACTIVATED"),kind.equals("doctors")?"doctor":"patient",id,"Account "+next,previous,next,reason);
        notifications.save(new Notification(user,"Account "+next,"Your Arogya Rural account is "+next+(reason.isBlank()?"":". "+reason),"account"));
    }
    public void payment(UserPrincipal admin,Long id,String status) {
        if(status==null || !Set.of("paid","unpaid","waived").contains(status)) throw new BadRequestException("Invalid payment status");
        ConsultationInvoice i=em.find(ConsultationInvoice.class,id,LockModeType.PESSIMISTIC_WRITE); if(i==null) throw new ResourceNotFoundException("Invoice not found");
        String previous=i.getPaymentStatus(); if(previous.equals(status)) return;
        i.setPaymentStatus(status); i.setUpdatedAt(java.time.LocalDateTime.now()); verification.audit(admin,"BILL_STATUS_UPDATED","invoice",id,"Payment status tracking updated",previous,status,"");
    }
}
