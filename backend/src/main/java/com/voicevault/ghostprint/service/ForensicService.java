package com.voicevault.ghostprint.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.voicevault.ghostprint.dto.ForensicDtos.*;
import com.voicevault.ghostprint.engine.AudioForensicEngine;
import com.voicevault.ghostprint.entity.AudioForensicScan;
import com.voicevault.ghostprint.entity.User;
import com.voicevault.ghostprint.exception.BadRequestException;
import com.voicevault.ghostprint.repository.AudioForensicScanRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ForensicService {

    private final AudioForensicEngine forensicEngine;
    private final AudioForensicScanRepository scanRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public ForensicScanResponse scanAudio(
            MultipartFile file,
            User optionalUser,
            boolean unknownCaller,
            String callerNotes,
            boolean compressedPhoneCodec) {

        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Audio file is empty or missing");
        }

        byte[] rawBytes;
        try {
            rawBytes = file.getBytes();
        } catch (IOException e) {
            throw new BadRequestException("Failed to read uploaded audio stream");
        }

        String fileName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "recording.wav";
        AudioForensicEngine.EngineAnalysisResult result = forensicEngine.analyze(
                rawBytes, fileName, unknownCaller, callerNotes, compressedPhoneCodec
        );

        String timelineJson = toJson(result.anomalyTimeline());
        String waveformJson = toJson(result.waveformPreview());

        AudioForensicScan saved = scanRepository.save(AudioForensicScan.builder()
                .userId(optionalUser != null ? optionalUser.getId() : null)
                .fileName(fileName)
                .fileSha256Hash(result.fileSha256Hash())
                .channelMode(result.channelMode())
                .generatorSignature(result.generatorSignature())
                .durationMs(result.durationMs())
                .sampleRate(result.sampleRate())
                .jitterShimmerScore(result.metrics().getJitterShimmerScore())
                .highFreqAttenuationScore(result.metrics().getHighFreqAttenuationScore())
                .silenceFloorScore(result.metrics().getSilenceFloorScore())
                .replayArtifactScore(result.metrics().getReplayArtifactScore())
                .melEntropyScore(result.metrics().getMelEntropyScore())
                .zcrContinuityScore(result.metrics().getZcrContinuityScore())
                .contextRiskMultiplier(result.metrics().getContextRiskMultiplier())
                .aiProbabilityScore(result.aiProbabilityScore())
                .verdict(result.verdict())
                .anomalyTimelineJson(timelineJson)
                .waveformPreviewJson(waveformJson)
                .callerContextSummary(result.callerContextSummary())
                .build());

        return toResponse(saved, result.stepUpRecommendation(), result.decodingMethod(), result.metrics());
    }

    /**
     * Low-latency rolling speakerphone stream chunk analyzer (persists only if high-risk AI clone detected).
     */
    @Transactional
    public ForensicScanResponse analyzeLiveChunk(
            MultipartFile chunk,
            User optionalUser,
            boolean unknownCaller,
            String callerNotes,
            boolean compressedPhoneCodec) {
        if (chunk == null || chunk.isEmpty()) {
            throw new BadRequestException("Live audio chunk is empty");
        }
        byte[] rawBytes;
        try {
            rawBytes = chunk.getBytes();
        } catch (IOException e) {
            throw new BadRequestException("Failed to read live audio chunk");
        }

        String fileName = chunk.getOriginalFilename() != null ? chunk.getOriginalFilename() : "live_speakerphone_chunk.webm";
        var result = forensicEngine.analyze(rawBytes, fileName, unknownCaller, callerNotes, compressedPhoneCodec);

        Long persistedId = null;
        if (result.verdict() == AudioForensicScan.Verdict.HIGH_PROBABILITY_AI_CLONE) {
            AudioForensicScan saved = scanRepository.save(AudioForensicScan.builder()
                    .userId(optionalUser != null ? optionalUser.getId() : null)
                    .fileName("live_capture_" + Instant.now().toEpochMilli() + ".webm")
                    .fileSha256Hash(result.fileSha256Hash())
                    .channelMode(result.channelMode())
                    .generatorSignature(result.generatorSignature())
                    .durationMs(result.durationMs())
                    .sampleRate(result.sampleRate())
                    .jitterShimmerScore(result.metrics().getJitterShimmerScore())
                    .highFreqAttenuationScore(result.metrics().getHighFreqAttenuationScore())
                    .silenceFloorScore(result.metrics().getSilenceFloorScore())
                    .replayArtifactScore(result.metrics().getReplayArtifactScore())
                    .melEntropyScore(result.metrics().getMelEntropyScore())
                    .zcrContinuityScore(result.metrics().getZcrContinuityScore())
                    .contextRiskMultiplier(result.metrics().getContextRiskMultiplier())
                    .aiProbabilityScore(result.aiProbabilityScore())
                    .verdict(result.verdict())
                    .anomalyTimelineJson(toJson(result.anomalyTimeline()))
                    .waveformPreviewJson(toJson(result.waveformPreview()))
                    .callerContextSummary("Live Speakerphone Monitor | " + result.callerContextSummary())
                    .build());
            persistedId = saved.getId();
        }

        return ForensicScanResponse.builder()
                .id(persistedId)
                .fileName(fileName)
                .fileSha256Hash(result.fileSha256Hash())
                .channelMode(result.channelMode().name())
                .generatorSignature(result.generatorSignature().name())
                .durationMs(result.durationMs())
                .sampleRate(result.sampleRate())
                .aiProbabilityScore(result.aiProbabilityScore())
                .verdict(result.verdict().name())
                .stepUpRecommendation(result.stepUpRecommendation())
                .decodingMethod(result.decodingMethod())
                .metrics(result.metrics())
                .anomalyTimeline(result.anomalyTimeline())
                .waveformPreview(result.waveformPreview())
                .callerContextSummary(result.callerContextSummary())
                .createdAt(Instant.now())
                .build();
    }

    public byte[] generateSampleWav(String type) {
        return forensicEngine.synthesizeSampleWav(type);
    }

    public List<ForensicScanResponse> getUserScanHistory(User user) {
        return scanRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(scan -> toResponse(scan, defaultRecommendation(scan.getVerdict()), "ARCHIVED_SCAN", null))
                .toList();
    }

    private ForensicScanResponse toResponse(
            AudioForensicScan scan,
            String recommendation,
            String decodingMethod,
            DspMetricBreakdown liveMetrics) {

        DspMetricBreakdown metrics = liveMetrics != null ? liveMetrics : DspMetricBreakdown.builder()
                .pitchJitterScore(scan.getJitterShimmerScore())
                .pitchJitterDetail("Archived pitch-jitter stability score")
                .amplitudeShimmerScore(scan.getJitterShimmerScore())
                .amplitudeShimmerDetail("Archived amplitude-shimmer score")
                .jitterShimmerScore(scan.getJitterShimmerScore())
                .jitterShimmerDetail("Archived pitch-jitter & amplitude-shimmer score")
                .highFreqAttenuationScore(scan.getHighFreqAttenuationScore())
                .highFreqAttenuationDetail("Archived 8-10+ kHz upper-band attenuation score")
                .silenceFloorScore(scan.getSilenceFloorScore())
                .silenceFloorDetail("Archived silence-floor uniformity & micro-breath index")
                .replayArtifactScore(scan.getReplayArtifactScore())
                .replayArtifactDetail("Archived speaker-to-mic reverberation & comb-filtering score")
                .melEntropyScore(scan.getMelEntropyScore())
                .melEntropyDetail("Archived 16-band Mel spectral entropy score")
                .zcrContinuityScore(scan.getZcrContinuityScore())
                .zcrContinuityDetail("Archived ZCR & formant transition continuity")
                .contextRiskMultiplier(scan.getContextRiskMultiplier())
                .contextRiskDetail(scan.getCallerContextSummary())
                .build();

        return ForensicScanResponse.builder()
                .id(scan.getId())
                .fileName(scan.getFileName())
                .fileSha256Hash(scan.getFileSha256Hash())
                .channelMode(scan.getChannelMode().name())
                .generatorSignature(scan.getGeneratorSignature().name())
                .durationMs(scan.getDurationMs())
                .sampleRate(scan.getSampleRate())
                .aiProbabilityScore(scan.getAiProbabilityScore())
                .verdict(scan.getVerdict().name())
                .stepUpRecommendation(recommendation)
                .decodingMethod(decodingMethod)
                .metrics(metrics)
                .anomalyTimeline(fromJson(scan.getAnomalyTimelineJson(), new TypeReference<>() {}))
                .waveformPreview(fromJson(scan.getWaveformPreviewJson(), new TypeReference<>() {}))
                .callerContextSummary(scan.getCallerContextSummary())
                .createdAt(scan.getCreatedAt())
                .build();
    }

    private String defaultRecommendation(AudioForensicScan.Verdict verdict) {
        return switch (verdict) {
            case HIGH_PROBABILITY_AI_CLONE ->
                    "CRITICAL: High probability of neural voice clone. Verify out-of-band via Family Safe-Word.";
            case INCONCLUSIVE_STEP_UP_VERIFY ->
                    "STEP-UP VERIFY: Issue a one-time Anti-Replay Challenge before trusting caller.";
            case LIKELY_AUTHENTIC_HUMAN ->
                    "Organic acoustic markers detected; still confirm sensitive transfers via Safe-Word.";
        };
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "[]";
        }
    }

    private <T> List<T> fromJson(String json, TypeReference<List<T>> typeRef) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, typeRef);
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }
}
