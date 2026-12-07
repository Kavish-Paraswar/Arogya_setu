package com.arogya.rural.voice;

import com.twilio.http.TwilioRestClient;
import com.twilio.rest.api.v2010.account.Call;
import com.twilio.type.PhoneNumber;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.util.List;

@Component @Getter
public class TwilioVoiceCallProvider implements VoiceCallProvider {
    private final String accountSid;
    private final String authToken;
    private final String fromNumber;
    private final String publicBaseUrl;
    private final VoicePrompts prompts;
    @Value("${voice.trial-minimal-request:false}")
    private boolean trialMinimalRequest;
    public TwilioVoiceCallProvider(@Value("${TWILIO_ACCOUNT_SID:}") String sid,
            @Value("${TWILIO_AUTH_TOKEN:}") String token, @Value("${TWILIO_FROM_NUMBER:}") String from,
            @Value("${PUBLIC_BASE_URL:}") String base, VoicePrompts prompts) {
        accountSid=sid; authToken=token; fromNumber=from; publicBaseUrl=base.replaceAll("/+$", "");
        this.prompts=prompts;
    }
    public boolean configured() {
        try {
            URI uri=URI.create(publicBaseUrl);
            return accountSid.matches("AC[0-9a-fA-F]{32}") && !authToken.isBlank()
                && fromNumber.matches("\\+[1-9][0-9]{7,14}") && "https".equals(uri.getScheme())
                && uri.getHost()!=null && (uri.getPath()==null || uri.getPath().isEmpty())
                && uri.getQuery()==null && uri.getUserInfo()==null && uri.getFragment()==null;
        } catch (RuntimeException e) { return false; }
    }
    protected TwilioRestClient client() {
        if (!configured()) throw new IllegalStateException("Twilio is not configured");
        var requestConfig=org.apache.hc.client5.http.config.RequestConfig.custom()
                .setConnectionRequestTimeout(org.apache.hc.core5.util.Timeout.ofSeconds(5))
                .setConnectTimeout(org.apache.hc.core5.util.Timeout.ofSeconds(5))
                .setResponseTimeout(org.apache.hc.core5.util.Timeout.ofSeconds(10)).build();
        var http=new com.twilio.http.NetworkHttpClient(org.apache.hc.client5.http.impl.classic.HttpClients.custom()
                .disableAutomaticRetries().setDefaultRequestConfig(requestConfig));
        return new TwilioRestClient.Builder(accountSid,authToken).httpClient(http).build();
    }
    public String createCall(Request request) {
        var creator=Call.creator(new PhoneNumber(request.phone()),new PhoneNumber(fromNumber),
                URI.create(publicBaseUrl+"/api/webhooks/twilio/voice?correlation="+request.correlation()));
        if (!trialMinimalRequest) creator
            .setStatusCallback(URI.create(publicBaseUrl+"/api/webhooks/twilio/status?correlation="+request.correlation()))
            .setStatusCallbackEvent(List.of("initiated","ringing","answered","completed"))
            .setTimeLimit(request.maxSeconds()).setRecord(false);
        return creator.create(client()).getSid();
    }
    public void cancelCall(String sid) { Call.updater(sid).setStatus(Call.UpdateStatus.COMPLETED).update(client()); }
    public record CallInfo(String status,String to,String from,Integer durationSeconds) {}
    public CallInfo fetchCall(String sid) {
        var c=Call.fetcher(sid).fetch(client());
        Integer duration=null;
        try { duration=c.getDuration()==null?null:Integer.valueOf(c.getDuration()); } catch (NumberFormatException ignored) { }
        return new CallInfo(c.getStatus()==null?null:c.getStatus().toString(),c.getTo(),c.getFrom(),duration);
    }
    public String getCallStatus(String sid) { return Call.fetcher(sid).fetch(client()).getStatus().toString(); }
    public boolean supportsLanguage(String language) { return prompts.supported(language); }
}
