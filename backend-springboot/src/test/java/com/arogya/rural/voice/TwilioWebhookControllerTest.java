package com.arogya.rural.voice;

import org.junit.jupiter.api.*;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class TwilioWebhookControllerTest {
    private final String account="AC"+"a".repeat(32), sid="CA"+"b".repeat(32), token="synthetic-test-token";
    private VoiceInteractionService interaction;
    private TwilioWebhookController controller;
    @BeforeEach void setup() {
        interaction=mock(VoiceInteractionService.class);var settings=new VoiceSettings();settings.setProvider("twilio");
        controller=new TwilioWebhookController(new TwilioVoiceCallProvider(account,token,"+14155552671","https://voice.example.test",new VoicePrompts("","")),interaction,settings,mock(UnsignedTrialWebhookVerifier.class));
    }
    private MockHttpServletRequest request(Map<String,String> form) throws Exception {
        var r=new MockHttpServletRequest("POST","/api/webhooks/twilio/status");r.setQueryString("correlation=test");
        form.forEach(r::addParameter);
        StringBuilder value=new StringBuilder("https://voice.example.test/api/webhooks/twilio/status?correlation=test");
        new TreeMap<>(form).forEach((k,v)->{if(!k.equals("correlation"))value.append(k).append(v);});
        Mac mac=Mac.getInstance("HmacSHA1");mac.init(new SecretKeySpec(token.getBytes(StandardCharsets.UTF_8),"HmacSHA1"));
        r.addHeader("X-Twilio-Signature",Base64.getEncoder().encodeToString(mac.doFinal(value.toString().getBytes(StandardCharsets.UTF_8))));return r;
    }
    private Map<String,String> form() {return new HashMap<>(Map.of("AccountSid",account,"CallSid",sid,"CallStatus","completed","CallDuration","12","correlation","test"));}
    @Test void acceptsValidSignatureAgainstCanonicalUrl() throws Exception {
        var f=form();controller.status(request(f),f,"test");verify(interaction).status("test",sid,"completed",12);
    }
    @Test void rejectsMissingSignature() {
        assertThatThrownBy(()->controller.status(new MockHttpServletRequest(),form(),"test")).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(interaction);
    }
    @Test void rejectsTamperedFields() throws Exception {
        var f=form();var r=request(f);f.put("CallStatus","ringing");
        assertThatThrownBy(()->controller.status(r,f,"test")).isInstanceOf(AccessDeniedException.class);verifyNoInteractions(interaction);
    }
    @Test void rejectsWrongAccountEvenWithValidSignature() throws Exception {
        var f=form();f.put("AccountSid","AC"+"c".repeat(32));var r=request(f);
        assertThatThrownBy(()->controller.status(r,f,"test")).isInstanceOf(AccessDeniedException.class);
    }
    @Test void ignoresUntrustedForwardedHost() throws Exception {
        var f=form();var r=request(f);r.addHeader("X-Forwarded-Host","attacker.test");controller.status(r,f,"test");
        verify(interaction).status("test",sid,"completed",12);
    }
    @Test void rejectsDuplicateParameters() throws Exception {
        var f=form();var r=request(f);r.addParameter("CallSid","CA"+"e".repeat(32));
        assertThatThrownBy(()->controller.status(r,f,"test")).isInstanceOf(AccessDeniedException.class);
    }
}
