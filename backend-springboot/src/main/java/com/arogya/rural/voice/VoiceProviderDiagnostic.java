package com.arogya.rural.voice;

/** Bounded, redacted provider message. Never serializes exception details or headers. */
final class VoiceProviderDiagnostic {
    private VoiceProviderDiagnostic() {}

    static String message(RuntimeException error, String... secrets) {
        if (!(error instanceof com.twilio.exception.ApiException)) return "Provider transport or internal error; raw exception suppressed";
        String text=error.getMessage();
        if(text==null || text.isBlank()) return "No provider message supplied";
        for(String secret:secrets) {
            if(secret!=null && !secret.isBlank()) {
                text=text.replace(secret,"[REDACTED]");
                text=text.replace(java.net.URLEncoder.encode(secret,java.nio.charset.StandardCharsets.UTF_8),"[REDACTED]");
            }
        }
        text=text.replaceAll("(?i)Basic\\s+[A-Za-z0-9+/=]+","Basic [REDACTED]")
            .replaceAll("(?i)Bearer\\s+[^\\s\"',}]+","Bearer [REDACTED]")
            .replaceAll("(?i)https?://[^\\s\"'<>]+","[URL]")
            .replaceAll("(?i)[a-z]{2}[0-9a-f]{32}","[SID]")
            .replaceAll("(?i)[0-9a-f]{32,}","[TOKEN]")
            .replaceAll("(?i)(?:%2b|\\+)?\\d[\\d ()-]{6,}\\d","[NUMBER]")
            .replaceAll("[\\p{Cntrl}\\u2028\\u2029]"," ");
        return text.length()>600 ? text.substring(0,600)+" [truncated]" : text;
    }
}
