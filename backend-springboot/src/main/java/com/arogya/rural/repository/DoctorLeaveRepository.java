package com.arogya.rural.repository;
import com.arogya.rural.entity.DoctorLeave;
import org.springframework.data.jpa.repository.*;
import java.time.LocalDate;
public interface DoctorLeaveRepository extends JpaRepository<DoctorLeave,Long> {
    java.util.Optional<DoctorLeave> findByDoctorIdAndFromDateAndToDate(Long doctorId,LocalDate from,LocalDate to);
    @Query("select count(l)>0 from DoctorLeave l where l.doctor.id=:id and l.fromDate<=:date and l.toDate>=:date")
    boolean covers(Long id,LocalDate date);
}
