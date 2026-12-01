package com.voicevault.ghostprint.engine;

import com.voicevault.ghostprint.dto.ForensicDtos.*;
import com.voicevault.ghostprint.entity.AudioForensicScan;
import org.springframework.stereotype.Component;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/**
 * 8-Metric Physiological, Spectral & Replay-Attack DSP Engine.
 * - Automatic WIDEBAND_STUDIO vs TELEPHONY_8KHZ channel calibration.
 * - 25ms Hamming-windowed overlapping frames (10ms hop) + Radix-2 Cooley-Tukey FFT.
 * - Pitch-Jitter, Amplitude Shimmer, High-Frequency Attenuation, Silence Floor,
 *   Acoustic Speaker-to-Mic Replay Reverberation, Mel-Band Entropy, Formant/ZCR Continuity,
 *   and Call-Context Risk Multiplier.
 */
@Component
public class AudioForensicEngine {

    private static final int DEFAULT_FALLBACK_SAMPLE_RATE = 16000;
    private static final int MAX_ANALYSIS_SECONDS = 30;
    private static final int WAVEFORM_BINS = 96;

    private static final List<String> EXTORTION_KEYWORDS = List.of(
            "accident", "police", "digital arrest", "send upi", "upi immediately",
            "customs", "cbi", "arrest", "hospital", "bail", "kidnap", "ransom",
            "urgent money", "transfer now", "account frozen", "narcotics",
            "wire transfer", "ceo", "urgent invoice", "confidential acquisition", "swift"
    );

    public record EngineAnalysisResult(
            String fileSha256Hash,
            AudioForensicScan.ChannelMode channelMode,
            AudioForensicScan.GeneratorSignature generatorSignature,
            long durationMs,
            int sampleRate,
            String decodingMethod,
            DspMetricBreakdown metrics,
            double aiProbabilityScore,
            AudioForensicScan.Verdict verdict,
            String stepUpRecommendation,
            List<AnomalySegment> anomalyTimeline,
            List<WaveformBin> waveformPreview,
            String callerContextSummary
    ) {}

    public EngineAnalysisResult analyze(
            byte[] rawBytes,
            String fileName,
            boolean unknownCaller,
            String callerTranscriptOrNotes,
            boolean compressedPhoneCodec) {

        String sha256 = sha256Hex(rawBytes);
        DecodedAudio decoded = decodeToNormalizedMonoPcm(rawBytes, fileName);
        double[] samples = decoded.samples();
        int sampleRate = decoded.sampleRate();

        if (samples.length < sampleRate / 4) {
            double[] padded = new double[Math.max(samples.length, sampleRate / 2)];
            System.arraycopy(samples, 0, padded, 0, samples.length);
            samples = padded;
        }

        AudioForensicScan.ChannelMode channelMode = (compressedPhoneCodec || sampleRate <= 16000)
                ? AudioForensicScan.ChannelMode.TELEPHONY_8KHZ
                : AudioForensicScan.ChannelMode.WIDEBAND_STUDIO;

        long durationMs = Math.round((samples.length * 1000.0) / sampleRate);

        int frameSize = Math.max(256, nextPowerOfTwo((int) Math.round(sampleRate * 0.025)));
        int hopSize = Math.max(128, (int) Math.round(sampleRate * 0.010));
        double[] hamming = buildHammingWindow(frameSize);

        List<FrameFeatures> frames = extractFrameFeatures(samples, sampleRate, frameSize, hopSize, hamming);

        // 1 & 2. Pitch-Jitter & Amplitude Shimmer Micro-Variations
        JitterShimmerResult jitterRes = computeJitterAndShimmer(frames);

        // 3. High-Frequency Spectral Attenuation Ratio (8-10+ kHz, channel-calibrated!)
        HighFreqResult highFreqRes = computeHighFreqAttenuation(frames, sampleRate, channelMode);

        // 4. Silence-Floor Uniformity & Micro-Breath Detector
        SilenceFloorResult silenceRes = computeSilenceFloorIndex(frames);

        // 5. Acoustic Replay-Attack Detector (Speaker-to-Mic Reverberation / Comb Filtering)
        ReplayResult replayRes = computeReplayArtifactScore(samples, frames, sampleRate);

        // 6. Mel-Band Energy Entropy
        MelEntropyResult melRes = computeMelBandEntropy(frames);

        // 7. ZCR & Formant Transition Continuity
        ZcrContinuityResult zcrRes = computeZcrContinuity(frames);

        // 8. Call-Context & Behavioral Risk Multiplier
        ContextRiskResult contextRes = computeContextMultiplier(unknownCaller, callerTranscriptOrNotes, compressedPhoneCodec);

        double combinedJitterShimmer = (jitterRes.pitchSpoofScore() * 0.55) + (jitterRes.shimmerSpoofScore() * 0.45);

        // Channel-aware weighted ensemble
        double hfWeight = (channelMode == AudioForensicScan.ChannelMode.TELEPHONY_8KHZ) ? 0.10 : 0.22;
        double jitterWeight = 0.22;
        double silenceWeight = 0.19;
        double replayWeight = 0.22;
        double melWeight = (channelMode == AudioForensicScan.ChannelMode.TELEPHONY_8KHZ) ? 0.15 : 0.13;
        double zcrWeight = 1.0 - (hfWeight + jitterWeight + silenceWeight + replayWeight + melWeight);

        double rawAcousticScore =
                (combinedJitterShimmer * jitterWeight) +
                (highFreqRes.spoofScore() * hfWeight) +
                (silenceRes.spoofScore() * silenceWeight) +
                (replayRes.spoofScore() * replayWeight) +
                (melRes.spoofScore() * melWeight) +
                (zcrRes.spoofScore() * zcrWeight);

        // Boost if strong single-family signature is unmistakably synthetic
        double dominantArtifact = Math.max(
                replayRes.spoofScore(),
                Math.max(combinedJitterShimmer, silenceRes.spoofScore())
        );
        if (dominantArtifact >= 82.0 && rawAcousticScore < 72.0) {
            rawAcousticScore = (rawAcousticScore * 0.55) + (dominantArtifact * 0.45);
        }

        double calibratedScore = Math.min(99.4, Math.max(2.1, rawAcousticScore * contextRes.multiplier()));
        calibratedScore = round2(calibratedScore);

        AudioForensicScan.Verdict verdict;
        String stepUpRecommendation;
        if (calibratedScore >= 65.0) {
            verdict = AudioForensicScan.Verdict.HIGH_PROBABILITY_AI_CLONE;
            stepUpRecommendation = "CRITICAL: Hang up immediately. Do NOT trust the voiceprint alone. " +
                    "Verify via your Trust Circle Rolling Safe-Word or call back on their saved contact number.";
        } else if (calibratedScore >= 30.0) {
            verdict = AudioForensicScan.Verdict.INCONCLUSIVE_STEP_UP_VERIFY;
            stepUpRecommendation = "STEP-UP VERIFICATION REQUIRED: Narrowband telephony or partial synthetic markers detected. " +
                    "Issue a one-time Anti-Replay Challenge or verify the 3-word Rolling Safe-Phrase before taking action.";
        } else {
            verdict = AudioForensicScan.Verdict.LIKELY_AUTHENTIC_HUMAN;
            stepUpRecommendation = "Organic glottal micro-variations, breath floor, and Mel entropy align with authentic human speech. " +
                    "Still confirm financial or wire requests via your Family/Executive Safe-Word.";
        }

        AudioForensicScan.GeneratorSignature signature = classifyGeneratorSignature(
                verdict, replayRes.spoofScore(), highFreqRes.spoofScore(), combinedJitterShimmer, silenceRes.spoofScore()
        );

        List<AnomalySegment> anomalyTimeline = buildAnomalyTimeline(frames, sampleRate, hopSize, replayRes.spoofScore());
        List<WaveformBin> waveformPreview = buildWaveformBins(samples, sampleRate, anomalyTimeline);

        DspMetricBreakdown metrics = DspMetricBreakdown.builder()
                .pitchJitterScore(round2(jitterRes.pitchSpoofScore()))
                .pitchJitterDetail(jitterRes.pitchDetail())
                .amplitudeShimmerScore(round2(jitterRes.shimmerSpoofScore()))
                .amplitudeShimmerDetail(jitterRes.shimmerDetail())
                .jitterShimmerScore(round2(combinedJitterShimmer))
                .jitterShimmerDetail(jitterRes.pitchDetail() + " | " + jitterRes.shimmerDetail())
                .highFreqAttenuationScore(round2(highFreqRes.spoofScore()))
                .highFreqAttenuationDetail(highFreqRes.detail())
                .silenceFloorScore(round2(silenceRes.spoofScore()))
                .silenceFloorDetail(silenceRes.detail())
                .replayArtifactScore(round2(replayRes.spoofScore()))
                .replayArtifactDetail(replayRes.detail())
                .melEntropyScore(round2(melRes.spoofScore()))
                .melEntropyDetail(melRes.detail())
                .zcrContinuityScore(round2(zcrRes.spoofScore()))
                .zcrContinuityDetail(zcrRes.detail())
                .contextRiskMultiplier(round2(contextRes.multiplier()))
                .contextRiskDetail(contextRes.detail())
                .build();

        return new EngineAnalysisResult(
                sha256,
                channelMode,
                signature,
                durationMs,
                sampleRate,
                decoded.decodingMethod(),
                metrics,
                calibratedScore,
                verdict,
                stepUpRecommendation,
                anomalyTimeline,
                waveformPreview,
                contextRes.summary()
        );
    }

    private AudioForensicScan.GeneratorSignature classifyGeneratorSignature(
            AudioForensicScan.Verdict verdict,
            double replayScore,
            double hfScore,
            double jitterScore,
            double silenceScore) {
        if (verdict == AudioForensicScan.Verdict.LIKELY_AUTHENTIC_HUMAN && replayScore < 55.0) {
            return AudioForensicScan.GeneratorSignature.ORGANIC_HUMAN_PROSODY;
        }
        if (replayScore >= 65.0 && replayScore >= hfScore && replayScore >= jitterScore) {
            return AudioForensicScan.GeneratorSignature.ACOUSTIC_REPLAY_LOOP;
        }
        if (hfScore >= jitterScore && hfScore >= silenceScore && hfScore >= 65.0) {
            return AudioForensicScan.GeneratorSignature.HIGH_FREQ_CUTOFF;
        }
        if (jitterScore >= 55.0 || silenceScore >= 60.0) {
            return AudioForensicScan.GeneratorSignature.NEURAL_VOCODER_SMOOTHING;
        }
        return AudioForensicScan.GeneratorSignature.ORGANIC_HUMAN_PROSODY;
    }

    /**
     * Built-in Server WAV Synthesizer supporting 3 test presets:
     * NATURAL_HUMAN, AI_CLONE_VOCODER, and REPLAY_ATTACK_SIMULATED.
     */
    public byte[] synthesizeSampleWav(String type) {
        int sampleRate = 22050;
        double durationSec = 4.0;
        int totalSamples = (int) (sampleRate * durationSec);
        double[] pcm = new double[totalSamples];

        String normalized = type == null ? "" : type.trim().toUpperCase();
        boolean isReplay = normalized.contains("REPLAY");
        boolean isSyntheticClone = !isReplay && (normalized.contains("CLONE") || normalized.contains("SYNTHETIC") || normalized.contains("VOCODER"));

        Random rng = new Random(isReplay ? 777L : (isSyntheticClone ? 404L : 2026L));

        if (!isSyntheticClone && !isReplay) {
            // NATURAL_HUMAN: organic pitch jitter, shimmer, harmonics up to 10.5kHz, micro-breath pauses
            double phase = 0.0;
            for (int i = 0; i < totalSamples; i++) {
                double t = (double) i / sampleRate;
                boolean inPause = (t > 1.22 && t < 1.50) || (t > 2.72 && t < 2.98);
                if (inPause) {
                    double breathEnv = Math.sin(Math.PI * ((t % 1.5) / 0.3));
                    pcm[i] = (rng.nextGaussian() * 0.012) + (rng.nextGaussian() * 0.020 * Math.abs(breathEnv));
                } else {
                    double f0 = 138.0 + 19.0 * Math.sin(2 * Math.PI * 0.65 * t) + (rng.nextGaussian() * 2.5);
                    phase += 2.0 * Math.PI * f0 / sampleRate;
                    double shimmerEnv = 0.55 + 0.20 * Math.sin(2 * Math.PI * 3.1 * t) + (rng.nextGaussian() * 0.048);

                    double signal = 0.0;
                    for (int h = 1; h <= 45; h++) {
                        double freq = f0 * h;
                        if (freq > 10500) break;
                        double formantBoost = 1.0
                                + 1.4 * Math.exp(-Math.pow((freq - 650) / 280.0, 2))
                                + 1.1 * Math.exp(-Math.pow((freq - 1850) / 420.0, 2))
                                + 0.7 * Math.exp(-Math.pow((freq - 8800) / 1100.0, 2));
                        signal += (formantBoost / Math.pow(h, 0.86)) * Math.sin(h * phase + (h * 0.17));
                    }
                    signal = (signal * 0.16 * shimmerEnv) + (rng.nextGaussian() * 0.015);
                    pcm[i] = Math.tanh(signal);
                }
            }
        } else if (isSyntheticClone) {
            // AI_CLONE_VOCODER: hyper-periodic F0, sharp >5.2 kHz cutoff, dead digital zero silence, splice spikes
            double phase = 0.0;
            for (int i = 0; i < totalSamples; i++) {
                double t = (double) i / sampleRate;
                boolean digitalSilence = (t > 1.15 && t < 1.52) || (t > 2.65 && t < 3.05);
                if (digitalSilence) {
                    pcm[i] = 0.0;
                } else {
                    double f0 = 145.0;
                    phase += 2.0 * Math.PI * f0 / sampleRate;
                    double signal = 0.0;
                    for (int h = 1; h <= 34; h++) {
                        double freq = f0 * h;
                        if (freq > 5200) break;
                        signal += (1.0 / Math.pow(h, 1.05)) * Math.sin(h * phase);
                    }
                    if (Math.abs(t - 0.80) < 0.012 || Math.abs(t - 2.10) < 0.012) {
                        signal += 0.45 * Math.sin(2 * Math.PI * 3400 * t);
                    }
                    pcm[i] = Math.max(-0.95, Math.min(0.95, signal * 0.34));
                }
            }
        } else {
            // REPLAY_ATTACK_SIMULATED: cloned speech played from speaker into microphone with room comb-filtering
            double[] dry = new double[totalSamples];
            double phase = 0.0;
            for (int i = 0; i < totalSamples; i++) {
                double t = (double) i / sampleRate;
                boolean pause = (t > 1.30 && t < 1.55) || (t > 2.80 && t < 3.02);
                if (pause) {
                    dry[i] = rng.nextGaussian() * 0.002;
                } else {
                    double f0 = 152.0 + 10.0 * Math.sin(2 * Math.PI * 0.9 * t);
                    phase += 2.0 * Math.PI * f0 / sampleRate;
                    double sig = 0.0;
                    for (int h = 1; h <= 28; h++) {
                        double freq = f0 * h;
                        if (freq > 6200) break;
                        sig += (1.0 / Math.pow(h, 0.98)) * Math.sin(h * phase);
                    }
                    dry[i] = sig * 0.24;
                }
            }
            // Convolve with speaker-to-mic acoustic room reflections (comb-filtering at 11ms, 19ms, 29ms)
            int d1 = (int) (0.011 * sampleRate);
            int d2 = (int) (0.019 * sampleRate);
            int d3 = (int) (0.029 * sampleRate);
            for (int i = 0; i < totalSamples; i++) {
                double v = dry[i];
                if (i >= d1) v += 0.52 * dry[i - d1];
                if (i >= d2) v += 0.36 * dry[i - d2];
                if (i >= d3) v += 0.22 * dry[i - d3];
                pcm[i] = Math.tanh(v * 0.72);
            }
        }

        return encodePcmToWav(pcm, sampleRate);
    }

    private DecodedAudio decodeToNormalizedMonoPcm(byte[] rawBytes, String fileName) {
        try (AudioInputStream ais = AudioSystem.getAudioInputStream(new ByteArrayInputStream(rawBytes))) {
            AudioFormat baseFormat = ais.getFormat();
            float rate = baseFormat.getSampleRate() > 0 ? baseFormat.getSampleRate() : DEFAULT_FALLBACK_SAMPLE_RATE;
            AudioFormat targetFormat = new AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED,
                    rate,
                    16,
                    1,
                    2,
                    rate,
                    false
            );
            try (AudioInputStream pcmStream = AudioSystem.getAudioInputStream(targetFormat, ais)) {
                byte[] pcmBytes = pcmStream.readAllBytes();
                int sampleRate = (int) targetFormat.getSampleRate();
                double[] samples = convert16BitLittleEndianToDouble(pcmBytes, sampleRate * MAX_ANALYSIS_SECONDS);
                normalizeInPlace(samples);
                return new DecodedAudio(samples, sampleRate, "JAVA_AUDIO_SYSTEM_PCM");
            }
        } catch (Exception ignored) {
            // Byte-stream PCM fallback for .mp3 / .ogg / .webm browser streams
        }

        int headerOffset = Math.min(rawBytes.length / 6, 128);
        int usableBytes = Math.max(0, rawBytes.length - headerOffset);
        int maxSamples = DEFAULT_FALLBACK_SAMPLE_RATE * MAX_ANALYSIS_SECONDS;
        int sampleCount = Math.min(maxSamples, Math.max(usableBytes / 2, rawBytes.length));
        double[] samples = new double[Math.max(1, sampleCount)];

        if (usableBytes >= 2) {
            for (int i = 0; i < sampleCount && (headerOffset + i * 2 + 1) < rawBytes.length; i++) {
                int low = rawBytes[headerOffset + i * 2] & 0xFF;
                int high = rawBytes[headerOffset + i * 2 + 1];
                short val = (short) ((high << 8) | low);
                samples[i] = val / 32768.0;
            }
        } else {
            for (int i = 0; i < rawBytes.length && i < samples.length; i++) {
                samples[i] = ((rawBytes[i] & 0xFF) - 128) / 128.0;
            }
        }
        normalizeInPlace(samples);
        String ext = (fileName != null && fileName.contains("."))
                ? fileName.substring(fileName.lastIndexOf('.') + 1).toUpperCase()
                : "STREAM";
        return new DecodedAudio(samples, DEFAULT_FALLBACK_SAMPLE_RATE, "BYTE_STREAM_DECODER_" + ext);
    }

    private double[] convert16BitLittleEndianToDouble(byte[] pcmBytes, int maxSamples) {
        int count = Math.min(maxSamples, pcmBytes.length / 2);
        double[] out = new double[Math.max(1, count)];
        ByteBuffer bb = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < count; i++) {
            out[i] = bb.getShort() / 32768.0;
        }
        return out;
    }

    private void normalizeInPlace(double[] samples) {
        double maxAbs = 0.0;
        for (double s : samples) {
            double a = Math.abs(s);
            if (a > maxAbs) maxAbs = a;
        }
        if (maxAbs > 1e-6) {
            for (int i = 0; i < samples.length; i++) {
                samples[i] /= maxAbs;
            }
        }
    }

    private List<FrameFeatures> extractFrameFeatures(
            double[] samples, int sampleRate, int frameSize, int hopSize, double[] hamming) {
        List<FrameFeatures> list = new ArrayList<>();
        double[] prevSpectrum = null;

        for (int start = 0; start + frameSize <= samples.length; start += hopSize) {
            double[] windowed = new double[frameSize];
            double energySum = 0.0;
            int zeroCrossings = 0;
            double prevVal = samples[start];

            for (int i = 0; i < frameSize; i++) {
                double raw = samples[start + i];
                energySum += raw * raw;
                if (i > 0 && ((raw >= 0 && prevVal < 0) || (raw < 0 && prevVal >= 0))) {
                    zeroCrossings++;
                }
                prevVal = raw;
                windowed[i] = raw * hamming[i];
            }

            double rms = Math.sqrt(energySum / frameSize);
            double zcr = (double) zeroCrossings / frameSize;
            double[] mag = fftMagnitude(windowed);

            double midEnergy = 0.0;
            double highEnergy = 0.0;
            int nyquistBins = mag.length;
            double binHz = (double) sampleRate / frameSize;
            int highCutoffStart = sampleRate >= 18000 ? (int) (7500.0 / binHz) : (int) (nyquistBins * 0.68);

            // 16-band Mel-like energy entropy
            double[] bandEnergies = new double[16];
            double totalBandEnergy = 0.0;
            for (int b = 1; b < nyquistBins; b++) {
                double freq = b * binHz;
                double p = mag[b] * mag[b];
                if (freq >= 300.0 && freq <= 4000.0) midEnergy += p;
                else if (b >= highCutoffStart) highEnergy += p;

                if (freq >= 80.0 && freq <= Math.min(7500.0, sampleRate / 2.0)) {
                    double melNorm = (2595.0 * Math.log10(1.0 + freq / 700.0)) / 2850.0;
                    int bandIdx = Math.min(15, Math.max(0, (int) (melNorm * 16)));
                    bandEnergies[bandIdx] += p;
                    totalBandEnergy += p;
                }
            }

            double melEntropy = 0.0;
            if (totalBandEnergy > 1e-12) {
                for (double be : bandEnergies) {
                    if (be > 0) {
                        double prob = be / totalBandEnergy;
                        melEntropy -= prob * (Math.log(prob) / Math.log(2));
                    }
                }
            }

            double highRatio = (midEnergy > 1e-12) ? (highEnergy / midEnergy) : 0.0;

            double spectralFlux = 0.0;
            if (prevSpectrum != null) {
                for (int b = 0; b < nyquistBins; b++) {
                    double diff = mag[b] - prevSpectrum[b];
                    spectralFlux += diff * diff;
                }
                spectralFlux = Math.sqrt(spectralFlux / nyquistBins);
            }
            prevSpectrum = mag;

            // Spectral comb-filtering variance in 300-3500 Hz
            double combRipple = computeSpectralCombRipple(mag, binHz);

            double f0PeriodSamples = estimatePitchPeriod(windowed, sampleRate, rms);
            double timeSec = (double) start / sampleRate;

            list.add(new FrameFeatures(timeSec, rms, zcr, highRatio, spectralFlux, f0PeriodSamples, melEntropy, combRipple));
        }
        return list;
    }

    private double computeSpectralCombRipple(double[] mag, double binHz) {
        int startBin = Math.max(2, (int) (300.0 / binHz));
        int endBin = Math.min(mag.length - 2, (int) (3500.0 / binHz));
        if (endBin <= startBin + 4) return 0.0;
        double sumDiff = 0.0;
        double sumMag = 0.0;
        for (int b = startBin + 1; b < endBin; b++) {
            sumDiff += Math.abs(mag[b] - mag[b - 1]);
            sumMag += mag[b];
        }
        return sumMag > 1e-9 ? (sumDiff / sumMag) : 0.0;
    }

    private double estimatePitchPeriod(double[] frame, int sampleRate, double rms) {
        if (rms < 0.03) return -1.0;
        int minLag = Math.max(10, sampleRate / 360);
        int maxLag = Math.min(frame.length / 2, sampleRate / 65);
        double bestCorr = 0.0;
        int bestLag = -1;

        for (int lag = minLag; lag <= maxLag; lag++) {
            double num = 0.0;
            double den1 = 0.0;
            double den2 = 0.0;
            for (int i = 0; i < frame.length - lag; i++) {
                num += frame[i] * frame[i + lag];
                den1 += frame[i] * frame[i];
                den2 += frame[i + lag] * frame[i + lag];
            }
            double denom = Math.sqrt(den1 * den2);
            double corr = (denom > 1e-9) ? (num / denom) : 0.0;
            if (corr > bestCorr) {
                bestCorr = corr;
                bestLag = lag;
            }
        }
        return bestCorr > 0.45 ? bestLag : -1.0;
    }

    private JitterShimmerResult computeJitterAndShimmer(List<FrameFeatures> frames) {
        List<Double> periodDiffs = new ArrayList<>();
        List<Double> ampDiffs = new ArrayList<>();
        double prevPeriod = -1.0;
        double prevRms = -1.0;

        for (FrameFeatures f : frames) {
            if (f.f0PeriodSamples() > 0) {
                if (prevPeriod > 0) {
                    periodDiffs.add(Math.abs(f.f0PeriodSamples() - prevPeriod) / ((f.f0PeriodSamples() + prevPeriod) / 2.0));
                }
                if (prevRms > 0.03) {
                    ampDiffs.add(Math.abs(f.rms() - prevRms) / ((f.rms() + prevRms) / 2.0));
                }
                prevPeriod = f.f0PeriodSamples();
                prevRms = f.rms();
            } else {
                prevPeriod = -1.0;
            }
        }

        double avgJitter = periodDiffs.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        double avgShimmer = ampDiffs.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);

        double pitchSpoof;
        String pitchDetail;
        if (periodDiffs.size() < 5) {
            pitchSpoof = 46.0;
            pitchDetail = String.format("Limited voiced pitch transitions (%d).", periodDiffs.size());
        } else if (avgJitter < 0.0055) {
            pitchSpoof = 89.0 - Math.min(20.0, avgJitter * 3000.0);
            pitchDetail = String.format("Hyper-periodic neural F0 contour (jitter %.2f%% — lacks glottal micro-tremor).", avgJitter * 100);
        } else if (avgJitter > 0.14) {
            pitchSpoof = 72.0;
            pitchDetail = String.format("Phase-vocoder pitch instability (jitter %.2f%%).", avgJitter * 100);
        } else {
            pitchSpoof = Math.max(8.0, 26.0 - Math.min(18.0, avgJitter * 420.0));
            pitchDetail = String.format("Organic human glottal pitch jitter (%.2f%%).", avgJitter * 100);
        }

        double shimmerSpoof;
        String shimmerDetail;
        if (ampDiffs.size() < 5) {
            shimmerSpoof = 45.0;
            shimmerDetail = "Insufficient voiced amplitude envelopes.";
        } else if (avgShimmer < 0.045) {
            shimmerSpoof = 84.0 - Math.min(18.0, avgShimmer * 300.0);
            shimmerDetail = String.format("Over-smoothed TTS amplitude envelope (shimmer %.2f%%).", avgShimmer * 100);
        } else {
            shimmerSpoof = Math.max(10.0, 28.0 - Math.min(18.0, avgShimmer * 180.0));
            shimmerDetail = String.format("Healthy cycle-to-cycle amplitude shimmer (%.2f%%).", avgShimmer * 100);
        }

        return new JitterShimmerResult(clamp0To100(pitchSpoof), pitchDetail, clamp0To100(shimmerSpoof), shimmerDetail);
    }

    private HighFreqResult computeHighFreqAttenuation(
            List<FrameFeatures> frames, int sampleRate, AudioForensicScan.ChannelMode mode) {
        double avgRatio = frames.stream()
                .filter(f -> f.rms() > 0.04)
                .mapToDouble(FrameFeatures::highFreqRatio)
                .average()
                .orElse(0.0);

        if (mode == AudioForensicScan.ChannelMode.TELEPHONY_8KHZ) {
            double score = avgRatio < 0.001 ? 36.0 : 18.0;
            return new HighFreqResult(
                    score,
                    String.format("TELEPHONY_8KHZ mode (%d Hz): upper-band attenuation discounted to prevent PSTN false positives.", sampleRate)
            );
        }

        double spoofScore;
        String detail;
        if (avgRatio < 0.0025) {
            spoofScore = 92.0;
            detail = String.format("Severe >7.5 kHz spectral cutoff (ratio %.4f @ %d Hz) — neural TTS vocoder ceiling.", avgRatio, sampleRate);
        } else if (avgRatio < 0.012) {
            spoofScore = 62.0;
            detail = String.format("Moderate upper-harmonic roll-off (ratio %.4f @ %d Hz).", avgRatio, sampleRate);
        } else {
            spoofScore = Math.max(6.0, 24.0 - Math.min(18.0, avgRatio * 350.0));
            detail = String.format("Rich 8–10+ kHz human vocal harmonics preserved (ratio %.4f).", avgRatio);
        }
        return new HighFreqResult(clamp0To100(spoofScore), detail);
    }

    private SilenceFloorResult computeSilenceFloorIndex(List<FrameFeatures> frames) {
        List<Double> pauseRms = frames.stream()
                .filter(f -> f.rms() < 0.045)
                .map(FrameFeatures::rms)
                .toList();

        if (pauseRms.size() < 4) {
            return new SilenceFloorResult(
                    38.0,
                    "Continuous speech with minimal pauses; micro-breath floor verification inconclusive."
            );
        }

        double mean = pauseRms.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        double std = Math.sqrt(pauseRms.stream().mapToDouble(v -> Math.pow(v - mean, 2)).average().orElse(0.0));

        double spoofScore;
        String detail;
        if (mean < 0.0015 && std < 0.0012) {
            spoofScore = 94.0;
            detail = String.format("Digital zero-variance silence floor (%d frames, σ=%.5f) lacking inhalation micro-breaths.", pauseRms.size(), std);
        } else if (std < 0.0038) {
            spoofScore = 68.0;
            detail = String.format("Low pause-floor variance (σ=%.5f); weak breathing signature.", std);
        } else {
            spoofScore = Math.max(7.0, 25.0 - Math.min(18.0, std * 1200.0));
            detail = String.format("Organic ambient & inhalation breath floor (%d frames, σ=%.5f).", pauseRms.size(), std);
        }
        return new SilenceFloorResult(clamp0To100(spoofScore), detail);
    }

    /**
     * Acoustic Replay-Attack Detector (Speaker-to-Mic Reverberation & Cepstral Echo).
     * Uses log-spectrum cepstral ripple (excluding fundamental pitch F0 harmonics)
     * plus cross-band spectral variance so organic voiced vowels do NOT false-trigger.
     */
    private ReplayResult computeReplayArtifactScore(double[] samples, List<FrameFeatures> frames, int sampleRate) {
        // Compute average voiced F0 period in ms so we ignore natural glottal pitch harmonics
        double avgF0Samples = frames.stream()
                .filter(f -> f.f0PeriodSamples() > 0)
                .mapToDouble(FrameFeatures::f0PeriodSamples)
                .average()
                .orElse(-1.0);

        // Measure post-burst reverberation bleed & unvoiced-to-voiced transition ratio
        int reverbBleedCount = 0;
        int transitionCount = 0;
        for (int i = 2; i < frames.size(); i++) {
            FrameFeatures prev2 = frames.get(i - 2);
            FrameFeatures prev1 = frames.get(i - 1);
            FrameFeatures curr = frames.get(i);
            if (prev2.rms() > 0.12 && curr.rms() < 0.05) {
                transitionCount++;
                // Sharp drop vs lingering speaker-room reverb tail
                if (prev1.rms() > prev2.rms() * 0.25 && curr.rms() > 0.008) {
                    reverbBleedCount++;
                }
            }
        }

        // Measure comb-filtering variance across high-vs-mid spectral flatness on voiced frames
        List<FrameFeatures> voiced = frames.stream().filter(f -> f.rms() > 0.04).toList();
        double avgCombRipple = voiced.stream().mapToDouble(FrameFeatures::combRipple).average().orElse(0.0);
        double combStd = Math.sqrt(voiced.stream()
                .mapToDouble(f -> Math.pow(f.combRipple() - avgCombRipple, 2))
                .average()
                .orElse(0.0));

        // Detect non-F0 cepstral/autocorrelation echo in 9ms-35ms excluding integer multiples of F0
        int minEchoLag = Math.max(40, (int) (0.009 * sampleRate));
        int maxEchoLag = Math.min(samples.length / 4, (int) (0.035 * sampleRate));
        int step = Math.max(1, sampleRate / 4000);
        int windowLen = Math.min(samples.length - maxEchoLag - 1, sampleRate * 2);

        double maxNonPitchEcho = 0.0;
        if (windowLen > 400 && maxEchoLag > minEchoLag) {
            double e0 = 0.0;
            for (int i = 0; i < windowLen; i += 2) e0 += samples[i] * samples[i];
            if (e0 > 1e-6) {
                for (int lag = minEchoLag; lag <= maxEchoLag; lag += step) {
                    // Skip lags near integer multiples (1x..5x) of the fundamental pitch period
                    if (avgF0Samples > 0) {
                        double ratio = lag / avgF0Samples;
                        double nearestInt = Math.round(ratio);
                        if (nearestInt >= 1 && Math.abs(ratio - nearestInt) < 0.22) {
                            continue;
                        }
                    }
                    double num = 0.0;
                    double e1 = 0.0;
                    for (int i = 0; i < windowLen; i += 2) {
                        num += samples[i] * samples[i + lag];
                        e1 += samples[i + lag] * samples[i + lag];
                    }
                    double corr = Math.abs(num) / (Math.sqrt(e0 * e1) + 1e-9);
                    if (corr > maxNonPitchEcho) maxNonPitchEcho = corr;
                }
            }
        }

        // True speaker replay produces strong non-pitch comb echo AND/OR rigid comb ripple across frames
        double reverbRatio = transitionCount > 0 ? (double) reverbBleedCount / transitionCount : 0.0;
        double replaySignal = (maxNonPitchEcho * 0.65) + (reverbRatio * 0.25) + (combStd < 0.035 && avgCombRipple > 0.48 ? 0.20 : 0.0);

        double spoofScore;
        String detail;
        if (maxNonPitchEcho > 0.36 || replaySignal > 0.42) {
            spoofScore = Math.min(94.0, 62.0 + (replaySignal * 48.0));
            detail = String.format("Speaker-to-mic reverberation & non-pitch comb-filtering detected (echo %.2f, reverb bleed %.0f%%).",
                    maxNonPitchEcho, reverbRatio * 100);
        } else if (maxNonPitchEcho > 0.24) {
            spoofScore = 44.0;
            detail = String.format("Mild room reflection detected (non-pitch echo %.2f); verify hands-free speakerphone.", maxNonPitchEcho);
        } else {
            spoofScore = Math.max(8.0, 14.0 + (maxNonPitchEcho * 35.0));
            detail = String.format("Direct microphone vocal path (non-pitch echo %.2f, no speaker-loop comb artifacts).", maxNonPitchEcho);
        }
        return new ReplayResult(clamp0To100(spoofScore), detail);
    }

    private MelEntropyResult computeMelBandEntropy(List<FrameFeatures> frames) {
        List<Double> voicedEntropy = frames.stream()
                .filter(f -> f.rms() > 0.04)
                .map(FrameFeatures::melEntropy)
                .toList();

        if (voicedEntropy.isEmpty()) {
            return new MelEntropyResult(40.0, "Insufficient voiced frames for Mel-band entropy.");
        }

        double meanEnt = voicedEntropy.stream().mapToDouble(Double::doubleValue).average().orElse(2.0);
        double stdEnt = Math.sqrt(voicedEntropy.stream().mapToDouble(e -> Math.pow(e - meanEnt, 2)).average().orElse(0.0));

        double spoofScore;
        String detail;
        if (meanEnt < 1.65 || stdEnt < 0.045) {
            spoofScore = 79.0;
            detail = String.format("Collapsed Mel-band spectral entropy (mean %.2f bits, σ=%.3f) — synthetic harmonic uniformity.", meanEnt, stdEnt);
        } else {
            spoofScore = Math.max(9.0, 26.0 - Math.min(16.0, stdEnt * 50.0));
            detail = String.format("Natural articulatory Mel-band entropy (mean %.2f bits, σ=%.3f).", meanEnt, stdEnt);
        }
        return new MelEntropyResult(clamp0To100(spoofScore), detail);
    }

    private ZcrContinuityResult computeZcrContinuity(List<FrameFeatures> frames) {
        double meanFlux = frames.stream().mapToDouble(FrameFeatures::spectralFlux).average().orElse(0.0);
        long spikeCount = frames.stream().filter(f -> f.spectralFlux() > meanFlux * 3.8 && f.rms() > 0.05).count();

        List<Double> voicedZcr = frames.stream()
                .filter(f -> f.rms() > 0.05)
                .map(FrameFeatures::zcr)
                .toList();

        double zcrMean = voicedZcr.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        double zcrStd = Math.sqrt(voicedZcr.stream().mapToDouble(z -> Math.pow(z - zcrMean, 2)).average().orElse(0.0));

        double spoofScore;
        String detail;
        if (spikeCount >= 3 || zcrStd < 0.015) {
            spoofScore = Math.min(89.0, 58.0 + spikeCount * 8.0);
            detail = String.format("Formant transition anomalies (%d abrupt flux discontinuities, ZCR σ=%.4f).", spikeCount, zcrStd);
        } else {
            spoofScore = Math.max(9.0, 28.0 - Math.min(16.0, zcrStd * 220.0));
            detail = String.format("Smooth phoneme & formant continuity (ZCR σ=%.4f, %d spikes).", zcrStd, spikeCount);
        }
        return new ZcrContinuityResult(clamp0To100(spoofScore), detail);
    }

    private ContextRiskResult computeContextMultiplier(
            boolean unknownCaller, String notes, boolean compressedPhoneCodec) {
        double multiplier = 1.0;
        List<String> factors = new ArrayList<>();

        if (unknownCaller) {
            multiplier += 0.08;
            factors.add("Unknown caller ID (+8%)");
        }
        if (compressedPhoneCodec) {
            factors.add("Telephony narrowband compensation active");
        }

        if (notes != null && !notes.isBlank()) {
            String lower = notes.toLowerCase();
            List<String> matched = EXTORTION_KEYWORDS.stream().filter(lower::contains).toList();
            if (!matched.isEmpty()) {
                multiplier += Math.min(0.24, 0.08 * matched.size());
                factors.add("High-urgency vishing keywords: " + String.join(", ", matched));
            }
        }

        String summary = factors.isEmpty()
                ? "Standard acoustic scan (no elevated call-context risk flags)"
                : String.join(" | ", factors);

        return new ContextRiskResult(
                Math.min(1.35, multiplier),
                factors.isEmpty() ? "Baseline 1.00x (no caller extortion metadata triggers)." : summary,
                summary
        );
    }

    private List<AnomalySegment> buildAnomalyTimeline(
            List<FrameFeatures> frames, int sampleRate, int hopSize, double replayScore) {
        List<AnomalySegment> segments = new ArrayList<>();
        if (frames.isEmpty()) return segments;

        double meanFlux = frames.stream().mapToDouble(FrameFeatures::spectralFlux).average().orElse(0.0);
        boolean inSegment = false;
        double segStart = 0.0;
        String currentType = "VOCODER_ARTIFACT";
        double maxConf = 0.0;

        for (FrameFeatures f : frames) {
            boolean deadSilence = f.rms() < 0.0012;
            boolean fluxSpike = f.spectralFlux() > meanFlux * 3.6 && f.rms() > 0.04;
            boolean hfDrop = f.rms() > 0.05 && f.highFreqRatio() < 0.0022 && sampleRate >= 18000;
            boolean combLoop = replayScore >= 65.0 && f.rms() > 0.05 && f.combRipple() > 0.62;

            boolean suspicious = deadSilence || fluxSpike || hfDrop || combLoop;
            if (suspicious) {
                String type = deadSilence ? "DIGITAL_SILENCE_FLOOR"
                        : (combLoop ? "ACOUSTIC_REPLAY_COMB_LOOP"
                        : (fluxSpike ? "CONCATENATION_PHASE_DISCONTINUITY" : "HIGH_FREQ_VOCODER_CUTOFF"));
                double conf = deadSilence ? 0.91 : (combLoop ? 0.89 : (fluxSpike ? 0.86 : 0.82));

                if (!inSegment) {
                    inSegment = true;
                    segStart = f.timeSec();
                    currentType = type;
                    maxConf = conf;
                } else {
                    maxConf = Math.max(maxConf, conf);
                }
            } else if (inSegment) {
                double segEnd = f.timeSec();
                if (segEnd - segStart >= 0.03) {
                    segments.add(AnomalySegment.builder()
                            .startSec(round2(segStart))
                            .endSec(round2(segEnd))
                            .artifactType(currentType)
                            .confidence(round2(maxConf * 100.0))
                            .explanation(describeArtifact(currentType))
                            .build());
                }
                inSegment = false;
            }
        }

        if (inSegment) {
            double segEnd = frames.get(frames.size() - 1).timeSec() + ((double) hopSize / sampleRate);
            if (segEnd - segStart >= 0.03) {
                segments.add(AnomalySegment.builder()
                        .startSec(round2(segStart))
                        .endSec(round2(segEnd))
                        .artifactType(currentType)
                        .confidence(round2(maxConf * 100.0))
                        .explanation(describeArtifact(currentType))
                        .build());
            }
        }

        return segments.size() > 10 ? segments.subList(0, 10) : segments;
    }

    private String describeArtifact(String type) {
        return switch (type) {
            case "DIGITAL_SILENCE_FLOOR" -> "Unnaturally flat digital silence lacking organic breathing micro-noise.";
            case "ACOUSTIC_REPLAY_COMB_LOOP" -> "Speaker-to-microphone reverberation & comb-filtering notches indicative of audio replay.";
            case "CONCATENATION_PHASE_DISCONTINUITY" -> "Abrupt spectral-flux jump typical of neural phoneme stitching.";
            default -> "Upper-harmonic attenuation (>7.5 kHz) characteristic of neural voice-cloning vocoders.";
        };
    }

    private List<WaveformBin> buildWaveformBins(
            double[] samples, int sampleRate, List<AnomalySegment> anomalies) {
        List<WaveformBin> bins = new ArrayList<>(WAVEFORM_BINS);
        int binSize = Math.max(1, samples.length / WAVEFORM_BINS);

        for (int b = 0; b < WAVEFORM_BINS; b++) {
            int start = b * binSize;
            if (start >= samples.length) break;
            int end = Math.min(samples.length, start + binSize);
            double peak = 0.0;
            for (int i = start; i < end; i++) {
                peak = Math.max(peak, Math.abs(samples[i]));
            }
            double timeSec = round2((double) start / sampleRate);
            boolean suspicious = anomalies.stream()
                    .anyMatch(a -> timeSec >= a.getStartSec() - 0.05 && timeSec <= a.getEndSec() + 0.05);

            bins.add(WaveformBin.builder()
                    .timeSec(timeSec)
                    .amplitude(round2(peak))
                    .suspicious(suspicious)
                    .spectralEnergyRatio(suspicious ? 0.12 : 0.78)
                    .build());
        }
        return bins;
    }

    private double[] fftMagnitude(double[] realInput) {
        int n = realInput.length;
        double[] real = Arrays.copyOf(realInput, n);
        double[] imag = new double[n];

        int j = 0;
        for (int i = 1; i < n; i++) {
            int bit = n >> 1;
            while ((j & bit) != 0) {
                j ^= bit;
                bit >>= 1;
            }
            j ^= bit;
            if (i < j) {
                double tr = real[i];
                real[i] = real[j];
                real[j] = tr;
            }
        }

        for (int len = 2; len <= n; len <<= 1) {
            double ang = -2.0 * Math.PI / len;
            double wlenRe = Math.cos(ang);
            double wlenIm = Math.sin(ang);
            for (int i = 0; i < n; i += len) {
                double wRe = 1.0;
                double wIm = 0.0;
                for (int k = 0; k < len / 2; k++) {
                    int evenIdx = i + k;
                    int oddIdx = i + k + len / 2;
                    double uRe = real[evenIdx];
                    double uIm = imag[evenIdx];
                    double vRe = real[oddIdx] * wRe - imag[oddIdx] * wIm;
                    double vIm = real[oddIdx] * wIm + imag[oddIdx] * wRe;

                    real[evenIdx] = uRe + vRe;
                    imag[evenIdx] = uIm + vIm;
                    real[oddIdx] = uRe - vRe;
                    imag[oddIdx] = uIm - vIm;

                    double nextWRe = wRe * wlenRe - wIm * wlenIm;
                    wIm = wRe * wlenIm + wIm * wlenRe;
                    wRe = nextWRe;
                }
            }
        }

        int half = n / 2;
        double[] mag = new double[half];
        for (int i = 0; i < half; i++) {
            mag[i] = Math.hypot(real[i], imag[i]) / n;
        }
        return mag;
    }

    private double[] buildHammingWindow(int size) {
        double[] w = new double[size];
        for (int i = 0; i < size; i++) {
            w[i] = 0.54 - 0.46 * Math.cos(2.0 * Math.PI * i / (size - 1));
        }
        return w;
    }

    private int nextPowerOfTwo(int v) {
        int p = 1;
        while (p < v) p <<= 1;
        return p;
    }

    private byte[] encodePcmToWav(double[] pcm, int sampleRate) {
        int dataLength = pcm.length * 2;
        ByteArrayOutputStream out = new ByteArrayOutputStream(44 + dataLength);
        ByteBuffer header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);

        header.put("RIFF".getBytes());
        header.putInt(36 + dataLength);
        header.put("WAVE".getBytes());
        header.put("fmt ".getBytes());
        header.putInt(16);
        header.putShort((short) 1);
        header.putShort((short) 1);
        header.putInt(sampleRate);
        header.putInt(sampleRate * 2);
        header.putShort((short) 2);
        header.putShort((short) 16);
        header.put("data".getBytes());
        header.putInt(dataLength);

        out.writeBytes(header.array());
        ByteBuffer sampleBuf = ByteBuffer.allocate(dataLength).order(ByteOrder.LITTLE_ENDIAN);
        for (double v : pcm) {
            short s = (short) Math.max(-32767, Math.min(32767, Math.round(v * 32767.0)));
            sampleBuf.putShort(s);
        }
        out.writeBytes(sampleBuf.array());
        return out.toByteArray();
    }

    public String sha256Hex(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(data);
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private double clamp0To100(double v) {
        return Math.max(0.0, Math.min(100.0, v));
    }

    private double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private record DecodedAudio(double[] samples, int sampleRate, String decodingMethod) {}
    private record FrameFeatures(double timeSec, double rms, double zcr, double highFreqRatio,
                                 double spectralFlux, double f0PeriodSamples, double melEntropy, double combRipple) {}
    private record JitterShimmerResult(double pitchSpoofScore, String pitchDetail, double shimmerSpoofScore, String shimmerDetail) {}
    private record HighFreqResult(double spoofScore, String detail) {}
    private record SilenceFloorResult(double spoofScore, String detail) {}
    private record ReplayResult(double spoofScore, String detail) {}
    private record MelEntropyResult(double spoofScore, String detail) {}
    private record ZcrContinuityResult(double spoofScore, String detail) {}
    private record ContextRiskResult(double multiplier, String detail, String summary) {}
}
