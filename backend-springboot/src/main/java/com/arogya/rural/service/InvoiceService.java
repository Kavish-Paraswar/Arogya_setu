package com.arogya.rural.service;
import com.arogya.rural.entity.*;
import com.arogya.rural.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service @RequiredArgsConstructor
public class InvoiceService {
    private final ConsultationInvoiceRepository invoices;
    // Caller holds the appointment write lock in the completion transaction.
    @Transactional
    public void ensureInvoice(Appointment appointment) {
        if(invoices.existsByAppointmentId(appointment.getId())) return;
        Doctor doctor=appointment.getDoctor();
        if(doctor.getConsultationFee()==null) throw new com.arogya.rural.exception.BadRequestException("Doctor consultation fee is missing");
        ConsultationInvoice i=new ConsultationInvoice(); i.setAppointment(appointment); i.setDoctor(doctor); i.setPatient(appointment.getPatient());
        i.setInvoiceNumber("AR-BILL-%d-%08d".formatted(java.time.Year.now().getValue(),appointment.getId()));
        i.setDoctorProviderIdSnapshot(doctor.getInternalRegistrationId()); i.setConsultationFeeSnapshot(doctor.getConsultationFee()); i.setAmount(doctor.getConsultationFee()); invoices.save(i);
    }
}
