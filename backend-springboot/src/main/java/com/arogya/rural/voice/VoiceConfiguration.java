package com.arogya.rural.voice;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.annotation.EnableScheduling;
import java.time.Clock;

@Configuration @EnableScheduling
public class VoiceConfiguration {
    @Bean public Clock voiceClock() { return Clock.systemUTC(); }
}
