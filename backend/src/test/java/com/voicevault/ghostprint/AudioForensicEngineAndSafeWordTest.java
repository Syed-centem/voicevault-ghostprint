package com.voicevault.ghostprint;

import com.voicevault.ghostprint.engine.AudioForensicEngine;
import com.voicevault.ghostprint.engine.SafeWordEngine;
import com.voicevault.ghostprint.entity.AudioForensicScan;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AudioForensicEngineAndSafeWordTest {

    @Test
    void syntheticAndReplayPresetsScoreHighWhileNaturalHumanScoresLow() {
        AudioForensicEngine engine = new AudioForensicEngine();

        byte[] syntheticWav = engine.synthesizeSampleWav("AI_CLONE_VOCODER");
        var syntheticRes = engine.analyze(
                syntheticWav,
                "synthetic.wav",
                true,
                "Urgent police arrest send UPI immediately",
                false
        );

        byte[] replayWav = engine.synthesizeSampleWav("REPLAY_ATTACK_SIMULATED");
        var replayRes = engine.analyze(
                replayWav,
                "replay.wav",
                true,
                "Urgent wire transfer",
                false
        );

        byte[] humanWav = engine.synthesizeSampleWav("NATURAL_HUMAN");
        var humanRes = engine.analyze(
                humanWav,
                "human.wav",
                false,
                "Normal callback",
                false
        );

        assertTrue(syntheticRes.aiProbabilityScore() >= 65.0,
                "Expected synthetic AI clone score >= 65, got: " + syntheticRes.aiProbabilityScore());
        assertEquals(AudioForensicScan.Verdict.HIGH_PROBABILITY_AI_CLONE, syntheticRes.verdict());

        assertTrue(replayRes.aiProbabilityScore() >= 60.0,
                "Expected replay attack score >= 60, got: " + replayRes.aiProbabilityScore());
        assertTrue(replayRes.metrics().getReplayArtifactScore() >= 55.0,
                "Expected replayArtifactScore >= 55, got: " + replayRes.metrics().getReplayArtifactScore());

        assertTrue(humanRes.aiProbabilityScore() < 30.0,
                "Expected natural human score < 30, got: " + humanRes.aiProbabilityScore());
        assertEquals(AudioForensicScan.Verdict.LIKELY_AUTHENTIC_HUMAN, humanRes.verdict());
        assertEquals(AudioForensicScan.GeneratorSignature.ORGANIC_HUMAN_PROSODY, humanRes.generatorSignature());
    }

    @Test
    void telephonyModeAvoidsFalsePositivesOnNaturalHumanSpeech() {
        AudioForensicEngine engine = new AudioForensicEngine();
        byte[] humanWav = engine.synthesizeSampleWav("NATURAL_HUMAN");
        var phoneHumanRes = engine.analyze(
                humanWav,
                "pstn_human.wav",
                false,
                "Regular call",
                true
        );

        assertEquals(AudioForensicScan.ChannelMode.TELEPHONY_8KHZ, phoneHumanRes.channelMode());
        assertTrue(phoneHumanRes.aiProbabilityScore() < 35.0,
                "Telephony human speech should not trigger high spoof score, got: " + phoneHumanRes.aiProbabilityScore());
    }

    @Test
    void rfc6238SafeWordAndDuressVerificationWorkInConstantTime() {
        SafeWordEngine safeWordEngine = new SafeWordEngine("VoiceVault2026AES256MasterKey32B!");
        String encryptedSecret = safeWordEngine.generateEncryptedCircleSecret();
        byte[] secret = safeWordEngine.decryptSecret(encryptedSecret);

        long window = safeWordEngine.currentWindowIndex(60);
        String phrase = safeWordEngine.computeSafePhrase(secret, window);
        assertEquals(3, phrase.split("-").length);

        assertTrue(safeWordEngine.verifySafePhraseConstantTime(secret, 60, phrase.toLowerCase().replace("-", " ")));
        assertFalse(safeWordEngine.verifySafePhraseConstantTime(secret, 60, "Wrong-Fake-Phrase"));

        String duressHash = safeWordEngine.hashPhraseSha256("Crimson-Shadow-River");
        assertTrue(safeWordEngine.verifyPhraseHashConstantTime("crimson shadow river", duressHash));
        assertFalse(safeWordEngine.verifyPhraseHashConstantTime("Amber-Falcon-Lotus", duressHash));
    }
}
