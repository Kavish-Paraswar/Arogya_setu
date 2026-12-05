package com.arogya.rural.repository;
import com.arogya.rural.entity.ConsultationInvoice;
import org.springframework.data.jpa.repository.*;
public interface ConsultationInvoiceRepository extends JpaRepository<ConsultationInvoice,Long>, JpaSpecificationExecutor<ConsultationInvoice> { boolean existsByAppointmentId(Long appointmentId); }
