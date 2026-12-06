package com.arogya.rural.voice;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component @ConfigurationProperties(prefix = "voice") @Getter @Setter
public class VoiceSettings {
    private String provider = "mock";
    private String interactionMode = "structured";
    private String agentSecret = "";
    private String relayUrl = "";
    private boolean callingEnabled;
    private boolean providerDiagnosticsEnabled;
    private boolean trialMinimalRequest;
    // Trial-only: accept unsigned webhooks after REST verification of the live call.
    private boolean trialUnsignedWebhooks;
    // Patient-requested calls: consent alone is enough (the in-call portal code protects
    // every disclosure), and the patient's request is not held to saved calling hours.
    // Automatic reminders/follow-ups still require staff verification and calling hours.
    private boolean selfServiceConsentOnly = true;
    private boolean selfServiceAnyTime = true;
    // Text-to-speech voices for Hindi/Marathi self-service calls (Twilio <Say voice>).
    // Neural voices: Polly Kajal speaks Indian English and Hindi; Google Wavenet speaks Marathi.
    private String selfServiceVoiceEn = "Polly.Kajal-Neural";
    private String selfServiceVoiceHi = "Polly.Kajal-Neural";
    private String selfServiceVoiceMr = "Google.mr-IN-Wavenet-A";
    // Optional isolated live-test restriction; never populated in normal deployments.
    private String testRecipient = "";
    private boolean simulationEnabled;
    private String deployment = "production";
    private int maxAttempts = 3;
    private int dailyCallLimit = 20;
    private int maxConcurrentCalls = 2;
    private int maxDurationSeconds = 180;
    private int patientDailyLimit = 3;
    private int leaseSeconds = 60;
    private int retryMinutes = 30;
    private int reminderHours = 24;
    private int sensitiveMetadataRetentionDays = 30;
    private int sessionRetentionDays = 30;
    private int auditRetentionDays = 365;
    private java.math.BigDecimal estimatedTelephonyRatePerMinute = new java.math.BigDecimal("-1");
    private String costCurrency = "USD";
    @PostConstruct void validate() {
        if(estimatedTelephonyRatePerMinute==null || estimatedTelephonyRatePerMinute.compareTo(java.math.BigDecimal.valueOf(-1))<0 || !costCurrency.matches("[A-Z]{3}")) throw new IllegalStateException("Invalid cost estimate configuration");
        if (!java.util.Set.of("structured", "conversational").contains(interactionMode)) throw new IllegalStateException("Invalid voice interaction mode");
        if ("conversational".equals(interactionMode) && (agentSecret.length()<32 || !relayUrl.matches("wss://[^/?#]+/[^?#]*")))
            throw new IllegalStateException("Conversation mode requires a strong service secret and canonical WSS endpoint");
        if (!java.util.Set.of("mock", "twilio").contains(provider)) throw new IllegalStateException("Invalid voice provider");
        if (simulationEnabled && (!"development".equals(deployment) || !"mock".equals(provider)))
            throw new IllegalStateException("Voice simulation requires development deployment and mock provider");
        if (maxAttempts < 1 || maxAttempts > 5 || dailyCallLimit < 1 || maxConcurrentCalls < 1
                || patientDailyLimit < 1 || leaseSeconds < 30 || retryMinutes < 1 || reminderHours < 1
                || maxDurationSeconds < 30 || maxDurationSeconds > 600 || sensitiveMetadataRetentionDays<1
                || sessionRetentionDays<1 || auditRetentionDays<30)
            throw new IllegalStateException("Invalid voice limits");
    }
    public boolean simulationAllowed() { return simulationEnabled && "development".equals(deployment) && "mock".equals(provider); }
}
