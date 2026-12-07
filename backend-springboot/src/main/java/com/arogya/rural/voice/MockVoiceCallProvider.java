package com.arogya.rural.voice;
import org.springframework.stereotype.Component;
import java.util.Set;

@Component
public class MockVoiceCallProvider implements VoiceCallProvider {
    public String createCall(Request request) { return "MOCK-"+request.correlation(); }
    public void cancelCall(String sid) { /* No external resources exist in mock mode. */ }
    public String getCallStatus(String sid) { return "SIMULATED"; }
    public boolean supportsLanguage(String language) { return Set.of("en", "hi", "mr").contains(language); }
}
