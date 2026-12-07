package com.arogya.rural.voice;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import com.twilio.http.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class TwilioTrialRequestTest {
    private com.twilio.http.Request capture(boolean trial) {
        var http=mock(HttpClient.class);
        when(http.reliableRequest(any())).thenReturn(new Response("{\"sid\":\"CA"+"a".repeat(32)+"\",\"status\":\"queued\"}",201));
        var client=new TwilioRestClient.Builder("AC"+"b".repeat(32),"fake-token").httpClient(http).build();
        var provider=new TwilioVoiceCallProvider("AC"+"b".repeat(32),"fake-token","+12025550100","https://voice.example.test",new VoicePrompts("","")) {
            @Override protected TwilioRestClient client() {return client;}
        };
        ReflectionTestUtils.setField(provider,"trialMinimalRequest",trial);
        provider.createCall(new VoiceCallProvider.Request("+12025550101","test-correlation","en",180));
        var captured=org.mockito.ArgumentCaptor.forClass(com.twilio.http.Request.class);
        verify(http,times(1)).reliableRequest(captured.capture());
        return captured.getValue();
    }
    @Test void trialSendsExactlyConsoleFieldsWithCorrelation() {
        var request=capture(true);
        assertThat(request.getPostParams()).containsOnlyKeys("To","From","Url");
        assertThat(request.getPostParams().get("Url")).containsExactly("https://voice.example.test/api/webhooks/twilio/voice?correlation=test-correlation");
    }
    @Test void normalModeRetainsProviderLimitAndCallbacks() {
        var request=capture(false);
        assertThat(request.getPostParams()).containsKeys("TimeLimit","Record","StatusCallback","StatusCallbackEvent");
        assertThat(request.getPostParams().get("TimeLimit")).containsExactly("180");
    }
    @Test void persistedDeadlineIncludesRingingTimeAndTriggersAtBoundary() {
        var attempt=new CallAttempt();
        var start=java.time.Instant.parse("2026-12-05T10:00:00Z");
        attempt.setStartedAt(start);
        assertThat(VoiceCancellationService.durationExceeded(attempt,start.plusSeconds(179),180)).isFalse();
        assertThat(VoiceCancellationService.durationExceeded(attempt,start.plusSeconds(180),180)).isTrue();
        assertThat(VoiceCancellationService.durationExceeded(attempt,start.plusSeconds(600),180)).isTrue();
    }
}
