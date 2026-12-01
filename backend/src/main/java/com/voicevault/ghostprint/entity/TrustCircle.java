package com.voicevault.ghostprint.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "trust_circles")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrustCircle {

    public enum CircleType {
        FAMILY_SHIELD,
        EXECUTIVE_WIRE_GUARD
    }

    public enum AlertStatus {
        NORMAL,
        CRITICAL_DURESS_ALERT
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String circleName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    @Builder.Default
    private CircleType circleType = CircleType.FAMILY_SHIELD;

    @Column(nullable = false, unique = true, length = 32)
    private String inviteCode;

    @Column(nullable = false, length = 512)
    private String encryptedSecretKey;

    @Column(nullable = false)
    @Builder.Default
    private Integer rotationSeconds = 60;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    @Builder.Default
    private AlertStatus alertStatus = AlertStatus.NORMAL;

    @Column(nullable = false)
    private Long createdByUserId;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
