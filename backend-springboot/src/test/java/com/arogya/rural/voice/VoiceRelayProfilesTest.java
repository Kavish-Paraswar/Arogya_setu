package com.arogya.rural.voice;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class VoiceRelayProfilesTest {
    @Test void unsupportedLanguagesRequireExplicitCompleteConfiguration() {
        var defaults=new VoiceRelayProfiles("{}",new ObjectMapper());
        assertThat(defaults.supports("en")).isTrue();assertThat(defaults.supports("mr")).isFalse();
        assertThatThrownBy(()->new VoiceRelayProfiles("{\"mr\":{\"voice\":\"unverified\"}}",new ObjectMapper())).isInstanceOf(IllegalStateException.class);
    }
    @Test void configuredProfileIsEscapedAndPreservesLanguage() {
        var p=new VoiceRelayProfiles("{\"mr\":{\"language\":\"mr-IN\",\"ttsProvider\":\"Google\",\"voice\":\"synthetic&voice\",\"transcriptionProvider\":\"Google\",\"speechModel\":\"synthetic-model\"}}",new ObjectMapper());
        assertThat(p.supports("mr")).isTrue();assertThat(p.attributes("mr")).contains("mr-IN","synthetic&amp;voice");
    }
}
