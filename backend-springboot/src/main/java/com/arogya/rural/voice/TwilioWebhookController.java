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
    private final UnsignedTrialWebhookVerifier unsignedVerifier;
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger(TwilioWebhookController.class);
    private void reject(String reason) {
        // Diagnostics only: a fixed reason code, never request data.
        if (settings.isProviderDiagnosticsEnabled()) LOG.warn("Twilio webhook rejected reason={}", reason);
        throw new AccessDeniedException("Invalid provider webhook");
    }
    private void validate(HttpServletRequest request, Map<String,String> form) {
        if (!"twilio".equals(settings.getProvider()) || !provider.configured()) reject("PROVIDER_DISABLED");
        if (request.getContentLengthLong()>16384 || form.size()>60) reject("TOO_LARGE");
        for (var entry : request.getParameterMap().entrySet()) {
            if (entry.getValue().length != 1 || entry.getValue()[0].length() > 4000)
                reject("AMBIGUOUS_PARAMETER");
        }
        String signature=request.getHeader("X-Twilio-Signature");
        if (signature==null && unsignedVerifier.enabled()) {
            String failure=unsignedVerifier.verify(form);
            if (failure!=null) reject(failure);
            if (settings.isProviderDiagnosticsEnabled()) LOG.info("Unsigned trial webhook accepted after provider lookup");
            return;
        }
        if (signature==null) {
            // Names only (no values) so the sender can be identified without exposing data.
            String ua=String.valueOf(request.getHeader("User-Agent")).replaceAll("[^A-Za-z0-9 ./()_;-]","");
            if (settings.isProviderDiagnosticsEnabled()) LOG.warn("Unsigned webhook shape method={} uri={} ua={} contentType={} headers={} formKeys={}",
                request.getMethod(), request.getRequestURI(), ua.substring(0,Math.min(80,ua.length())),
                request.getContentType(), java.util.Collections.list(request.getHeaderNames()), new java.util.TreeSet<>(form.keySet()));
            reject("MISSING_SIGNATURE");
        }
        if (!provider.getAccountSid().equals(form.get("AccountSid"))) reject("ACCOUNT_MISMATCH");
        String url=provider.getPublicBaseUrl()+request.getRequestURI()+(request.getQueryString()==null?"":"?"+request.getQueryString());
        // Query values belong in the URL, not in the signed form parameter map.
        Map<String,String> signedForm=new HashMap<>(form); signedForm.remove("correlation"); signedForm.remove("step");
        if (!new RequestValidator(provider.getAuthToken()).validate(url,signedForm,signature)) reject("SIGNATURE_MISMATCH");
    }
    @PostMapping(value={"/voice","/gather"},consumes="application/x-www-form-urlencoded",produces="application/xml")
    public String voice(HttpServletRequest request,@RequestParam Map<String,String> form,@RequestParam String correlation,
                        @RequestParam(required=false) Integer step) {
        validate(request,form);
        try {
            String xml=interaction.voice(correlation,form.get("CallSid"),step,form.getOrDefault("Digits",form.get("SpeechResult")));
            if (settings.isProviderDiagnosticsEnabled()) LOG.info("Twilio voice webhook ok step={} bytes={}", step, xml==null?0:xml.length());
            return xml;
        } catch (RuntimeException error) {
            if (settings.isProviderDiagnosticsEnabled()) LOG.warn("Twilio voice webhook failed step={} type={}", step, error.getClass().getSimpleName());
            throw error;
        }
    }
    @PostMapping(value="/status",consumes="application/x-www-form-urlencoded")
    public void status(HttpServletRequest request,@RequestParam Map<String,String> form,@RequestParam String correlation) {
        validate(request,form);
        Integer duration=null;
        try { duration=Integer.valueOf(form.get("CallDuration")); } catch (Exception ignored) { }
        interaction.status(correlation,form.get("CallSid"),form.get("CallStatus"),duration);
    }
}
