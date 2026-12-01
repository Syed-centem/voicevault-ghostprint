package com.voicevault.ghostprint.config;

import com.voicevault.ghostprint.engine.AudioForensicEngine;
import com.voicevault.ghostprint.engine.SafeWordEngine;
import com.voicevault.ghostprint.entity.*;
import com.voicevault.ghostprint.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final TrustCircleRepository circleRepository;
    private final CircleMemberRepository memberRepository;
    private final AudioForensicScanRepository scanRepository;
    private final DuressAndScamIncidentRepository incidentRepository;
    private final PasswordEncoder passwordEncoder;
    private final SafeWordEngine safeWordEngine;
    private final AudioForensicEngine forensicEngine;

    @Override
    public void run(String... args) {
        log.info("Checking VoiceVault / GhostPrint seed state...");

        User demoUser = userRepository.findByEmail("demo@voicevault.ai").orElseGet(() ->
                userRepository.save(User.builder()
                        .fullName("Aarav Hussain")
                        .email("demo@voicevault.ai")
                        .passwordHash(passwordEncoder.encode("Demo@123"))
                        .role(User.Role.GUARDIAN_ADMIN)
                        .exposureRiskScore(58)
                        .publicPlatformsJson("[\"YouTube\",\"Instagram Reels\"]")
                        .build())
        );

        User parentUser = userRepository.findByEmail("mom@voicevault.ai").orElseGet(() ->
                userRepository.save(User.builder()
                        .fullName("Farida Hussain (Mom)")
                        .email("mom@voicevault.ai")
                        .passwordHash(passwordEncoder.encode("Demo@123"))
                        .role(User.Role.MEMBER)
                        .exposureRiskScore(24)
                        .publicPlatformsJson("[]")
                        .build())
        );

        User adminUser = userRepository.findByEmail("admin@voicevault.ai").orElseGet(() ->
                userRepository.save(User.builder()
                        .fullName("GhostPrint Threat Commander")
                        .email("admin@voicevault.ai")
                        .passwordHash(passwordEncoder.encode("Admin@123"))
                        .role(User.Role.SYSTEM_ADMIN)
                        .exposureRiskScore(18)
                        .publicPlatformsJson("[]")
                        .build())
        );

        String duressHash = safeWordEngine.hashPhraseSha256("Crimson-Shadow-River");

        // 1. Seed Family Circle: Hussain Family Shield
        if (circleRepository.findByInviteCode("VV-HUSSAIN").isEmpty()) {
            TrustCircle familyCircle = circleRepository.save(TrustCircle.builder()
                    .circleName("Hussain Family Shield")
                    .circleType(TrustCircle.CircleType.FAMILY_SHIELD)
                    .inviteCode("VV-HUSSAIN")
                    .encryptedSecretKey(safeWordEngine.generateEncryptedCircleSecret())
                    .rotationSeconds(60)
                    .alertStatus(TrustCircle.AlertStatus.NORMAL)
                    .createdByUserId(demoUser.getId())
                    .build());

            memberRepository.saveAll(List.of(
                    CircleMember.builder()
                            .circleId(familyCircle.getId())
                            .userId(demoUser.getId())
                            .memberRole(CircleMember.MemberRole.OWNER)
                            .duressPhraseHash(duressHash)
                            .lastVerifiedAt(Instant.now().minusSeconds(3600))
                            .build(),
                    CircleMember.builder()
                            .circleId(familyCircle.getId())
                            .userId(parentUser.getId())
                            .memberRole(CircleMember.MemberRole.MEMBER)
                            .duressPhraseHash(duressHash)
                            .lastVerifiedAt(Instant.now().minusSeconds(7200))
                            .build(),
                    CircleMember.builder()
                            .circleId(familyCircle.getId())
                            .userId(adminUser.getId())
                            .memberRole(CircleMember.MemberRole.MEMBER)
                            .duressPhraseHash(duressHash)
                            .build()
            ));
        }

        // 2. Seed Executive Circle: Codestrikers Wire Guard
        if (circleRepository.findByInviteCode("VV-EXEC01").isEmpty()) {
            TrustCircle execCircle = circleRepository.save(TrustCircle.builder()
                    .circleName("Codestrikers Wire Guard")
                    .circleType(TrustCircle.CircleType.EXECUTIVE_WIRE_GUARD)
                    .inviteCode("VV-EXEC01")
                    .encryptedSecretKey(safeWordEngine.generateEncryptedCircleSecret())
                    .rotationSeconds(60)
                    .alertStatus(TrustCircle.AlertStatus.NORMAL)
                    .createdByUserId(demoUser.getId())
                    .build());

            memberRepository.saveAll(List.of(
                    CircleMember.builder()
                            .circleId(execCircle.getId())
                            .userId(demoUser.getId())
                            .memberRole(CircleMember.MemberRole.OWNER)
                            .duressPhraseHash(duressHash)
                            .lastVerifiedAt(Instant.now().minusSeconds(1800))
                            .build(),
                    CircleMember.builder()
                            .circleId(execCircle.getId())
                            .userId(adminUser.getId())
                            .memberRole(CircleMember.MemberRole.MEMBER)
                            .duressPhraseHash(duressHash)
                            .build()
            ));
        }

        // 3. Seed historical forensic scans across all 3 verdicts
        if (scanRepository.count() < 3) {
            byte[] syntheticWav = forensicEngine.synthesizeSampleWav("AI_CLONE_VOCODER");
            var synRes = forensicEngine.analyze(
                    syntheticWav,
                    "urgent_accident_clone_sample.wav",
                    true,
                    "Urgent call claiming police custody and demanding immediate UPI transfer",
                    false
            );

            byte[] replayWav = forensicEngine.synthesizeSampleWav("REPLAY_ATTACK_SIMULATED");
            var repRes = forensicEngine.analyze(
                    replayWav,
                    "pstn_replay_inconclusive_check.wav",
                    true,
                    "Caller sounded echoing through speakerphone",
                    true
            );

            byte[] humanWav = forensicEngine.synthesizeSampleWav("NATURAL_HUMAN");
            var humRes = forensicEngine.analyze(
                    humanWav,
                    "family_callback_verified.wav",
                    false,
                    "Direct callback verification",
                    false
            );

            scanRepository.saveAll(List.of(
                    buildScanEntity(demoUser.getId(), "urgent_accident_clone_sample.wav", synRes, synRes.verdict()),
                    buildScanEntity(demoUser.getId(), "pstn_inconclusive_voice_note.wav", repRes,
                            AudioForensicScan.Verdict.INCONCLUSIVE_STEP_UP_VERIFY),
                    buildScanEntity(demoUser.getId(), "family_callback_verified.wav", humRes, humRes.verdict())
            ));
        }

        // 4. Seed active AI-voice scam & executive impersonation reports
        if (incidentRepository.count() == 0) {
            incidentRepository.saveAll(List.of(
                    DuressAndScamIncident.builder()
                            .reportedByUserId(demoUser.getId())
                            .incidentType(DuressAndScamIncident.IncidentType.AI_VOICE_EXTORTION)
                            .callerPhoneNumber("+91-98765-43210")
                            .extortedUpiId("officer.settlement88@okaxis")
                            .scamScriptSummary("Cloned son's voice using 4-second Instagram Reel audio, claiming fake road accident and demanding ₹45,000 via UPI within 10 minutes.")
                            .status(DuressAndScamIncident.IncidentStatus.VERIFIED_SCAM)
                            .confirmationCount(14)
                            .build(),
                    DuressAndScamIncident.builder()
                            .reportedByUserId(parentUser.getId())
                            .incidentType(DuressAndScamIncident.IncidentType.FAKE_AUTHORITY_CALL)
                            .callerPhoneNumber("+91-81234-99011")
                            .extortedUpiId("cbi.verification.desk@ybl")
                            .scamScriptSummary("Synthetic 'Digital Arrest' customs & cyber-police impersonation threatening arrest unless escrow transfer is sent immediately.")
                            .status(DuressAndScamIncident.IncidentStatus.VERIFIED_SCAM)
                            .confirmationCount(23)
                            .build(),
                    DuressAndScamIncident.builder()
                            .reportedByUserId(adminUser.getId())
                            .incidentType(DuressAndScamIncident.IncidentType.EXECUTIVE_IMPERSONATION)
                            .callerPhoneNumber("+44-7700-900412")
                            .extortedUpiId("ceo.urgent.wire@hdfcbank")
                            .scamScriptSummary("Executive CEO voice-clone deepfake requesting urgent vendor wire transfer bypassing normal finance approval.")
                            .status(DuressAndScamIncident.IncidentStatus.VERIFIED_SCAM)
                            .confirmationCount(11)
                            .build(),
                    DuressAndScamIncident.builder()
                            .reportedByUserId(demoUser.getId())
                            .incidentType(DuressAndScamIncident.IncidentType.PRE_RECORDED_REPLAY)
                            .callerPhoneNumber("+1-415-890-7741")
                            .extortedUpiId("fastbail.help@icici")
                            .scamScriptSummary("Repeated canned panic clip ('Mom please help, my phone is breaking up!') followed by fake lawyer demanding gift cards / UPI.")
                            .status(DuressAndScamIncident.IncidentStatus.ACTIVE_ALERT)
                            .confirmationCount(6)
                            .build()
            ));
        }

        log.info("VoiceVault / GhostPrint seed complete. Circles: VV-HUSSAIN, VV-EXEC01.");
    }

    private AudioForensicScan buildScanEntity(
            Long userId,
            String fileName,
            AudioForensicEngine.EngineAnalysisResult res,
            AudioForensicScan.Verdict verdictOverride) {
        return AudioForensicScan.builder()
                .userId(userId)
                .fileName(fileName)
                .fileSha256Hash(res.fileSha256Hash())
                .channelMode(res.channelMode())
                .generatorSignature(res.generatorSignature())
                .durationMs(res.durationMs())
                .sampleRate(res.sampleRate())
                .jitterShimmerScore(res.metrics().getJitterShimmerScore())
                .highFreqAttenuationScore(res.metrics().getHighFreqAttenuationScore())
                .silenceFloorScore(res.metrics().getSilenceFloorScore())
                .replayArtifactScore(res.metrics().getReplayArtifactScore())
                .melEntropyScore(res.metrics().getMelEntropyScore())
                .zcrContinuityScore(res.metrics().getZcrContinuityScore())
                .contextRiskMultiplier(res.metrics().getContextRiskMultiplier())
                .aiProbabilityScore(verdictOverride == AudioForensicScan.Verdict.INCONCLUSIVE_STEP_UP_VERIFY
                        ? 48.5 : res.aiProbabilityScore())
                .verdict(verdictOverride)
                .anomalyTimelineJson("[]")
                .waveformPreviewJson("[]")
                .callerContextSummary(res.callerContextSummary())
                .build();
    }
}
