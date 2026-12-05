package com.arogya.rural.voice;

import com.twilio.security.RequestValidator;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController @RequestMapping("/api/webhooks/twilio") @RequiredArgsConstructor
public class TwilioWebhookController {
    private final TwilioVoiceCallProvider provider;
    private final VoiceInteractionService interaction;
    private final VoiceSettings settings;
    private void validate(HttpServletRequest request, Map<String,String> form) {
        if (!"twilio".equals(settings.getProvider()) || !provider.configured()) throw new AccessDeniedException("Provider disabled");
        String signature=request.getHeader("X-Twilio-Signature");
        if (signature==null || !provider.getAccountSid().equals(form.get("AccountSid"))) throw new AccessDeniedException("Invalid provider signature");
        if (request.getContentLengthLong()>16384 || form.size()>60) throw new AccessDeniedException("Webhook too large");
        for (var entry : request.getParameterMap().entrySet()) {
            if (entry.getValue().length != 1 || entry.getValue()[0].length() > 4000)
                throw new AccessDeniedException("Ambiguous or oversized webhook parameter");
        }
        String url=provider.getPublicBaseUrl()+request.getRequestURI()+(request.getQueryString()==null?"":"?"+request.getQueryString());
        // Query values belong in the URL, not in the signed form parameter map.
        Map<String,String> signedForm=new HashMap<>(form); signedForm.remove("correlation"); signedForm.remove("step");
        if (!new RequestValidator(provider.getAuthToken()).validate(url,signedForm,signature)) throw new AccessDeniedException("Invalid provider signature");
    }
    @PostMapping(value={"/voice","/gather"},consumes="application/x-www-form-urlencoded",produces="application/xml")
    public String voice(HttpServletRequest request,@RequestParam Map<String,String> form,@RequestParam String correlation,
                        @RequestParam(required=false) Integer step) {
        validate(request,form);
        return interaction.voice(correlation,form.get("CallSid"),step,form.getOrDefault("Digits",form.get("SpeechResult")));
    }
    @PostMapping(value="/status",consumes="application/x-www-form-urlencoded")
    public void status(HttpServletRequest request,@RequestParam Map<String,String> form,@RequestParam String correlation) {
        validate(request,form);
        Integer duration=null;
        try { duration=Integer.valueOf(form.get("CallDuration")); } catch (Exception ignored) { }
        interaction.status(correlation,form.get("CallSid"),form.get("CallStatus"),duration);
    }
}
