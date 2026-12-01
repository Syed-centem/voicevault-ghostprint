package com.voicevault.ghostprint.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "duress_and_scam_incidents")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DuressAndScamIncident {

    public enum IncidentType {
        SILENT_DURESS,
        AI_VOICE_EXTORTION,
        FAKE_AUTHORITY_CALL,
        EXECUTIVE_IMPERSONATION,
        PRE_RECORDED_REPLAY
    }

    public enum IncidentStatus {
        ACTIVE_ALERT,
        VERIFIED_SCAM,
        RESOLVED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = true)
    private Long circleId;

    @Column(nullable = false)
    private Long reportedByUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private IncidentType incidentType;

    @Column(length = 40)
    private String callerPhoneNumber;

    @Column(length = 120)
    private String extortedUpiId;

    @Column(nullable = false, length = 1000)
    private String scamScriptSummary;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    @Builder.Default
    private IncidentStatus status = IncidentStatus.ACTIVE_ALERT;

    @Column(nullable = false)
    @Builder.Default
    private Integer confirmationCount = 1;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
