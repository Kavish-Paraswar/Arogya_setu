package com.arogya.rural.dto.request;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
public record LeaveRequest(@NotNull LocalDate from,@NotNull LocalDate to,@NotBlank @Size(max=255) String reason,boolean cancelAffectedAppointments) {}
