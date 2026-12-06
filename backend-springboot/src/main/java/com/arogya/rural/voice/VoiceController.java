package com.arogya.rural.voice;

import com.arogya.rural.security.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController @RequestMapping("/api/voice") @RequiredArgsConstructor
public class VoiceController {
    private final VoicePreferenceService preferences;
    private final VoicePortalService portal;
    private final VoiceInteractionService interaction;
    private final VoiceWorkflow workflow;
    private final VoiceConversationService conversations;
    private final VoiceDashboardService dashboard;
    @PostMapping("/attempts/{id}/conversation-session") public VoiceConversationService.Issued conversation(@AuthenticationPrincipal UserPrincipal u,@PathVariable Long id) {return conversations.simulate(u,id);}
    @GetMapping("/proposals") public Object proposals(@AuthenticationPrincipal UserPrincipal u) {return conversations.pending(u);}
    @PostMapping("/proposals/{id}/confirm") public Object confirmProposal(@AuthenticationPrincipal UserPrincipal u,@PathVariable String id) {return conversations.confirm(u,id);}
    public record Action(@NotBlank @Size(max=500) String value) {}
    public record Enable(boolean enabled) {}
    public record Assignment(@NotNull Long userId) {}
    @GetMapping("/preferences") public VoicePreference preferences(@AuthenticationPrincipal UserPrincipal u) {return preferences.get(u);}
    @PutMapping("/preferences") public VoicePreference save(@AuthenticationPrincipal UserPrincipal u,@Valid @RequestBody VoicePreferenceService.Update r) {return preferences.update(u,r);}
    @PostMapping("/preferences/simulate-verification") public VoicePreference simulateVerification(@AuthenticationPrincipal UserPrincipal u) {return preferences.simulateVerification(u);}
    @PostMapping("/patients/{id}/verify") public void verify(@AuthenticationPrincipal UserPrincipal u,@PathVariable Long id,@Valid @RequestBody Action a) {preferences.verifyByAdmin(u,id,a.value());}
    @GetMapping("/dashboard") public Map<String,Object> dashboard(@AuthenticationPrincipal UserPrincipal u) {return dashboard.dashboard(u);}
    @GetMapping public Map<String,Object> overview(@AuthenticationPrincipal UserPrincipal u,@RequestParam(defaultValue="0") int page) {return portal.overview(u,page);}
    @GetMapping(value="/export",produces="text/csv") public org.springframework.http.ResponseEntity<String> export(@AuthenticationPrincipal UserPrincipal u) {return org.springframework.http.ResponseEntity.ok().header("Content-Disposition","attachment; filename=voice-metrics.csv").body(portal.export(u));}
    @PostMapping("/patients/{id}/review-suppression") public void suppression(@AuthenticationPrincipal UserPrincipal u,@PathVariable Long id,@Valid @RequestBody Action a) {portal.reviewSuppression(u,id,a.value());}
    @PostMapping("/callbacks/{id}/assign") public void assign(@AuthenticationPrincipal UserPrincipal u,@PathVariable Long id,@Valid @RequestBody Assignment a) {portal.assign(u,id,a.userId());}
    @PostMapping("/control") public void control(@AuthenticationPrincipal UserPrincipal u,@RequestBody Enable e) {portal.toggle(u,e.enabled());}
    @PostMapping("/jobs/{id}/cancel") public void cancel(@AuthenticationPrincipal UserPrincipal u,@PathVariable Long id) {portal.cancel(u,id);}
    @PostMapping("/jobs/{id}/retry") public void retry(@AuthenticationPrincipal UserPrincipal u,@PathVariable Long id) {portal.retry(u,id);}
    @PostMapping("/attempts/{id}/simulate") public void simulate(@AuthenticationPrincipal UserPrincipal u,@PathVariable Long id,@Valid @RequestBody Action a) {interaction.simulate(u,id,a.value());}
    @PostMapping("/callbacks/{id}/resolve") public void resolve(@AuthenticationPrincipal UserPrincipal u,@PathVariable Long id,@Valid @RequestBody Action a) {portal.resolve(u,id,a.value());}
    @PostMapping("/followups/{id}/status") public void followup(@AuthenticationPrincipal UserPrincipal u,@PathVariable Long id,@Valid @RequestBody Action a) {workflow.finishFollowup(u,id,a.value());}
}
