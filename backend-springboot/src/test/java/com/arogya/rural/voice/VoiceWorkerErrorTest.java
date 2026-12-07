package com.arogya.rural.voice;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class VoiceWorkerErrorTest {
    @Test void exposesOnlyNumericProviderDiagnostics() {
        var error=new com.twilio.exception.ApiException("secret credentials and phone",20003,"secret URL",401,null);
        assertThat(VoiceWorker.safeErrorCode(error)).isEqualTo("TWILIO_HTTP_401_CODE_20003");
    }
    @Test void onlyProviderClientErrorsCountAsDefinitiveRejections() {
        assertThat(VoiceDispatchService.providerRejected("TWILIO_HTTP_422_CODE_573002")).isTrue();
        assertThat(VoiceDispatchService.providerRejected("TWILIO_HTTP_500_CODE_20500")).isFalse();
        assertThat(VoiceDispatchService.providerRejected("PROVIDER_TRANSPORT_OR_INTERNAL_ERROR")).isFalse();
        assertThat(VoiceDispatchService.providerRejected(null)).isFalse();
    }
    @Test void neverExposesTransportExceptionMessages() {
        assertThat(VoiceWorker.safeErrorCode(new RuntimeException("secret token")))
            .isEqualTo("PROVIDER_TRANSPORT_OR_INTERNAL_ERROR");
    }
}
