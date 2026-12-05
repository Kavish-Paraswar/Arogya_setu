package com.arogya.rural.service;
import com.arogya.rural.repository.*;
import com.arogya.rural.security.UserPrincipal;
import com.arogya.rural.exception.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class PatientReceiptService {
    private final PatientRepository patients;
    private final ConsultationInvoiceRepository invoices;
    private final AdminQueryService queries;
    public Object list(UserPrincipal user,int page,int limit) {
        var patient=patients.findByUserId(user.getId()).orElseThrow(()->new ResourceNotFoundException("Patient not found"));
        return queries.list("invoices",java.util.Map.of("patientId",patient.getId().toString(),"page",Integer.toString(page),"limit",Integer.toString(limit)));
    }
    public Object detail(UserPrincipal user,Long id) {
        var invoice=invoices.findById(id).orElseThrow(()->new ResourceNotFoundException("Receipt not found"));
        if(!invoice.getPatient().getUser().getId().equals(user.getId())) throw new ResourceNotFoundException("Receipt not found");
        return queries.row(invoice);
    }
}
