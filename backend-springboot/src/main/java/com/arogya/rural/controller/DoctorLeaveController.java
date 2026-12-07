package com.arogya.rural.controller;
import com.arogya.rural.service.DoctorLeaveService;
import com.arogya.rural.dto.request.LeaveRequest;
import com.arogya.rural.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
@RestController @RequestMapping("/api/doctor-leave") @PreAuthorize("hasRole('DOCTOR')") @RequiredArgsConstructor
public class DoctorLeaveController {
    private final DoctorLeaveService service;
    @PostMapping("/preview") public Object preview(@AuthenticationPrincipal UserPrincipal user,@Valid @RequestBody LeaveRequest request) {return service.preview(user,request);}
    @PostMapping public Object apply(@AuthenticationPrincipal UserPrincipal user,@Valid @RequestBody LeaveRequest request) {return service.apply(user,request);}
}
