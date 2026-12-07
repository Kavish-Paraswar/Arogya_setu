package com.arogya.rural.voice;

public interface VoiceCallProvider {
    record Request(String phone, String correlation, String language, int maxSeconds) {}
    String createCall(Request request);
    void cancelCall(String sid);
    String getCallStatus(String sid);
    boolean supportsLanguage(String language);
}
