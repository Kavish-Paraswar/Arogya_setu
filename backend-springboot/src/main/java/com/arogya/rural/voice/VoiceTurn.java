package com.arogya.rural.voice;
import jakarta.persistence.*;
import lombok.*;
@Entity @Table(name="voice_turns",uniqueConstraints=@UniqueConstraint(columnNames={"attempt_id","step_number"})) @Getter @Setter
public class VoiceTurn {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    private Long attemptId;
    private int stepNumber;
    @Column(length=6000) private String responseXml;
}
