package com.voicevault.ghostprint.service;

import com.voicevault.ghostprint.dto.SafeWordDtos.*;
import com.voicevault.ghostprint.dto.ScamRadarDtos.ScamIncidentResponse;
import com.voicevault.ghostprint.engine.SafeWordEngine;
import com.voicevault.ghostprint.entity.*;
import com.voicevault.ghostprint.exception.BadRequestException;
import com.voicevault.ghostprint.exception.ResourceNotFoundException;
import com.voicevault.ghostprint.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class TrustCircleService {

    private static final SecureRandom RNG = new SecureRandom();
    private static final String INVITE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final TrustCircleRepository circleRepository;
    private final CircleMemberRepository memberRepository;
    private final DynamicChallengeRepository challengeRepository;
    private final DuressAndScamIncidentRepository incidentRepository;
    private final UserRepository userRepository;
    private final SafeWordEngine safeWordEngine;

    @Transactional
    public CircleSummaryResponse createCircle(User user, CreateCircleRequest req) {
        int rotation = req.getRotationSeconds() != null ? req.getRotationSeconds() : 60;
        TrustCircle.CircleType cType = TrustCircle.CircleType.FAMILY_SHIELD;
        if (req.getCircleType() != null && !req.getCircleType().isBlank()) {
            try {
                cType = TrustCircle.CircleType.valueOf(req.getCircleType().trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new BadRequestException("Invalid circleType. Use FAMILY_SHIELD or EXECUTIVE_WIRE_GUARD.");
            }
        }

        String inviteCode = generateUniqueInviteCode();
        String encryptedSecret = safeWordEngine.generateEncryptedCircleSecret();

        TrustCircle circle = circleRepository.save(TrustCircle.builder()
                .circleName(req.getCircleName().trim())
                .circleType(cType)
                .inviteCode(inviteCode)
                .encryptedSecretKey(encryptedSecret)
                .rotationSeconds(rotation)
                .alertStatus(TrustCircle.AlertStatus.NORMAL)
                .createdByUserId(user.getId())
                .build());

        memberRepository.save(CircleMember.builder()
                .circleId(circle.getId())
                .userId(user.getId())
                .memberRole(CircleMember.MemberRole.OWNER)
                .build());

        return buildCircleSummary(circle, user.getId());
    }

    @Transactional
    public CircleSummaryResponse joinCircle(User user, JoinCircleRequest req) {
        TrustCircle circle = circleRepository.findByInviteCode(req.getInviteCode().trim().toUpperCase())
                .orElseThrow(() -> new ResourceNotFoundException("No Trust Circle found with invite code: " + req.getInviteCode()));

        if (!memberRepository.existsByCircleIdAndUserId(circle.getId(), user.getId())) {
            memberRepository.save(CircleMember.builder()
                    .circleId(circle.getId())
                    .userId(user.getId())
                    .memberRole(CircleMember.MemberRole.MEMBER)
                    .build());
        }
        return buildCircleSummary(circle, user.getId());
    }

    public List<CircleSummaryResponse> listUserCircles(User user) {
        List<CircleMember> memberships = memberRepository.findByUserId(user.getId());
        List<CircleSummaryResponse> result = new ArrayList<>();
        for (CircleMember cm : memberships) {
            circleRepository.findById(cm.getCircleId())
                    .ifPresent(circle -> result.add(buildCircleSummary(circle, user.getId())));
        }
        return result;
    }

    public RollingSafeWordResponse getCurrentSafeWord(User user, Long circleId) {
        TrustCircle circle = requireCircleMembership(circleId, user.getId());
        byte[] secret = safeWordEngine.decryptSecret(circle.getEncryptedSecretKey());
        int step = circle.getRotationSeconds();
        long window = safeWordEngine.currentWindowIndex(step);
        long remaining = safeWordEngine.secondsRemainingInWindow(step);

        return RollingSafeWordResponse.builder()
                .circleId(circle.getId())
                .circleName(circle.getCircleName())
                .circleType(circle.getCircleType().name())
                .currentSafePhrase(safeWordEngine.computeSafePhrase(secret, window))
                .previousSafePhrase(safeWordEngine.computeSafePhrase(secret, window - 1))
                .rotationSeconds(step)
                .secondsRemaining(remaining)
                .windowIndex(window)
                .alertStatus(circle.getAlertStatus().name())
                .serverTime(Instant.now())
                .build();
    }

    @Transactional
    public ChallengePromptResponse generateAntiReplayChallenge(User user, Long circleId) {
        requireCircleMembership(circleId, user.getId());
        String phrase = safeWordEngine.generateAntiReplayChallenge();
        Instant expiresAt = Instant.now().plusSeconds(90);

        DynamicChallenge saved = challengeRepository.save(DynamicChallenge.builder()
                .circleId(circleId)
                .challengePhrase(phrase)
                .expiresAt(expiresAt)
                .isUsed(false)
                .build());

        return ChallengePromptResponse.builder()
                .challengeId(saved.getId())
                .challengePhrase(phrase)
                .spokenInstruction("Ask caller to immediately say: \"" + phrase + "\" while tapping the phone twice")
                .expiresAt(expiresAt)
                .isUsed(false)
                .build();
    }

    @Transactional
    public CircleSummaryResponse setDuressPhrase(User user, Long circleId, SetDuressPhraseRequest req) {
        TrustCircle circle = requireCircleMembership(circleId, user.getId());
        CircleMember member = memberRepository.findByCircleIdAndUserId(circleId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Circle membership not found"));

        String normalized = safeWordEngine.normalizePhrase(req.getDuressPhrase());
        if (normalized.length() < 4) {
            throw new BadRequestException("Silent Duress Phrase must be at least 4 characters");
        }

        member.setDuressPhraseHash(safeWordEngine.hashPhraseSha256(req.getDuressPhrase()));
        memberRepository.save(member);

        return buildCircleSummary(circle, user.getId());
    }

    /**
     * Constant-time verification against:
     * 1) Circle Members' Silent Duress phrases
     * 2) Active RFC 6238 Rolling Safe-Word (+/- 1 window)
     * 3) Active MySQL-persisted Dynamic Anti-Replay Challenges (90s TTL)
     */
    @Transactional
    public VerifyCallerResponse verifyCallerPhrase(User user, Long circleId, VerifyCallerRequest req) {
        TrustCircle circle = requireCircleMembership(circleId, user.getId());
        List<CircleMember> members = memberRepository.findByCircleId(circleId);

        CircleMember duressMatchedMember = null;
        for (CircleMember m : members) {
            if (m.getDuressPhraseHash() != null
                    && safeWordEngine.verifyPhraseHashConstantTime(req.getSpokenPhrase(), m.getDuressPhraseHash())) {
                duressMatchedMember = m;
            }
        }

        if (duressMatchedMember != null) {
            circle.setAlertStatus(TrustCircle.AlertStatus.CRITICAL_DURESS_ALERT);
            circleRepository.save(circle);

            String evidenceHash = sha256Hex(
                    circle.getId() + "|" + user.getId() + "|" + Instant.now() + "|" + req.getSpokenPhrase()
            );

            String targetUserName = userRepository.findById(duressMatchedMember.getUserId())
                    .map(User::getFullName)
                    .orElse("Circle Member");

            incidentRepository.save(DuressAndScamIncident.builder()
                    .circleId(circle.getId())
                    .reportedByUserId(user.getId())
                    .incidentType(DuressAndScamIncident.IncidentType.SILENT_DURESS)
                    .callerPhoneNumber(req.getCallerPhoneNumber() != null ? req.getCallerPhoneNumber() : "Hidden / Coerced Call")
                    .scamScriptSummary("SILENT DURESS PROTOCOL TRIGGERED for member [" + targetUserName
                            + "]. Evidence SHA-256: " + evidenceHash.substring(0, 16)
                            + (req.getNotes() != null && !req.getNotes().isBlank() ? " | Context: " + req.getNotes() : ""))
                    .status(DuressAndScamIncident.IncidentStatus.ACTIVE_ALERT)
                    .confirmationCount(1)
                    .build());

            log.warn("SILENT DURESS ALERT silently triggered for TrustCircle={} by userId={}", circleId, user.getId());

            return VerifyCallerResponse.builder()
                    .outcome("SILENT_DURESS_TRIGGERED")
                    .displayHeadline("Identity Verified — Stand By")
                    .displayGuidance("Verification acknowledged. Please remain calm on the line and follow standard protocol.")
                    .silentProtocolActivated(true)
                    .evidenceHash(evidenceHash)
                    .verifiedAt(Instant.now())
                    .build();
        }

        // 2. Check RFC 6238 Rolling Safe-Word
        byte[] secret = safeWordEngine.decryptSecret(circle.getEncryptedSecretKey());
        boolean safeWordMatch = safeWordEngine.verifySafePhraseConstantTime(
                secret, circle.getRotationSeconds(), req.getSpokenPhrase()
        );

        if (safeWordMatch) {
            memberRepository.findByCircleIdAndUserId(circleId, user.getId()).ifPresent(cm -> {
                cm.setLastVerifiedAt(Instant.now());
                memberRepository.save(cm);
            });

            return VerifyCallerResponse.builder()
                    .outcome("VERIFIED_SAFE_WORD")
                    .displayHeadline("Caller Cryptographically Verified")
                    .displayGuidance("The 3-word RFC 6238 Safe-Phrase matches your Trust Circle's live window. Caller identity is authentic.")
                    .silentProtocolActivated(false)
                    .evidenceHash(sha256Hex("OK|" + circleId + "|" + Instant.now()))
                    .verifiedAt(Instant.now())
                    .build();
        }

        // 3. Check active Dynamic Anti-Replay Challenges (90s TTL)
        String normalizedCandidate = safeWordEngine.normalizePhrase(req.getSpokenPhrase());
        List<DynamicChallenge> activeChallenges =
                challengeRepository.findByCircleIdAndIsUsedFalseAndExpiresAtAfterOrderByCreatedAtDesc(
                        circleId, Instant.now());

        for (DynamicChallenge ch : activeChallenges) {
            if (safeWordEngine.constantTimeEquals(
                    normalizedCandidate, safeWordEngine.normalizePhrase(ch.getChallengePhrase()))) {
                ch.setIsUsed(true);
                challengeRepository.save(ch);

                memberRepository.findByCircleIdAndUserId(circleId, user.getId()).ifPresent(cm -> {
                    cm.setLastVerifiedAt(Instant.now());
                    memberRepository.save(cm);
                });

                return VerifyCallerResponse.builder()
                        .outcome("VERIFIED_DYNAMIC_CHALLENGE")
                        .displayHeadline("Anti-Replay Challenge Passed")
                        .displayGuidance("The caller repeated the live one-time Anti-Replay Challenge before expiry — defeating pre-recorded soundboards.")
                        .silentProtocolActivated(false)
                        .evidenceHash(sha256Hex("CHALLENGE_OK|" + ch.getId() + "|" + Instant.now()))
                        .verifiedAt(Instant.now())
                        .build();
            }
        }

        // 4. Invalid or expired -> Potential AI voice clone
        return VerifyCallerResponse.builder()
                .outcome("INVALID_OR_EXPIRED")
                .displayHeadline("WARNING: Safe-Phrase Mismatch — Potential AI Voice Clone!")
                .displayGuidance("Do NOT send money, OTPs, wire approvals, or UPI transfers. Hang up immediately and call your contact directly.")
                .silentProtocolActivated(false)
                .evidenceHash(sha256Hex("FAIL|" + circleId + "|" + Instant.now()))
                .verifiedAt(Instant.now())
                .build();
    }

    public List<ScamIncidentResponse> getCircleAlerts(User user, Long circleId) {
        requireCircleMembership(circleId, user.getId());
        return incidentRepository.findByCircleIdOrderByCreatedAtDesc(circleId).stream()
                .map(inc -> ScamIncidentResponse.builder()
                        .id(inc.getId())
                        .circleId(inc.getCircleId())
                        .incidentType(inc.getIncidentType().name())
                        .callerPhoneNumber(inc.getCallerPhoneNumber())
                        .extortedUpiId(inc.getExtortedUpiId())
                        .scamScriptSummary(inc.getScamScriptSummary())
                        .status(inc.getStatus().name())
                        .confirmationCount(inc.getConfirmationCount())
                        .upvotes(inc.getConfirmationCount())
                        .threatScore(100)
                        .reporterAlias("Circle Guardian")
                        .createdAt(inc.getCreatedAt())
                        .build())
                .toList();
    }

    @Transactional
    public CircleSummaryResponse resolveCircleAlert(User user, Long circleId, ResolveAlertRequest req) {
        TrustCircle circle = requireCircleMembership(circleId, user.getId());
        CircleMember member = memberRepository.findByCircleIdAndUserId(circleId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Membership not found"));

        if (member.getMemberRole() != CircleMember.MemberRole.OWNER
                && user.getRole() != User.Role.GUARDIAN_ADMIN
                && user.getRole() != User.Role.SYSTEM_ADMIN) {
            throw new BadRequestException("Only Circle Owners or Guardian Admins can resolve a Critical Duress Alert");
        }

        circle.setAlertStatus(TrustCircle.AlertStatus.NORMAL);
        circleRepository.save(circle);

        List<DuressAndScamIncident> alerts = incidentRepository.findByCircleIdOrderByCreatedAtDesc(circleId);
        for (DuressAndScamIncident alert : alerts) {
            if (alert.getStatus() == DuressAndScamIncident.IncidentStatus.ACTIVE_ALERT) {
                alert.setStatus(DuressAndScamIncident.IncidentStatus.RESOLVED);
                if (req != null && req.getResolutionNote() != null && !req.getResolutionNote().isBlank()) {
                    alert.setScamScriptSummary(alert.getScamScriptSummary() + " | Resolved: " + req.getResolutionNote());
                }
                incidentRepository.save(alert);
            }
        }

        return buildCircleSummary(circle, user.getId());
    }

    private TrustCircle requireCircleMembership(Long circleId, Long userId) {
        TrustCircle circle = circleRepository.findById(circleId)
                .orElseThrow(() -> new ResourceNotFoundException("Trust Circle not found"));
        if (!memberRepository.existsByCircleIdAndUserId(circleId, userId)) {
            throw new BadRequestException("You are not a member of this Trust Circle");
        }
        return circle;
    }

    private CircleSummaryResponse buildCircleSummary(TrustCircle circle, Long currentUserId) {
        List<CircleMember> members = memberRepository.findByCircleId(circle.getId());
        String myRole = "MEMBER";
        boolean myDuress = false;

        List<CircleMemberDto> memberDtos = new ArrayList<>();
        for (CircleMember cm : members) {
            User u = userRepository.findById(cm.getUserId()).orElse(null);
            boolean hasDuress = cm.getDuressPhraseHash() != null && !cm.getDuressPhraseHash().isBlank();
            if (cm.getUserId().equals(currentUserId)) {
                myRole = cm.getMemberRole().name();
                myDuress = hasDuress;
            }
            memberDtos.add(CircleMemberDto.builder()
                    .userId(cm.getUserId())
                    .fullName(u != null ? u.getFullName() : "Member #" + cm.getUserId())
                    .email(u != null ? u.getEmail() : "")
                    .memberRole(cm.getMemberRole().name())
                    .duressPhraseConfigured(hasDuress)
                    .lastVerifiedAt(cm.getLastVerifiedAt())
                    .joinedAt(cm.getJoinedAt())
                    .build());
        }

        return CircleSummaryResponse.builder()
                .id(circle.getId())
                .circleName(circle.getCircleName())
                .circleType(circle.getCircleType().name())
                .inviteCode(circle.getInviteCode())
                .rotationSeconds(circle.getRotationSeconds())
                .alertStatus(circle.getAlertStatus().name())
                .myMemberRole(myRole)
                .myDuressConfigured(myDuress)
                .members(memberDtos)
                .createdAt(circle.getCreatedAt())
                .build();
    }

    private String generateUniqueInviteCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder("VV-");
            for (int i = 0; i < 6; i++) {
                sb.append(INVITE_CHARS.charAt(RNG.nextInt(INVITE_CHARS.length())));
            }
            String code = sb.toString();
            if (circleRepository.findByInviteCode(code).isEmpty()) {
                return code;
            }
        }
        return "VV-" + System.currentTimeMillis();
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return UUID.randomUUID().toString().replace("-", "");
        }
    }
}
