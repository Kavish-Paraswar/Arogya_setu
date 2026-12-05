package com.arogya.rural.voice;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

@Entity @Table(name="voice_suppressions") @Getter @Setter
public class NumberSuppression {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(unique=true, nullable=false, length=20) private String phone;
    private String reason;
    private Instant createdAt;
}

