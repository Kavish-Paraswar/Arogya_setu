package com.arogya.rural.voice;
import org.junit.jupiter.api.Test;
import java.time.*;
import static org.assertj.core.api.Assertions.*;

class CallingWindowTest {
    @Test void normalWindowUsesPatientTimezoneAndExclusiveEnd() {
        var p=new VoicePreference();
        assertThat(CallingWindow.contains(Instant.parse("2027-02-01T03:30:00Z"),p)).isTrue();
        assertThat(CallingWindow.contains(Instant.parse("2027-02-01T12:30:00Z"),p)).isFalse();
        assertThat(CallingWindow.next(Instant.parse("2027-02-01T13:00:00Z"),p)).isEqualTo(Instant.parse("2027-02-02T03:30:00Z"));
    }
    @Test void overnightWindowIncludesBothSidesOfMidnight() {
        var p=new VoicePreference();p.setTimezone("UTC");p.setWindowStart(LocalTime.of(22,0));p.setWindowEnd(LocalTime.of(6,0));
        assertThat(CallingWindow.contains(Instant.parse("2027-02-01T23:00:00Z"),p)).isTrue();
        assertThat(CallingWindow.contains(Instant.parse("2027-02-02T05:00:00Z"),p)).isTrue();
        assertThat(CallingWindow.next(Instant.parse("2027-02-02T08:00:00Z"),p)).isEqualTo(Instant.parse("2027-02-02T22:00:00Z"));
    }
    @Test void rejectsUnsafeProductionSimulation() {
        var s=new VoiceSettings();s.setSimulationEnabled(true);
        assertThatThrownBy(s::validate).isInstanceOf(IllegalStateException.class);
        s.setDeployment("development");s.validate();s.setProvider("twilio");
        assertThatThrownBy(s::validate).isInstanceOf(IllegalStateException.class);
    }
    @Test void normalizesNumbersWithoutTreatingValidityAsVerification() {
        assertThat(VoicePreferenceService.normalize("+91 98765 43210")).isEqualTo("+919876543210");
        assertThatThrownBy(()->VoicePreferenceService.normalize("9876543210")).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(()->VoicePreferenceService.normalize("+911")).isInstanceOf(RuntimeException.class);
    }
}
