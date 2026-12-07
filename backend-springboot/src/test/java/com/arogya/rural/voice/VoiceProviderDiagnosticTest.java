package com.arogya.rural.voice;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class VoiceProviderDiagnosticTest {
    @Test void preservesUsefulMessageWhileRemovingSecrets() {
        String token="a".repeat(32), sid="AC"+"b".repeat(32);
        var error=new com.twilio.exception.ApiException("Unsupported parameter TimeLimit. token="+token+" account="+sid+" To=+917000000001 https://example.test?secret=x\nForged log",0);
        String text=VoiceProviderDiagnostic.message(error,token,sid);
        assertThat(text).contains("Unsupported parameter TimeLimit").doesNotContain(token,sid,"7000000001","example.test","\n");
    }
    @Test void removesEncodedValuesBasicAuthAndFormattedNumbers() {
        var error=new com.twilio.exception.ApiException("To=%2B917000000001 Basic YWJjOnNlY3JldA== phone=+91 (700) 000-0001",0);
        assertThat(VoiceProviderDiagnostic.message(error,"+917000000001"))
            .doesNotContain("917000000001","YWJjOnNlY3JldA","000-0001");
    }
    @Test void suppressesNonApiErrorsAndBoundsOutput() {
        assertThat(VoiceProviderDiagnostic.message(new RuntimeException("secret"))).doesNotContain("secret");
        assertThat(VoiceProviderDiagnostic.message(new com.twilio.exception.ApiException("x".repeat(2000),0))).hasSizeLessThan(620);
    }
}
