package com.voicevault.ghostprint.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "audio_forensic_scans")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AudioForensicScan {

    public enum ChannelMode {
        WIDEBAND_STUDIO,
        TELEPHONY_8KHZ
    }

    public enum GeneratorSignature {
        NEURAL_VOCODER_SMOOTHING,
        HIGH_FREQ_CUTOFF,
        ACOUSTIC_REPLAY_LOOP,
        ORGANIC_HUMAN_PROSODY
    }

    public enum Verdict {
        LIKELY_AUTHENTIC_HUMAN,
        INCONCLUSIVE_STEP_UP_VERIFY,
        HIGH_PROBABILITY_AI_CLONE
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = true)
    private Long userId;

    @Column(nullable = false, length = 255)
    private String fileName;

    @Column(nullable = false, length = 64)
    private String fileSha256Hash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    @Builder.Default
    private ChannelMode channelMode = ChannelMode.WIDEBAND_STUDIO;

    @Column(nullable = false)
    private Long durationMs;

    @Column(nullable = false)
    private Integer sampleRate;

    @Column(nullable = false)
    private Double jitterShimmerScore;

    @Column(nullable = false)
    private Double highFreqAttenuationScore;

    @Column(nullable = false)
    private Double silenceFloorScore;

    @Column(nullable = false)
    @Builder.Default
    private Double replayArtifactScore = 15.0;

    @Column(nullable = false)
    @Builder.Default
    private Double melEntropyScore = 18.0;

    @Column(nullable = false)
    private Double zcrContinuityScore;

    @Column(nullable = false)
    @Builder.Default
    private Double contextRiskMultiplier = 1.0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    @Builder.Default
    private GeneratorSignature generatorSignature = GeneratorSignature.ORGANIC_HUMAN_PROSODY;

    @Column(nullable = false)
    private Double aiProbabilityScore;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private Verdict verdict;

    @Column(columnDefinition = "TEXT")
    private String anomalyTimelineJson;

    @Column(columnDefinition = "TEXT")
    private String waveformPreviewJson;

    @Column(length = 500)
    private String callerContextSummary;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
