import React, { useState, useRef, useEffect } from 'react';
import { motion, AnimatePresence } from 'framer-motion';
import {
  RadarChart,
  PolarGrid,
  PolarAngleAxis,
  Radar,
  ResponsiveContainer,
  Tooltip,
} from 'recharts';
import {
  Mic,
  Square,
  Upload,
  Sparkles,
  ShieldAlert,
  ShieldCheck,
  AlertTriangle,
  Fingerprint,
  Activity,
  Volume2,
  Waves,
  FileAudio,
  CheckCircle2,
  PhoneCall,
  Radio,
  Download,
  Cpu,
  Radar as RadarIcon,
} from 'lucide-react';
import apiClient, { API_BASE, extractErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';
import LiveOscilloscope from '../components/LiveOscilloscope';

function AnimatedNumber({ value }) {
  const [display, setDisplay] = useState(0);
  useEffect(() => {
    let raf;
    const start = performance.now();
    const duration = 680;
    const target = Number(value) || 0;
    const tick = (now) => {
      const p = Math.min(1, (now - start) / duration);
      const eased = 1 - Math.pow(1 - p, 3);
      setDisplay(target * eased);
      if (p < 1) raf = requestAnimationFrame(tick);
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, [value]);
  return <>{display.toFixed(1)}%</>;
}

export default function AcousticLabView() {
  const { seniorMode } = useAuth();
  const fileInputRef = useRef(null);
  const mediaRecorderRef = useRef(null);
  const recordedChunksRef = useRef([]);
  const resultsRef = useRef(null);

  // Live Speakerphone Monitor refs
  const liveStreamRef = useRef(null);
  const liveChunkTimerRef = useRef(null);
  const audioCtxRef = useRef(null);
  const animFrameRef = useRef(null);

  const [inputMode, setInputMode] = useState('upload');
  const [selectedFile, setSelectedFile] = useState(null);
  const [audioPreviewUrl, setAudioPreviewUrl] = useState('');
  const [isRecording, setIsRecording] = useState(false);
  const [recordSeconds, setRecordSeconds] = useState(0);

  const [liveMonitoring, setLiveMonitoring] = useState(false);
  const [liveBars, setLiveBars] = useState(new Array(24).fill(8));
  const [liveChunksScanned, setLiveChunksScanned] = useState(0);

  const [unknownCaller, setUnknownCaller] = useState(true);
  const [compressedCodec, setCompressedCodec] = useState(false);
  const [callerNotes, setCallerNotes] = useState('');

  const [scanning, setScanning] = useState(false);
  const [activePreset, setActivePreset] = useState('');
  const [error, setError] = useState('');
  const [scanResult, setScanResult] = useState(null);
  const [hoveredBin, setHoveredBin] = useState(null);

  useEffect(() => {
    let timer;
    if (isRecording) {
      timer = setInterval(() => setRecordSeconds((s) => s + 1), 1000);
    } else {
      setRecordSeconds(0);
    }
    return () => clearInterval(timer);
  }, [isRecording]);

  useEffect(() => {
    return () => stopLiveMonitor();
  }, []);

  const runForensicScan = async (fileObj, metaOverrides = null) => {
    setError('');
    setScanning(true);
    try {
      const formData = new FormData();
      formData.append('file', fileObj);
      formData.append(
        'unknownCaller',
        String(metaOverrides ? metaOverrides.unknownCaller : unknownCaller)
      );
      formData.append(
        'compressedPhoneCodec',
        String(metaOverrides ? metaOverrides.compressedCodec : compressedCodec)
      );
      const notes = metaOverrides ? metaOverrides.callerNotes : callerNotes;
      if (notes) formData.append('callerNotes', notes);

      const res = await apiClient.post('/forensics/scan', formData, {
        headers: { 'Content-Type': 'multipart/form-data' },
      });
      setScanResult(res.data);
      setTimeout(() => {
        resultsRef.current?.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
      }, 120);
    } catch (err) {
      setError(extractErrorMessage(err, 'Acoustic scan failed. Ensure the Spring Boot backend is running on port 8080.'));
    } finally {
      setScanning(false);
      setActivePreset('');
    }
  };

  const handleFileChange = (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setSelectedFile(file);
    setAudioPreviewUrl(URL.createObjectURL(file));
    runForensicScan(file);
  };

  const handleDrop = (e) => {
    e.preventDefault();
    const file = e.dataTransfer.files?.[0];
    if (!file) return;
    setSelectedFile(file);
    setAudioPreviewUrl(URL.createObjectURL(file));
    runForensicScan(file);
  };

  const handleTestPreset = async (presetType) => {
    setError('');
    setActivePreset(presetType);
    setScanning(true);
    try {
      const response = await fetch(`${API_BASE}/forensics/sample-audio/${presetType}`);
      if (!response.ok) throw new Error('Failed to fetch synthesized WAV stream');
      const blob = await response.blob();

      const fileMap = {
        AI_CLONE_VOCODER: 'ai_clone_vocoder_sample.wav',
        REPLAY_ATTACK_SIMULATED: 'speaker_replay_attack_sample.wav',
        NATURAL_HUMAN: 'natural_human_voice_sample.wav',
      };
      const file = new File([blob], fileMap[presetType] || 'sample.wav', { type: 'audio/wav' });
      setSelectedFile(file);
      setAudioPreviewUrl(URL.createObjectURL(blob));

      const meta =
        presetType === 'AI_CLONE_VOCODER'
          ? {
              unknownCaller: true,
              compressedCodec: false,
              callerNotes: 'Urgent unknown caller claiming police digital arrest, demanding send UPI immediately',
            }
          : presetType === 'REPLAY_ATTACK_SIMULATED'
          ? {
              unknownCaller: true,
              compressedCodec: false,
              callerNotes: 'Executive CEO voice requesting urgent wire transfer bypassing normal approval',
            }
          : {
              unknownCaller: false,
              compressedCodec: false,
              callerNotes: 'Direct family callback verification',
            };

      setUnknownCaller(meta.unknownCaller);
      setCompressedCodec(meta.compressedCodec);
      setCallerNotes(meta.callerNotes);

      await runForensicScan(file, meta);
    } catch (err) {
      setError(extractErrorMessage(err, 'Could not load Java DSP sample stream'));
      setScanning(false);
      setActivePreset('');
    }
  };

  const startRecording = async () => {
    setError('');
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
        const file = new File([blob], `voice_note_${Date.now()}.webm`, { type: 'audio/webm' });
        setSelectedFile(file);
        setAudioPreviewUrl(URL.createObjectURL(blob));
        runForensicScan(file);
      };
      mediaRecorderRef.current = recorder;
      recorder.start();
      setIsRecording(true);
    } catch {
      setError('Microphone permission denied or unavailable in this browser.');
    }
  };

  const stopRecording = () => {
    if (mediaRecorderRef.current && isRecording) {
      mediaRecorderRef.current.stop();
      setIsRecording(false);
    }
  };

  const startLiveMonitor = async () => {
    setError('');
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      liveStreamRef.current = stream;

      const AudioContextCls = window.AudioContext || window.webkitAudioContext;
      const ctx = new AudioContextCls();
      audioCtxRef.current = ctx;
      const source = ctx.createMediaStreamSource(stream);
      const analyser = ctx.createAnalyser();
      analyser.fftSize = 64;
      source.connect(analyser);

      const dataArray = new Uint8Array(analyser.frequencyBinCount);
      const updateViz = () => {
        analyser.getByteFrequencyData(dataArray);
        const bars = [];
        for (let i = 0; i < 24; i++) {
          bars.push(Math.max(8, Math.round((dataArray[i % dataArray.length] / 255) * 100)));
        }
        setLiveBars(bars);
        animFrameRef.current = requestAnimationFrame(updateViz);
      };
      updateViz();

      const captureThreeSecChunk = () => {
        if (!liveStreamRef.current) return;
        const chunkRecorder = new MediaRecorder(liveStreamRef.current);
        const chunks = [];
        chunkRecorder.ondataavailable = (e) => {
          if (e.data.size > 0) chunks.push(e.data);
        };
        chunkRecorder.onstop = async () => {
          if (chunks.length === 0) return;
          const blob = new Blob(chunks, { type: 'audio/webm' });
          const file = new File([blob], `live_chunk_${Date.now()}.webm`, { type: 'audio/webm' });
          try {
            const fd = new FormData();
            fd.append('file', file);
            fd.append('unknownCaller', String(unknownCaller));
            fd.append('compressedPhoneCodec', 'true');
            if (callerNotes) fd.append('callerNotes', callerNotes);
            const res = await apiClient.post('/forensics/analyze-chunk', fd, {
              headers: { 'Content-Type': 'multipart/form-data' },
            });
            setScanResult(res.data);
            setLiveChunksScanned((c) => c + 1);
          } catch {
            // Keep monitor running cleanly
          }
        };
        chunkRecorder.start();
        setTimeout(() => {
          if (chunkRecorder.state === 'recording') chunkRecorder.stop();
        }, 2800);
      };

      setLiveMonitoring(true);
      setLiveChunksScanned(0);
      captureThreeSecChunk();
      liveChunkTimerRef.current = setInterval(captureThreeSecChunk, 3200);
    } catch {
      setError('Speakerphone monitor requires microphone access in your browser.');
    }
  };

  const stopLiveMonitor = () => {
    if (liveChunkTimerRef.current) {
      clearInterval(liveChunkTimerRef.current);
      liveChunkTimerRef.current = null;
    }
    if (animFrameRef.current) {
      cancelAnimationFrame(animFrameRef.current);
      animFrameRef.current = null;
    }
    if (audioCtxRef.current) {
      audioCtxRef.current.close().catch(() => {});
      audioCtxRef.current = null;
    }
    if (liveStreamRef.current) {
      liveStreamRef.current.getTracks().forEach((t) => t.stop());
      liveStreamRef.current = null;
    }
    setLiveMonitoring(false);
    setLiveBars(new Array(24).fill(8));
  };

  const downloadPdfCertificate = (scanId) => {
    if (!scanId) return;
    window.open(`${API_BASE}/forensics/scans/${scanId}/evidence-pdf`, '_blank');
  };

  const verdictStyle = (verdict) => {
    if (verdict === 'HIGH_PROBABILITY_AI_CLONE') {
      return {
        badge: 'bg-red-500/20 text-red-200 border-red-500/45',
        ring: '#EF4444',
        fill: 'rgba(239, 68, 68, 0.25)',
        panel: 'glass-panel-crimson',
        icon: ShieldAlert,
        label: 'HIGH PROBABILITY AI VOICE CLONE',
      };
    }
    if (verdict === 'INCONCLUSIVE_STEP_UP_VERIFY') {
      return {
        badge: 'bg-amber-500/20 text-amber-200 border-amber-500/45',
        ring: '#F59E0B',
        fill: 'rgba(245, 158, 11, 0.25)',
        panel: 'glass-panel-amber',
        icon: AlertTriangle,
        label: 'INCONCLUSIVE — STEP-UP VERIFY',
      };
    }
    return {
      badge: 'bg-emerald-500/20 text-emerald-200 border-emerald-500/45',
      ring: '#10B981',
      fill: 'rgba(16, 185, 129, 0.22)',
      panel: 'glass-panel-emerald',
      icon: ShieldCheck,
      label: 'LIKELY AUTHENTIC HUMAN VOICE',
    };
  };

  const vStyle = scanResult ? verdictStyle(scanResult.verdict) : null;
  const prob = scanResult ? Math.round(scanResult.aiProbabilityScore) : 0;
  const radius = 54;
  const circumference = 2 * Math.PI * radius;
  const dashOffset = circumference - (prob / 100) * circumference;

  const radarData = scanResult
    ? [
        { metric: 'Jitter', risk: Math.round(scanResult.metrics.pitchJitterScore) },
        { metric: 'Shimmer', risk: Math.round(scanResult.metrics.amplitudeShimmerScore) },
        { metric: 'HF Cutoff', risk: Math.round(scanResult.metrics.highFreqAttenuationScore) },
        { metric: 'Silence', risk: Math.round(scanResult.metrics.silenceFloorScore) },
        { metric: 'Replay', risk: Math.round(scanResult.metrics.replayArtifactScore) },
        { metric: 'Mel Ent', risk: Math.round(scanResult.metrics.melEntropyScore) },
      ]
    : [];

  return (
    <div className={`max-w-7xl mx-auto px-4 sm:px-6 py-8 space-y-8 ${seniorMode ? 'senior-mode' : ''}`}>
      {/* Hero Banner */}
      <motion.section
        initial={{ opacity: 0, y: 14 }}
        animate={{ opacity: 1, y: 0 }}
        className="glass-panel scan-beam rounded-3xl p-6 sm:p-10 relative overflow-hidden"
      >
        <div className="relative z-10 grid lg:grid-cols-12 gap-8 items-start">
          <div className="lg:col-span-7 space-y-5">
            <div className="inline-flex items-center gap-2 px-3.5 py-1.5 rounded-full bg-indigo-500/15 border border-indigo-400/35 text-indigo-200 text-xs font-semibold shadow-glowIndigo">
              <Sparkles className="w-3.5 h-3.5 text-indigo-300" />
              8-Metric Acoustic Forensics · Live Speakerphone Trap · Legal PDF Dossier
            </div>

            <h1 className="text-3xl sm:text-5xl font-extrabold tracking-tight text-white leading-[1.1]">
              Expose AI Voice Clones Before They{' '}
              <span className="bg-gradient-to-r from-indigo-400 via-violet-300 to-emerald-400 bg-clip-text text-transparent">
                Hijack Your Family’s Trust.
              </span>
            </h1>

            <p className="text-slate-300 text-sm sm:text-base max-w-2xl leading-relaxed">
              Scammers only need 3 seconds of public social audio to clone a loved one or CEO’s voice.
              Analyze uploaded calls, monitor a live speakerphone call every 3 seconds with automatic telephony
              calibration, or verify callers with an out-of-band 60-second Rolling Safe-Word.
            </p>

            {/* Live Reactive Acoustic Oscilloscope */}
            <div className="space-y-1.5">
              <div className="flex items-center justify-between text-[10px] font-mono uppercase tracking-wider text-slate-400">
                <span className="flex items-center gap-1.5">
                  <span className="w-1.5 h-1.5 rounded-full bg-indigo-400 animate-ping" />
                  Live GhostPrint Harmonic Carrier
                </span>
                <span>
                  {scanning
                    ? 'ANALYZING FFT FRAMES...'
                    : scanResult
                    ? `${scanResult.generatorSignature} (${scanResult.aiProbabilityScore.toFixed(1)}%)`
                    : 'READY FOR AUDIO INGESTION'}
                </span>
              </div>
              <LiveOscilloscope
                verdict={scanResult?.verdict}
                active={scanning || isRecording || liveMonitoring}
              />
            </div>

            {/* 3 One-Click Java DSP Presets */}
            <div className="pt-1 space-y-2.5">
              <div className="text-[11px] font-mono uppercase tracking-wider text-slate-400">
                1-Click Java DSP Lab Presets (Live Synthesized WAV Streams):
              </div>
              <div className="flex flex-wrap gap-2.5">
                <motion.button
                  whileHover={{ scale: 1.02 }}
                  whileTap={{ scale: 0.98 }}
                  type="button"
                  disabled={scanning || liveMonitoring}
                  onClick={() => handleTestPreset('AI_CLONE_VOCODER')}
                  className="flex items-center gap-2 px-4 py-2.5 rounded-xl bg-red-500/15 hover:bg-red-500/25 border border-red-500/40 text-red-200 text-xs font-semibold transition shadow-glowCrimson disabled:opacity-60"
                >
                  <ShieldAlert className="w-4 h-4 text-red-400" />
                  {activePreset === 'AI_CLONE_VOCODER' ? 'Scanning...' : '1. Synthetic AI-Clone Vocoder'}
                </motion.button>

                <motion.button
                  whileHover={{ scale: 1.02 }}
                  whileTap={{ scale: 0.98 }}
                  type="button"
                  disabled={scanning || liveMonitoring}
                  onClick={() => handleTestPreset('REPLAY_ATTACK_SIMULATED')}
                  className="flex items-center gap-2 px-4 py-2.5 rounded-xl bg-amber-500/15 hover:bg-amber-500/25 border border-amber-500/40 text-amber-200 text-xs font-semibold transition disabled:opacity-60"
                >
                  <Radio className="w-4 h-4 text-amber-400" />
                  {activePreset === 'REPLAY_ATTACK_SIMULATED' ? 'Scanning...' : '2. Speaker Replay Attack'}
                </motion.button>

                <motion.button
                  whileHover={{ scale: 1.02 }}
                  whileTap={{ scale: 0.98 }}
                  type="button"
                  disabled={scanning || liveMonitoring}
                  onClick={() => handleTestPreset('NATURAL_HUMAN')}
                  className="flex items-center gap-2 px-4 py-2.5 rounded-xl bg-emerald-500/15 hover:bg-emerald-500/25 border border-emerald-500/40 text-emerald-200 text-xs font-semibold transition shadow-glowEmerald disabled:opacity-60"
                >
                  <ShieldCheck className="w-4 h-4 text-emerald-400" />
                  {activePreset === 'NATURAL_HUMAN' ? 'Scanning...' : '3. Natural Human Voice'}
                </motion.button>
              </div>
            </div>
          </div>

          {/* 3 Input Modes Panel */}
          <div className="lg:col-span-5 space-y-3">
            <div className="grid grid-cols-3 gap-1.5 p-1 rounded-2xl bg-[#04070f] border border-slate-800/90">
              {[
                { id: 'upload', label: 'Upload Audio', icon: Upload },
                { id: 'record', label: 'Voice Note', icon: Mic },
                { id: 'speakerphone', label: 'Live Call', icon: Radio },
              ].map((tab) => {
                const active = inputMode === tab.id;
                return (
                  <button
                    key={tab.id}
                    type="button"
                    onClick={() => {
                      if (liveMonitoring && tab.id !== 'speakerphone') stopLiveMonitor();
                      setInputMode(tab.id);
                    }}
                    className={`relative py-2.5 px-2 rounded-xl text-[11px] font-semibold flex items-center justify-center gap-1.5 transition ${
                      active ? 'text-white' : 'text-slate-400 hover:text-white'
                    }`}
                  >
                    {active && (
                      <motion.span
                        layoutId="inputModeTab"
                        transition={{ type: 'spring', stiffness: 450, damping: 32 }}
                        className="absolute inset-0 rounded-xl bg-gradient-to-r from-indigo-600 to-violet-600 shadow-glowIndigo"
                      />
                    )}
                    <tab.icon className="w-3.5 h-3.5 relative z-10" />
                    <span className="relative z-10">{tab.label}</span>
                  </button>
                );
              })}
            </div>

            <AnimatePresence mode="wait">
              {inputMode === 'upload' && (
                <motion.div
                  key="upload"
                  initial={{ opacity: 0, y: 6 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={{ opacity: 0, y: -6 }}
                  onDragOver={(e) => e.preventDefault()}
                  onDrop={handleDrop}
                  onClick={() => fileInputRef.current?.click()}
                  className="cursor-pointer rounded-2xl border-2 border-dashed border-indigo-500/35 hover:border-indigo-400/75 bg-[#04070f]/80 p-6 text-center transition group"
                >
                  <input
                    ref={fileInputRef}
                    type="file"
                    accept=".wav,.mp3,.ogg,.webm,audio/*"
                    onChange={handleFileChange}
                    className="hidden"
                  />
                  <div className="w-12 h-12 rounded-2xl bg-indigo-500/15 border border-indigo-400/30 flex items-center justify-center mx-auto mb-2.5 text-indigo-300 group-hover:scale-110 transition-transform">
                    <Upload className="w-5 h-5" />
                  </div>
                  <div className="text-sm font-bold text-white">AI Voice-Clone X-Ray Dropzone</div>
                  <div className="text-xs text-slate-400 mt-1">
                    Drop <span className="font-mono text-indigo-300">.wav / .mp3 / .ogg / .webm</span> or click to browse
                  </div>
                  {selectedFile && (
                    <div className="mt-3 inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-indigo-500/15 border border-indigo-400/30 text-indigo-200 text-xs font-mono">
                      <FileAudio className="w-3.5 h-3.5" />
                      {selectedFile.name}
                    </div>
                  )}
                </motion.div>
              )}

              {inputMode === 'record' && (
                <motion.div
                  key="record"
                  initial={{ opacity: 0, y: 6 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={{ opacity: 0, y: -6 }}
                  className="rounded-2xl border border-indigo-500/30 bg-[#04070f]/85 p-6 text-center space-y-3"
                >
                  <div className="text-sm font-bold text-white">Record Voice Note / Voicemail</div>
                  <p className="text-xs text-slate-400">
                    Capture 3–10 seconds of speech directly from your mic and inspect all 8 acoustic layers immediately.
                  </p>
                  {isRecording ? (
                    <button
                      type="button"
                      onClick={stopRecording}
                      className="px-5 py-2.5 rounded-xl bg-red-600 hover:bg-red-500 text-white text-xs font-bold inline-flex items-center gap-2 animate-pulse"
                    >
                      <Square className="w-3.5 h-3.5" />
                      Stop &amp; Analyze ({recordSeconds}s)
                    </button>
                  ) : (
                    <button
                      type="button"
                      onClick={startRecording}
                      disabled={scanning}
                      className="px-5 py-2.5 rounded-xl bg-gradient-to-r from-violet-600 to-indigo-600 hover:from-violet-500 hover:to-indigo-500 text-white text-xs font-bold inline-flex items-center gap-2 transition shadow-glowIndigo"
                    >
                      <Mic className="w-4 h-4" />
                      Start Voice Recording
                    </button>
                  )}
                </motion.div>
              )}

              {inputMode === 'speakerphone' && (
                <motion.div
                  key="speakerphone"
                  initial={{ opacity: 0, y: 6 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={{ opacity: 0, y: -6 }}
                  className="rounded-2xl border border-red-500/35 bg-[#04070f]/90 p-5 space-y-3"
                >
                  <div className="flex items-center justify-between">
                    <div>
                      <div className="text-sm font-bold text-white flex items-center gap-1.5">
                        <Radio className={`w-4 h-4 ${liveMonitoring ? 'text-red-400 animate-ping' : 'text-indigo-400'}`} />
                        Live Call Speakerphone Monitor
                      </div>
                      <div className="text-[11px] text-slate-400">
                        Put phone on speaker — streams 3-sec chunks to <span className="font-mono">/analyze-chunk</span>
                      </div>
                    </div>
                    {liveMonitoring && (
                      <span className="px-2 py-0.5 rounded bg-red-500/20 text-red-300 font-mono text-[10px]">
                        {liveChunksScanned} chunks
                      </span>
                    )}
                  </div>

                  <div className="h-16 rounded-xl bg-slate-950 border border-slate-800 px-2 py-2 flex items-end gap-1">
                    {liveBars.map((h, i) => (
                      <div
                        key={i}
                        style={{ height: `${h}%` }}
                        className={`flex-1 rounded-t transition-all duration-75 ${
                          liveMonitoring
                            ? 'bg-gradient-to-t from-indigo-500 via-violet-400 to-rose-400'
                            : 'bg-slate-800'
                        }`}
                      />
                    ))}
                  </div>

                  {liveMonitoring ? (
                    <button
                      type="button"
                      onClick={stopLiveMonitor}
                      className="w-full py-2.5 rounded-xl bg-red-600 hover:bg-red-500 text-white text-xs font-bold flex items-center justify-center gap-2"
                    >
                      <Square className="w-3.5 h-3.5" />
                      Stop Live Speakerphone Trap
                    </button>
                  ) : (
                    <button
                      type="button"
                      onClick={startLiveMonitor}
                      className="w-full py-2.5 rounded-xl bg-gradient-to-r from-red-600 to-indigo-600 hover:from-red-500 hover:to-indigo-500 text-white text-xs font-bold flex items-center justify-center gap-2 transition shadow-glowCrimson"
                    >
                      <Radio className="w-4 h-4" />
                      Activate Live Speakerphone Monitor
                    </button>
                  )}
                </motion.div>
              )}
            </AnimatePresence>

            {/* Call Context Controls */}
            <div className="rounded-2xl bg-[#04070f]/85 border border-slate-800/90 p-4 space-y-2.5">
              <div className="grid grid-cols-2 gap-2 text-xs">
                <label className="flex items-center gap-2 text-slate-300 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={unknownCaller}
                    onChange={(e) => setUnknownCaller(e.target.checked)}
                    className="rounded border-slate-600 bg-slate-900 text-indigo-500"
                  />
                  Unknown Caller ID
                </label>
                <label className="flex items-center gap-2 text-slate-300 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={compressedCodec}
                    onChange={(e) => setCompressedCodec(e.target.checked)}
                    className="rounded border-slate-600 bg-slate-900 text-indigo-500"
                  />
                  Telephony 8kHz Mode
                </label>
              </div>
              <input
                type="text"
                value={callerNotes}
                onChange={(e) => setCallerNotes(e.target.value)}
                placeholder="Optional call pretext (e.g. 'digital arrest', 'urgent wire transfer')"
                className="w-full px-3 py-2 rounded-lg bg-[#0B1222] border border-slate-800 text-xs text-slate-200 placeholder:text-slate-500 focus:outline-none focus:border-indigo-500"
              />
              {audioPreviewUrl && (
                <div className="pt-1">
                  <div className="text-[11px] font-mono text-slate-400 mb-1 flex items-center gap-1">
                    <Volume2 className="w-3 h-3 text-indigo-400" />
                    Sample Playback Stream
                  </div>
                  <audio controls src={audioPreviewUrl} className="w-full h-8" />
                </div>
              )}
            </div>
          </div>
        </div>
      </motion.section>

      {error && (
        <div className="p-4 rounded-2xl bg-red-500/15 border border-red-500/35 text-sm text-red-200 flex items-center gap-2.5">
          <AlertTriangle className="w-5 h-5 text-red-400 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {scanning && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          className="glass-panel rounded-2xl p-8 text-center space-y-3"
        >
          <div className="w-12 h-12 rounded-full border-2 border-indigo-400 border-t-transparent animate-spin mx-auto" />
          <div className="text-sm font-semibold text-white">
            Running 8-Metric Java DSP, Replay Comb-Filter &amp; Mel-Entropy Forensics...
          </div>
        </motion.div>
      )}

      {/* Forensic Results Dashboard */}
      {scanResult && !scanning && (
        <motion.section
          ref={resultsRef}
          initial={{ opacity: 0, y: 18 }}
          animate={{ opacity: 1, y: 0 }}
          className="space-y-6"
        >
          <div className="grid lg:grid-cols-12 gap-6">
            {/* Radial AI Clone Probability Gauge */}
            <div className={`lg:col-span-4 ${vStyle.panel} rounded-2xl p-6 flex flex-col justify-between space-y-4`}>
              <div className="space-y-3">
                <div className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-full border text-xs font-bold ${vStyle.badge}`}>
                  <vStyle.icon className="w-3.5 h-3.5" />
                  {vStyle.label}
                </div>

                <div className="flex flex-wrap gap-1.5 text-[10px] font-mono">
                  <span className="px-2 py-0.5 rounded bg-indigo-500/20 border border-indigo-400/30 text-indigo-200 flex items-center gap-1">
                    <Cpu className="w-3 h-3" />
                    {scanResult.generatorSignature}
                  </span>
                  <span className="px-2 py-0.5 rounded bg-slate-800/90 border border-slate-700 text-slate-300">
                    {scanResult.channelMode}
                  </span>
                </div>

                <div className="py-2 flex items-center justify-center relative">
                  <svg className="w-44 h-44 -rotate-90 drop-shadow-[0_0_16px_rgba(99,102,241,0.22)]" viewBox="0 0 128 128">
                    <circle cx="64" cy="64" r={radius} fill="none" stroke="rgba(148,163,184,0.14)" strokeWidth="10" />
                    <circle
                      cx="64"
                      cy="64"
                      r={radius}
                      fill="none"
                      stroke={vStyle.ring}
                      strokeWidth="10"
                      strokeLinecap="round"
                      strokeDasharray={circumference}
                      strokeDashoffset={dashOffset}
                      style={{ transition: 'stroke-dashoffset 0.85s cubic-bezier(0.22, 1, 0.36, 1)' }}
                    />
                  </svg>
                  <div className="absolute text-center">
                    <div className="text-3xl font-extrabold font-mono text-white">
                      <AnimatedNumber value={scanResult.aiProbabilityScore} />
                    </div>
                    <div className="text-[10px] font-mono uppercase tracking-wider text-slate-400">
                      AI Clone Risk
                    </div>
                  </div>
                </div>
              </div>

              <div className="space-y-3 text-xs">
                <div className="p-3 rounded-xl bg-[#04070f]/80 border border-slate-800/90 text-slate-200 leading-relaxed">
                  <span className="font-bold text-indigo-300 block mb-0.5">Step-Up Recommendation:</span>
                  {scanResult.stepUpRecommendation}
                </div>

                {scanResult.id && (
                  <motion.button
                    whileHover={{ scale: 1.02 }}
                    whileTap={{ scale: 0.98 }}
                    type="button"
                    onClick={() => downloadPdfCertificate(scanResult.id)}
                    className="w-full py-2.5 px-4 rounded-xl bg-gradient-to-r from-indigo-600 to-violet-600 hover:from-indigo-500 hover:to-violet-500 text-white font-bold text-xs flex items-center justify-center gap-2 transition shadow-glowIndigo"
                  >
                    <Download className="w-4 h-4" />
                    Download Official Forensic Evidence PDF
                  </motion.button>
                )}

                <div className="flex items-center justify-between text-[11px] font-mono text-slate-400 pt-1">
                  <span className="flex items-center gap-1">
                    <Fingerprint className="w-3.5 h-3.5 text-indigo-400" />
                    SHA-256: {scanResult.fileSha256Hash.slice(0, 14)}...
                  </span>
                  <span>
                    {scanResult.sampleRate} Hz · {(scanResult.durationMs / 1000).toFixed(2)}s
                  </span>
                </div>
              </div>
            </div>

            {/* Interactive Waveform + GhostPrint Radar Fingerprint */}
            <div className="lg:col-span-8 glass-panel rounded-2xl p-6 flex flex-col justify-between space-y-5">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <h2 className="text-base font-bold text-white flex items-center gap-2">
                    <Waves className="w-4 h-4 text-indigo-400" />
                    Spectral Anomaly Waveform &amp; GhostPrint Radar
                  </h2>
                  <p className="text-xs text-slate-400">
                    Hover waveform bars to inspect local amplitude; radar polygon plots acoustic spoof dimensions
                  </p>
                </div>
                <span className="px-2.5 py-1 rounded-lg bg-slate-900 border border-slate-700/80 text-[11px] font-mono text-indigo-300">
                  {scanResult.decodingMethod}
                </span>
              </div>

              <div className="grid md:grid-cols-12 gap-4 items-center">
                {/* Multi-bar Waveform */}
                <div className="md:col-span-7 relative h-48 rounded-xl bg-[#04070f] border border-slate-800/90 px-3 py-4 flex items-end gap-[2px] overflow-hidden">
                  {(scanResult.waveformPreview || []).map((bin, idx) => {
                    const heightPct = Math.max(8, Math.min(100, bin.amplitude * 100));
                    return (
                      <motion.div
                        key={idx}
                        initial={{ scaleY: 0 }}
                        animate={{ scaleY: 1 }}
                        transition={{ delay: idx * 0.003, duration: 0.25 }}
                        onMouseEnter={() => setHoveredBin(bin)}
                        onMouseLeave={() => setHoveredBin(null)}
                        style={{ height: `${heightPct}%` }}
                        className={`flex-1 rounded-t-sm origin-bottom cursor-crosshair transition-colors ${
                          bin.suspicious
                            ? 'bg-gradient-to-t from-red-600 to-rose-400 animate-pulse'
                            : 'bg-gradient-to-t from-indigo-600/80 to-violet-400/90 hover:from-indigo-400 hover:to-cyan-300'
                        }`}
                      />
                    );
                  })}

                  {hoveredBin && (
                    <div className="absolute top-2 right-3 px-2.5 py-1 rounded-lg bg-slate-900/95 border border-indigo-400/35 text-[11px] font-mono text-slate-200 pointer-events-none">
                      t={hoveredBin.timeSec}s · amp={(hoveredBin.amplitude * 100).toFixed(0)}% ·{' '}
                      <span className={hoveredBin.suspicious ? 'text-red-400 font-bold' : 'text-emerald-400'}>
                        {hoveredBin.suspicious ? 'ARTIFACT' : 'ORGANIC'}
                      </span>
                    </div>
                  )}
                </div>

                {/* GhostPrint 6-Axis Acoustic Radar */}
                <div className="md:col-span-5 h-48 rounded-xl bg-[#04070f] border border-slate-800/90 p-2 flex flex-col">
                  <div className="text-[10px] font-mono uppercase tracking-wider text-slate-400 px-2 flex items-center gap-1">
                    <RadarIcon className="w-3 h-3 text-indigo-400" />
                    Acoustic Spoof Polygon
                  </div>
                  <div className="flex-1 min-h-0">
                    <ResponsiveContainer width="100%" height="100%">
                      <RadarChart data={radarData} outerRadius="68%">
                        <PolarGrid stroke="rgba(148,163,184,0.18)" />
                        <PolarAngleAxis dataKey="metric" tick={{ fill: '#cbd5e1', fontSize: 10 }} />
                        <Tooltip
                          contentStyle={{
                            backgroundColor: '#0D1322',
                            borderColor: 'rgba(99,102,241,0.35)',
                            borderRadius: '10px',
                            fontSize: '11px',
                          }}
                        />
                        <Radar
                          name="Spoof Risk"
                          dataKey="risk"
                          stroke={vStyle.ring}
                          fill={vStyle.fill}
                          strokeWidth={2}
                        />
                      </RadarChart>
                    </ResponsiveContainer>
                  </div>
                </div>
              </div>

              <div>
                <div className="text-xs font-semibold text-slate-300 mb-2 flex items-center gap-1.5">
                  <Activity className="w-3.5 h-3.5 text-red-400" />
                  Flagged Acoustic Anomaly Timestamps ({scanResult.anomalyTimeline?.length || 0})
                </div>
                {scanResult.anomalyTimeline && scanResult.anomalyTimeline.length > 0 ? (
                  <div className="grid sm:grid-cols-2 gap-2 max-h-36 overflow-y-auto pr-1">
                    {scanResult.anomalyTimeline.map((seg, i) => (
                      <div
                        key={i}
                        className="p-2.5 rounded-xl bg-red-500/10 border border-red-500/25 text-xs flex flex-col gap-0.5"
                      >
                        <div className="flex items-center justify-between font-mono">
                          <span className="text-red-300 font-bold">
                            {seg.startSec.toFixed(2)}s – {seg.endSec.toFixed(2)}s
                          </span>
                          <span className="text-[10px] px-1.5 py-0.5 rounded bg-red-500/20 text-red-200">
                            {seg.confidence}% conf
                          </span>
                        </div>
                        <div className="text-[11px] font-semibold text-white">{seg.artifactType}</div>
                        <div className="text-[11px] text-slate-400">{seg.explanation}</div>
                      </div>
                    ))}
                  </div>
                ) : (
                  <div className="p-3 rounded-xl bg-emerald-500/10 border border-emerald-500/25 text-xs text-emerald-200 flex items-center gap-2">
                    <CheckCircle2 className="w-4 h-4 text-emerald-400" />
                    No synthetic digital silence floors, replay loops, or splice anomalies detected in timeline.
                  </div>
                )}
              </div>
            </div>
          </div>

          {/* 8-Metric Physiological, Spectral & Replay Breakdown */}
          <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-4">
            {[
              {
                title: '1. Pitch Jitter (Glottal F0)',
                val: scanResult.metrics.pitchJitterScore,
                score: `${scanResult.metrics.pitchJitterScore.toFixed(0)}/100`,
                detail: scanResult.metrics.pitchJitterDetail,
              },
              {
                title: '2. Amplitude Shimmer',
                val: scanResult.metrics.amplitudeShimmerScore,
                score: `${scanResult.metrics.amplitudeShimmerScore.toFixed(0)}/100`,
                detail: scanResult.metrics.amplitudeShimmerDetail,
              },
              {
                title: '3. High-Freq (8–10+ kHz)',
                val: scanResult.metrics.highFreqAttenuationScore,
                score: `${scanResult.metrics.highFreqAttenuationScore.toFixed(0)}/100`,
                detail: scanResult.metrics.highFreqAttenuationDetail,
              },
              {
                title: '4. Silence & Micro-Breath',
                val: scanResult.metrics.silenceFloorScore,
                score: `${scanResult.metrics.silenceFloorScore.toFixed(0)}/100`,
                detail: scanResult.metrics.silenceFloorDetail,
              },
              {
                title: '5. Replay-Attack Comb Echo',
                val: scanResult.metrics.replayArtifactScore,
                score: `${scanResult.metrics.replayArtifactScore.toFixed(0)}/100`,
                detail: scanResult.metrics.replayArtifactDetail,
              },
              {
                title: '6. Mel-Band Energy Entropy',
                val: scanResult.metrics.melEntropyScore,
                score: `${scanResult.metrics.melEntropyScore.toFixed(0)}/100`,
                detail: scanResult.metrics.melEntropyDetail,
              },
              {
                title: '7. Formant & ZCR Continuity',
                val: scanResult.metrics.zcrContinuityScore,
                score: `${scanResult.metrics.zcrContinuityScore.toFixed(0)}/100`,
                detail: scanResult.metrics.zcrContinuityDetail,
              },
              {
                title: '8. Call-Context Multiplier',
                val: scanResult.metrics.contextRiskMultiplier > 1.05 ? 75 : 15,
                score: `${scanResult.metrics.contextRiskMultiplier.toFixed(2)}x`,
                detail: scanResult.metrics.contextRiskDetail,
              },
            ].map((card, idx) => {
              const barColor =
                card.val >= 65 ? 'bg-red-500' : card.val >= 35 ? 'bg-amber-500' : 'bg-emerald-500';
              const textColor =
                card.val >= 65 ? 'text-red-400' : card.val >= 35 ? 'text-amber-400' : 'text-emerald-400';
              return (
                <motion.div
                  key={idx}
                  initial={{ opacity: 0, y: 12 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={{ delay: idx * 0.04 }}
                  className="glass-panel glass-panel-hover rounded-2xl p-4 space-y-2"
                >
                  <div className="flex items-center justify-between gap-2">
                    <div className="text-xs font-semibold text-slate-200">{card.title}</div>
                    <div className={`text-sm font-extrabold font-mono ${textColor}`}>{card.score}</div>
                  </div>
                  <div className="h-1.5 w-full rounded-full bg-slate-800/90 overflow-hidden">
                    <motion.div
                      initial={{ width: 0 }}
                      animate={{ width: `${Math.min(100, Math.max(6, card.val))}%` }}
                      transition={{ duration: 0.7, ease: 'easeOut' }}
                      className={`h-full rounded-full ${barColor}`}
                    />
                  </div>
                  <p className="text-[11px] text-slate-400 leading-relaxed">{card.detail}</p>
                </motion.div>
              );
            })}
          </div>
        </motion.section>
      )}

      {/* Golden Rules */}
      <section className="glass-panel rounded-2xl p-6">
        <div className="flex flex-wrap items-center justify-between gap-2 mb-4">
          <h3 className="text-base font-bold text-white flex items-center gap-2">
            <PhoneCall className="w-4 h-4 text-amber-400" />
            Golden Rules Against AI Voice-Cloning Vishing Calls
          </h3>
          <span className="text-xs font-mono text-slate-400">Zero-Trust Human Protocol</span>
        </div>
        <div className="grid md:grid-cols-3 gap-4 text-xs sm:text-sm">
          <div className="p-4 rounded-xl bg-[#04070f]/80 border border-slate-800/90 space-y-1 glass-panel-hover">
            <div className="font-bold text-indigo-300">1. Never Trust Voice Alone</div>
            <p className="text-slate-400">
              AI clones replicate crying, panic, and accents from 3-second social clips. Always demand your
              Family or Executive Rolling Safe-Word.
            </p>
          </div>
          <div className="p-4 rounded-xl bg-[#04070f]/80 border border-slate-800/90 space-y-1 glass-panel-hover">
            <div className="font-bold text-amber-300">2. Beware Urgency &amp; Secrecy</div>
            <p className="text-slate-400">
              “Don’t hang up”, “Digital Arrest”, or “Send UPI / Wire immediately” are universal markers of AI
              vishing extortion.
            </p>
          </div>
          <div className="p-4 rounded-xl bg-[#04070f]/80 border border-slate-800/90 space-y-1 glass-panel-hover">
            <div className="font-bold text-emerald-300">3. Hang Up &amp; Direct Callback</div>
            <p className="text-slate-400">
              End the incoming call and dial the saved contact number yourself — or issue a one-time Anti-Replay
              Challenge.
            </p>
          </div>
        </div>
      </section>
    </div>
  );
}
