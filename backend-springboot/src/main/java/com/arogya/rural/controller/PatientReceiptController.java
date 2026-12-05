package com.arogya.rural.controller;
import com.arogya.rural.service.PatientReceiptService;
import com.arogya.rural.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
@RestController @RequestMapping("/api/receipts") @PreAuthorize("hasRole('PATIENT')") @RequiredArgsConstructor
public class PatientReceiptController {
    private final PatientReceiptService service;
    @GetMapping public Object list(@AuthenticationPrincipal UserPrincipal user,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int limit) {return service.list(user,page,limit);}
    @GetMapping("/{id}") public Object detail(@AuthenticationPrincipal UserPrincipal user,@PathVariable Long id) {return service.detail(user,id);}
}
