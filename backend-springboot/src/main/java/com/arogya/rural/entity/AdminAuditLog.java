package com.arogya.rural.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
@Entity @Table(name="admin_audit_logs") @Getter @Setter @NoArgsConstructor
public class AdminAuditLog {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="admin_user_id",nullable=false) @com.fasterxml.jackson.annotation.JsonIgnore
    private User admin;
    private String action;
    private String targetType;
    private Long targetId;
    @Column(length=2000) private String description;
    @Column(length=4000) private String metadata;
    private LocalDateTime createdAt = LocalDateTime.now();
}
