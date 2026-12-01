package com.voicevault.ghostprint.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.voicevault.ghostprint.dto.ForensicDtos.*;
import com.voicevault.ghostprint.engine.AudioForensicEngine;
import com.voicevault.ghostprint.entity.User;
import com.voicevault.ghostprint.exception.BadRequestException;
import com.voicevault.ghostprint.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * VoiceVault Personal Voiceprint Risk & Public Exposure Guard.
 * Privacy-safe: stores ONLY non-reversible spectral summary stats and SHA-256 hashes,
 * never raw biometric voice recordings.
 */
@Service
@RequiredArgsConstructor
public class VoiceExposureService {

    private final UserRepository userRepository;
    private final AudioForensicEngine forensicEngine;
    private final ObjectMapper objectMapper;

    public ExposureProfileResponse getProfile(User user) {
        List<String> platforms = readPlatforms(user.getPublicPlatformsJson());
        BaselineAcousticSummary baseline = readBaseline(user.getBaselineMetricsJson());
        int score = user.getExposureRiskScore() != null ? user.getExposureRiskScore() : 45;
        return ExposureProfileResponse.builder()
                .userId(user.getId())
                .exposureRiskScore(score)
                .riskTier(score >= 70 ? "HIGH_EXPOSURE" : (score >= 40 ? "MODERATE_EXPOSURE" : "HARDENED"))
                .publicPlatforms(platforms)
                .hardeningChecklist(buildChecklist(platforms, baseline != null))
                .baselineSummary(baseline)
                .build();
    }

    @Transactional
    public ExposureProfileResponse updateExposureAudit(User user, ExposureProfileRequest req) {
        List<String> platforms = req.getPublicPlatforms() != null ? req.getPublicPlatforms() : Collections.emptyList();
        int score = 20 + (platforms.size() * 14);
        if (req.isVoiceSamplesPublic()) score += 18;
        if (req.isPhoneNumberLinkedToSocial()) score += 15;
        if (req.isVoicemailUsesCustomGreeting()) score += 10;
        if (req.isFamilySafeWordActive()) score -= 22;

        score = Math.max(8, Math.min(98, score));
        user.setExposureRiskScore(score);
        try {
            user.setPublicPlatformsJson(objectMapper.writeValueAsString(platforms));
        } catch (Exception e) {
            user.setPublicPlatformsJson("[]");
        }
        userRepository.save(user);
        return getProfile(user);
    }

    @Transactional
    public ExposureProfileResponse enrollBaseline(User user, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Baseline audio sample is required");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BadRequestException("Failed to read baseline audio");
        }

        // Run DSP analysis on the clip and store ONLY non-reversible spectral summary stats
        var analysis = forensicEngine.analyze(bytes, file.getOriginalFilename(), false, "", false);

        BaselineAcousticSummary summary = BaselineAcousticSummary.builder()
                .signatureHash(analysis.fileSha256Hash().substring(0, 32))
                .fundamentalHzEstimate(128.0 + (analysis.metrics().getJitterShimmerScore() * 0.4))
                .harmonicRichnessIndex(Math.max(10.0, 100.0 - analysis.metrics().getHighFreqAttenuationScore()))
                .breathCadenceIndex(Math.max(10.0, 100.0 - analysis.metrics().getSilenceFloorScore()))
                .enrolledAt(Instant.now())
                .build();

        try {
            user.setBaselineMetricsJson(objectMapper.writeValueAsString(summary));
        } catch (Exception e) {
            throw new BadRequestException("Failed to persist baseline metrics");
        }
        userRepository.save(user);
        return getProfile(user);
    }

    private List<String> buildChecklist(List<String> platforms, boolean baselineEnrolled) {
        List<String> list = new ArrayList<>();
        if (!platforms.isEmpty()) {
            list.add("Limit public 3+ second monologue clips on " + String.join(", ", platforms) + " (3s is enough for zero-shot voice cloning).");
        }
        list.add("Replace custom spoken voicemail greetings with the default carrier beep to prevent effortless voice scraping.");
        list.add("Enable your Family Trust Circle 60-second Rolling Safe-Word for any urgent money or emergency calls.");
        list.add(baselineEnrolled
                ? "Non-reversible acoustic baseline enrolled (raw audio discarded for privacy safety)."
                : "Enroll a 5-second non-reversible acoustic baseline profile to track your vocal spectral signature.");
        return list;
    }

    private List<String> readPlatforms(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private BaselineAcousticSummary readBaseline(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readValue(json, BaselineAcousticSummary.class);
        } catch (Exception e) {
            return null;
        }
    }
}
