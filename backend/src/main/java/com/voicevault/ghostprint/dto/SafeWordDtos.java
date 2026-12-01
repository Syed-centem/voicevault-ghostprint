package com.voicevault.ghostprint.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

public class SafeWordDtos {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateCircleRequest {
        @NotBlank(message = "Circle name is required")
        @Size(min = 2, max = 120)
        private String circleName;

        private String circleType = "FAMILY_SHIELD"; // FAMILY_SHIELD | EXECUTIVE_WIRE_GUARD

        @Min(30)
        @Max(300)
        private Integer rotationSeconds = 60;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class JoinCircleRequest {
        @NotBlank(message = "Invite code is required")
        private String inviteCode;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SetDuressPhraseRequest {
        @NotBlank(message = "Duress phrase is required")
        @Size(min = 4, max = 100)
        private String duressPhrase;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VerifyCallerRequest {
        @NotBlank(message = "Spoken phrase is required")
        private String spokenPhrase;
        private String callerPhoneNumber;
        private String notes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CircleMemberDto {
        private Long userId;
        private String fullName;
        private String email;
        private String memberRole;
        private boolean duressPhraseConfigured;
        private Instant lastVerifiedAt;
        private Instant joinedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CircleSummaryResponse {
        private Long id;
        private String circleName;
        private String circleType;
        private String inviteCode;
        private int rotationSeconds;
        private String alertStatus;
        private String myMemberRole;
        private boolean myDuressConfigured;
        private List<CircleMemberDto> members;
        private Instant createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RollingSafeWordResponse {
        private Long circleId;
        private String circleName;
        private String circleType;
        private String currentSafePhrase;
        private String previousSafePhrase;
        private int rotationSeconds;
        private long secondsRemaining;
        private long windowIndex;
        private String alertStatus;
        private Instant serverTime;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChallengePromptResponse {
        private Long challengeId;
        private String challengePhrase;
        private String spokenInstruction;
        private Instant expiresAt;
        private boolean isUsed;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VerifyCallerResponse {
        private String outcome; // VERIFIED_SAFE_WORD | VERIFIED_DYNAMIC_CHALLENGE | INVALID_OR_EXPIRED | SILENT_DURESS_TRIGGERED
        private String displayHeadline;
        private String displayGuidance;
        private boolean silentProtocolActivated;
        private String evidenceHash;
        private Instant verifiedAt;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResolveAlertRequest {
        private String resolutionNote;
    }
}
