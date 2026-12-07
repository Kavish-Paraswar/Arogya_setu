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
    public record CallRequest(@Pattern(regexp="en|hi|mr") String language) {}
    @PostMapping public ResponseEntity<SelfServiceCallService.Requested> request(@AuthenticationPrincipal UserPrincipal user,
            @Valid @RequestBody(required=false) CallRequest body) {
        return ResponseEntity.ok().header("Cache-Control","no-store").body(service.request(user,body==null?null:body.language()));
    }
    @GetMapping("/{id}") public ResponseEntity<SelfServiceCallService.View> view(@AuthenticationPrincipal UserPrincipal user,@PathVariable Long id) {
        return ResponseEntity.ok().header("Cache-Control","no-store").body(service.view(user,id));
    }
    @PostMapping("/{id}/keypad") public ResponseEntity<SelfServiceCallService.View> keypad(@AuthenticationPrincipal UserPrincipal user,@PathVariable Long id,@Valid @RequestBody Input input) {
        return ResponseEntity.ok().header("Cache-Control","no-store").body(service.simulate(user,id,input.step(),input.digits()));
    }
}
