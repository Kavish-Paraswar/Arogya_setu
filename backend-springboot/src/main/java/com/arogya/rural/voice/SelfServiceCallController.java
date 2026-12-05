package com.arogya.rural.voice;

import com.arogya.rural.security.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/voice/self-service") @RequiredArgsConstructor
public class SelfServiceCallController {
    private final SelfServiceCallService service;
    public record Input(@NotNull @Min(0) Integer step,@NotNull @Pattern(regexp="[0-9]{0,6}") String digits) {}
    @PostMapping public ResponseEntity<SelfServiceCallService.Requested> request(@AuthenticationPrincipal UserPrincipal user) {
        return ResponseEntity.ok().header("Cache-Control","no-store").body(service.request(user));
    }
    @GetMapping("/{id}") public ResponseEntity<SelfServiceCallService.View> view(@AuthenticationPrincipal UserPrincipal user,@PathVariable Long id) {
        return ResponseEntity.ok().header("Cache-Control","no-store").body(service.view(user,id));
    }
    @PostMapping("/{id}/keypad") public ResponseEntity<SelfServiceCallService.View> keypad(@AuthenticationPrincipal UserPrincipal user,@PathVariable Long id,@Valid @RequestBody Input input) {
        return ResponseEntity.ok().header("Cache-Control","no-store").body(service.simulate(user,id,input.step(),input.digits()));
    }
}
