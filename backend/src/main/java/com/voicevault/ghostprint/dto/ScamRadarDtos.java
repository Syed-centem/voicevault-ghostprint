package com.voicevault.ghostprint.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public class ScamRadarDtos {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReportScamRequest {
        @NotBlank(message = "Incident type is required")
        private String incidentType; // AI_VOICE_EXTORTION | FAKE_AUTHORITY_CALL | EXECUTIVE_IMPERSONATION | PRE_RECORDED_REPLAY

        private String callerPhoneNumber;
        private String extortedUpiId;

        @NotBlank(message = "Scam script summary is required")
        @Size(min = 10, max = 1000)
        private String scamScriptSummary;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ScamIncidentResponse {
        private Long id;
        private Long circleId;
        private String incidentType;
        private String callerPhoneNumber;
        private String extortedUpiId;
        private String scamScriptSummary;
        private String status;
        private int confirmationCount;
        private int upvotes;
        private int threatScore;
        private String reporterAlias;
        private Instant createdAt;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AdminUpdateIncidentRequest {
        @NotBlank(message = "Status is required")
        private String status; // ACTIVE_ALERT | VERIFIED_SCAM | RESOLVED
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CategoryCount {
        private String category;
        private long count;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ThreatAnalyticsResponse {
        private long totalScans;
        private long highRiskCloneScans;
        private long totalScamReports;
        private long activeDuressAlerts;
        private List<CategoryCount> incidentByType;
        private List<CategoryCount> scansByVerdict;
        private Map<String, Integer> topTargetedUpiOrNumbers;
    }
}
