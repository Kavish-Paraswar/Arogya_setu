package com.arogya.rural.dto.request;
import jakarta.validation.constraints.*;
public record AdminPasswordResetRequest(@NotBlank String adminPassword,@NotBlank @Size(min=10,max=72) String newPassword) {}
