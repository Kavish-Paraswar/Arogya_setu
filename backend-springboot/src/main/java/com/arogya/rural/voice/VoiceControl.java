package com.arogya.rural.voice;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

@Entity @Table(name="voice_control") @Getter @Setter
public class VoiceControl {
    @Id private Long id;
    private boolean enabled;
    private Instant usageDay;
    private int reservedToday;
    @Version private long version;
}

