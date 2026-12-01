package com.voicevault.ghostprint.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

public class ForensicDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnomalySegment {
        private double startSec;
        private double endSec;
        private String artifactType;
        private double confidence;
        private String explanation;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WaveformBin {
        private double timeSec;
        private double amplitude;
        private boolean suspicious;
        private double spectralEnergyRatio;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DspMetricBreakdown {
        private double pitchJitterScore;
        private String pitchJitterDetail;
        private double amplitudeShimmerScore;
        private String amplitudeShimmerDetail;
        private double jitterShimmerScore;
        private String jitterShimmerDetail;
        private double highFreqAttenuationScore;
        private String highFreqAttenuationDetail;
        private double silenceFloorScore;
        private String silenceFloorDetail;
        private double replayArtifactScore;
        private String replayArtifactDetail;
        private double melEntropyScore;
        private String melEntropyDetail;
        private double zcrContinuityScore;
        private String zcrContinuityDetail;
        private double contextRiskMultiplier;
        private String contextRiskDetail;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ForensicScanResponse {
        private Long id;
        private String fileName;
        private String fileSha256Hash;
        private String channelMode;
        private String generatorSignature;
        private long durationMs;
        private int sampleRate;
        private double aiProbabilityScore;
        private String verdict;
        private String stepUpRecommendation;
        private String decodingMethod;
        private DspMetricBreakdown metrics;
        private List<AnomalySegment> anomalyTimeline;
        private List<WaveformBin> waveformPreview;
        private String callerContextSummary;
        private Instant createdAt;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExposureProfileRequest {
        @NotNull
        private List<String> publicPlatforms;
        private boolean voiceSamplesPublic;
        private boolean phoneNumberLinkedToSocial;
        private boolean familySafeWordActive;
        private boolean voicemailUsesCustomGreeting;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExposureProfileResponse {
        private Long userId;
        private int exposureRiskScore;
        private String riskTier;
        private List<String> publicPlatforms;
        private List<String> hardeningChecklist;
        private BaselineAcousticSummary baselineSummary;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BaselineAcousticSummary {
        private String signatureHash;
        private double fundamentalHzEstimate;
        private double harmonicRichnessIndex;
        private double breathCadenceIndex;
        private Instant enrolledAt;
    }
}
