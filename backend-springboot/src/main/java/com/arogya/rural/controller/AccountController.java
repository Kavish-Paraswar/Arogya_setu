package com.arogya.rural.controller;
import com.arogya.rural.service.AccountService;
import com.arogya.rural.dto.request.*;
import com.arogya.rural.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import java.util.Map;
@RestController @RequestMapping("/api/account") @RequiredArgsConstructor
public class AccountController {
    private final AccountService service;
    @PatchMapping("/profile") public Object update(@AuthenticationPrincipal UserPrincipal user,@Valid @RequestBody ProfileUpdateRequest request) {return Map.of("user",service.update(user,request));}
    @PostMapping("/password") public Object password(@AuthenticationPrincipal UserPrincipal user,@Valid @RequestBody PasswordChangeRequest request) {service.changePassword(user,request);return Map.of("message","Password changed. Please log in again.");}
}
