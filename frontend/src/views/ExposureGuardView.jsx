import React, { useState, useEffect, useCallback, useRef } from 'react';
import { motion } from 'framer-motion';
import {
  ShieldAlert,
  Upload,
  CheckCircle2,
  Lock,
  Fingerprint,
  Mic,
  Square,
} from 'lucide-react';
import apiClient, { extractErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';

const PLATFORMS = ['YouTube', 'Instagram Reels', 'TikTok / Shorts', 'Podcasts / X Spaces', 'LinkedIn Videos'];

export default function ExposureGuardView() {
  const { user, setAuthModalOpen, seniorMode } = useAuth();
  const baselineInputRef = useRef(null);
  const mediaRecorderRef = useRef(null);
  const recordedChunksRef = useRef([]);

  const [profile, setProfile] = useState(null);
  const [selectedPlatforms, setSelectedPlatforms] = useState([]);
  const [voiceSamplesPublic, setVoiceSamplesPublic] = useState(true);
  const [phoneLinked, setPhoneLinked] = useState(true);
  const [safeWordActive, setSafeWordActive] = useState(true);
  const [customVoicemail, setCustomVoicemail] = useState(false);

  const [isCalibrating, setIsCalibrating] = useState(false);
  const [secondsLeft, setSecondsLeft] = useState(5);
  const [saving, setSaving] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const loadProfile = useCallback(async () => {
    if (!user) return;
    setError('');
    try {
      const profRes = await apiClient.get('/exposure/profile');
      setProfile(profRes.data);
      setSelectedPlatforms(profRes.data.publicPlatforms || []);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to load Exposure Guard profile'));
    }
  }, [user]);

  useEffect(() => {
    loadProfile();
  }, [loadProfile]);

  useEffect(() => {
    if (!isCalibrating) return;
    const t = setInterval(() => {
      setSecondsLeft((s) => {
        if (s <= 1) {
          stopMicCalibration();
          return 0;
        }
        return s - 1;
      });
    }, 1000);
    return () => clearInterval(t);
  }, [isCalibrating]);

  if (!user) {
    return (
      <div className="max-w-3xl mx-auto px-4 py-16 text-center">
        <div className="glass-panel rounded-3xl p-8 space-y-4">
          <div className="w-14 h-14 rounded-2xl bg-indigo-500/20 border border-indigo-400/30 flex items-center justify-center mx-auto text-indigo-400">
            <Lock className="w-7 h-7" />
          </div>
          <h2 className="text-2xl font-bold text-white">VoiceVault Exposure Guard &amp; Calibration Lab</h2>
          <p className="text-sm text-slate-400 max-w-lg mx-auto">
            Sign in to run your Voice-Clone Vulnerability Audit and enroll a privacy-safe 5-second acoustic baseline
            (raw audio is never stored).
          </p>
          <button
            onClick={() => setAuthModalOpen(true)}
            className="px-6 py-3 rounded-xl bg-gradient-to-r from-indigo-600 to-violet-600 hover:from-indigo-500 hover:to-violet-500 text-white font-semibold text-sm transition shadow-glowIndigo"
          >
            Sign In / Launch Demo Account
          </button>
        </div>
      </div>
    );
  }

  const togglePlatform = (p) => {
    setSelectedPlatforms((prev) => (prev.includes(p) ? prev.filter((x) => x !== p) : [...prev, p]));
  };

  const saveAudit = async () => {
    setSaving(true);
    setError('');
    setMessage('');
    try {
      const res = await apiClient.put('/exposure/audit', {
        publicPlatforms: selectedPlatforms,
        voiceSamplesPublic,
        phoneNumberLinkedToSocial: phoneLinked,
        familySafeWordActive: safeWordActive,
        voicemailUsesCustomGreeting: customVoicemail,
      });
      setProfile(res.data);
      setMessage('Voice-Clone Vulnerability Score & hardening checklist updated.');
    } catch (err) {
      setError(extractErrorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  const uploadBaselineFile = async (file) => {
    setError('');
    setMessage('');
    try {
      const fd = new FormData();
      fd.append('file', file);
      const res = await apiClient.post('/exposure/baseline', fd, {
        headers: { 'Content-Type': 'multipart/form-data' },
      });
      setProfile(res.data);
      setMessage('Non-reversible acoustic baseline enrolled (raw audio immediately discarded).');
    } catch (err) {
      setError(extractErrorMessage(err));
    }
  };

  const startMicCalibration = async () => {
    setError('');
    setMessage('');
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      const recorder = new MediaRecorder(stream);
      recordedChunksRef.current = [];
      recorder.ondataavailable = (e) => {
        if (e.data.size > 0) recordedChunksRef.current.push(e.data);
      };
      recorder.onstop = () => {
        stream.getTracks().forEach((t) => t.stop());
        const blob = new Blob(recordedChunksRef.current, { type: 'audio/webm' });
        const file = new File([blob], 'baseline_calibration.webm', { type: 'audio/webm' });
        uploadBaselineFile(file);
      };
      mediaRecorderRef.current = recorder;
      recorder.start();
      setSecondsLeft(5);
      setIsCalibrating(true);
    } catch {
      setError('Microphone permission denied or unavailable.');
    }
  };

  const stopMicCalibration = () => {
    if (mediaRecorderRef.current && mediaRecorderRef.current.state === 'recording') {
      mediaRecorderRef.current.stop();
    }
    setIsCalibrating(false);
  };

  const score = profile?.exposureRiskScore ?? 45;
  const ringR = 32;
  const ringC = 2 * Math.PI * ringR;
  const ringOff = ringC - (score / 100) * ringC;
  const ringColor = score >= 70 ? '#EF4444' : score >= 40 ? '#F59E0B' : '#10B981';

  return (
    <div className={`max-w-7xl mx-auto px-4 sm:px-6 py-8 space-y-8 ${seniorMode ? 'senior-mode' : ''}`}>
      <div>
        <h1 className="text-2xl sm:text-3xl font-extrabold text-white flex items-center gap-2.5">
          <ShieldAlert className="w-7 h-7 text-indigo-400" />
          VoiceVault Exposure Guard &amp; Calibration Lab
        </h1>
        <p className="text-xs sm:text-sm text-slate-400 mt-1">
          Audit your public voice-scraping risk and enroll a zero-raw-audio acoustic baseline
        </p>
      </div>

      {error && (
        <div className="p-3.5 rounded-xl bg-red-500/15 border border-red-500/30 text-xs text-red-200">{error}</div>
      )}
      {message && (
        <div className="p-3.5 rounded-xl bg-emerald-500/15 border border-emerald-500/30 text-xs text-emerald-200">
          {message}
        </div>
      )}

      <div className="grid lg:grid-cols-12 gap-6">
        <div className="lg:col-span-7 glass-panel rounded-2xl p-6 space-y-5">
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div>
              <h2 className="text-lg font-bold text-white">Voice-Clone Vulnerability Score</h2>
              <p className="text-xs text-slate-400">
                Calculates how easily threat actors can harvest 3+ seconds of your voice online
              </p>
            </div>
            {profile && (
              <div className="flex items-center gap-3">
                <div className="relative w-20 h-20 flex items-center justify-center">
                  <svg className="w-20 h-20 -rotate-90" viewBox="0 0 80 80">
                    <circle cx="40" cy="40" r={ringR} fill="none" stroke="rgba(148,163,184,0.15)" strokeWidth="6" />
                    <circle
                      cx="40"
                      cy="40"
                      r={ringR}
                      fill="none"
                      stroke={ringColor}
                      strokeWidth="6"
                      strokeLinecap="round"
                      strokeDasharray={ringC}
                      strokeDashoffset={ringOff}
                      style={{ transition: 'stroke-dashoffset 0.7s ease' }}
                    />
                  </svg>
                  <span className="absolute font-mono text-base font-extrabold text-white">{score}</span>
                </div>
                <div className="text-right">
                  <div className="text-[10px] font-mono uppercase text-slate-400">Risk Tier</div>
                  <div className="text-xs font-bold font-mono" style={{ color: ringColor }}>
                    {profile.riskTier}
                  </div>
                </div>
              </div>
            )}
          </div>

          <div className="space-y-2">
            <div className="text-xs font-semibold text-slate-300">Public Platforms Containing Your Voice</div>
            <div className="flex flex-wrap gap-2">
              {PLATFORMS.map((p) => {
                const active = selectedPlatforms.includes(p);
                return (
                  <button
                    key={p}
                    type="button"
                    onClick={() => togglePlatform(p)}
                    className={`px-3 py-1.5 rounded-xl text-xs font-semibold border transition ${
                      active
                        ? 'bg-indigo-500/25 border-indigo-400/50 text-indigo-200 shadow-glowIndigo'
                        : 'bg-[#04070f] border-slate-800 text-slate-400 hover:text-white'
                    }`}
                  >
                    {p}
                  </button>
                );
              })}
            </div>
          </div>

          <div className="grid sm:grid-cols-2 gap-3 text-xs">
            {[
              { label: 'Public 3+ sec voice clips online', val: voiceSamplesPublic, set: setVoiceSamplesPublic },
              { label: 'Phone number linked to social profiles', val: phoneLinked, set: setPhoneLinked },
              { label: 'Custom spoken voicemail greeting', val: customVoicemail, set: setCustomVoicemail },
              { label: 'Rolling Safe-Word Shield active', val: safeWordActive, set: setSafeWordActive },
            ].map((item, i) => (
              <label
                key={i}
                className="flex items-center gap-2.5 p-3 rounded-xl bg-[#04070f] border border-slate-800 cursor-pointer text-slate-300 glass-panel-hover"
              >
                <input
                  type="checkbox"
                  checked={item.val}
                  onChange={(e) => item.set(e.target.checked)}
                  className="rounded border-slate-600 bg-slate-900 text-indigo-500"
                />
                {item.label}
              </label>
            ))}
          </div>

          <motion.button
            whileHover={{ scale: 1.01 }}
            whileTap={{ scale: 0.99 }}
            onClick={saveAudit}
            disabled={saving}
            className="px-5 py-2.5 rounded-xl bg-gradient-to-r from-indigo-600 to-violet-600 hover:from-indigo-500 hover:to-violet-500 text-white text-xs font-bold transition shadow-glowIndigo"
          >
            {saving ? 'Recalculating...' : 'Recalculate Vulnerability Score'}
          </motion.button>

          {profile?.hardeningChecklist && (
            <div className="pt-3 border-t border-slate-800/80 space-y-2">
              <div className="text-xs font-semibold text-emerald-300">Actionable Hardening Steps</div>
              {profile.hardeningChecklist.map((tip, idx) => (
                <div key={idx} className="flex items-start gap-2 text-xs text-slate-300">
                  <CheckCircle2 className="w-4 h-4 text-emerald-400 shrink-0 mt-0.5" />
                  <span>{tip}</span>
                </div>
              ))}
            </div>
          )}
        </div>

        <div className="lg:col-span-5 glass-panel rounded-2xl p-6 flex flex-col justify-between space-y-5">
          <div className="space-y-2">
            <div className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-emerald-500/15 border border-emerald-500/30 text-emerald-300 text-[11px] font-mono">
              <Fingerprint className="w-3.5 h-3.5" />
              ZERO RAW BIOMETRIC STORAGE
            </div>
            <h2 className="text-lg font-bold text-white">5-Second Acoustic Baseline Calibration</h2>
            <p className="text-xs text-slate-400 leading-relaxed">
              Record 5 seconds of natural speech or upload a short clip. Spring Boot extracts only non-reversible
              spectral summary stats &amp; SHA-256 signature — raw audio is discarded immediately.
            </p>
          </div>

          {profile?.baselineSummary ? (
            <div className="p-4 rounded-xl bg-[#04070f] border border-emerald-500/35 space-y-2.5 text-xs font-mono shadow-glowEmerald">
              <div className="text-emerald-300 font-bold">Baseline Enrolled</div>
              <div className="text-slate-300 truncate">Signature: {profile.baselineSummary.signatureHash}</div>
              <div className="grid grid-cols-3 gap-2 pt-1 text-center">
                <div className="p-2.5 rounded-lg bg-slate-900/90 border border-slate-800">
                  <div className="text-indigo-300 font-bold">
                    {profile.baselineSummary.fundamentalHzEstimate.toFixed(1)} Hz
                  </div>
                  <div className="text-[10px] text-slate-500">F0 Est</div>
                </div>
                <div className="p-2.5 rounded-lg bg-slate-900/90 border border-slate-800">
                  <div className="text-violet-300 font-bold">
                    {profile.baselineSummary.harmonicRichnessIndex.toFixed(0)}
                  </div>
                  <div className="text-[10px] text-slate-500">Harmonic</div>
                </div>
                <div className="p-2.5 rounded-lg bg-slate-900/90 border border-slate-800">
                  <div className="text-emerald-300 font-bold">
                    {profile.baselineSummary.breathCadenceIndex.toFixed(0)}
                  </div>
                  <div className="text-[10px] text-slate-500">Breath</div>
                </div>
              </div>
            </div>
          ) : (
            <div className="p-4 rounded-xl bg-[#04070f] border border-slate-800 text-xs text-slate-400">
              No acoustic baseline calibrated yet.
            </div>
          )}

          <div className="space-y-2.5">
            {isCalibrating ? (
              <button
                type="button"
                onClick={stopMicCalibration}
                className="w-full py-2.5 px-4 rounded-xl bg-red-600 hover:bg-red-500 text-white text-xs font-bold flex items-center justify-center gap-2 animate-pulse"
              >
                <Square className="w-3.5 h-3.5" />
                Recording Baseline ({secondsLeft}s remaining)...
              </button>
            ) : (
              <button
                type="button"
                onClick={startMicCalibration}
                className="w-full py-2.5 px-4 rounded-xl bg-gradient-to-r from-indigo-600 to-violet-600 hover:from-indigo-500 hover:to-violet-500 text-white text-xs font-bold flex items-center justify-center gap-2 transition shadow-glowIndigo"
              >
                <Mic className="w-4 h-4" />
                Start 5-Second Mic Calibration
              </button>
            )}

            <input
              ref={baselineInputRef}
              type="file"
              accept=".wav,.mp3,.ogg,.webm,audio/*"
              onChange={(e) => e.target.files?.[0] && uploadBaselineFile(e.target.files[0])}
              className="hidden"
            />
            <button
              type="button"
              onClick={() => baselineInputRef.current?.click()}
              className="w-full py-2.5 px-4 rounded-xl bg-violet-600/20 hover:bg-violet-600/30 border border-violet-500/40 text-violet-200 text-xs font-semibold flex items-center justify-center gap-2 transition"
            >
              <Upload className="w-4 h-4" />
              Or Upload Audio File for Calibration
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
