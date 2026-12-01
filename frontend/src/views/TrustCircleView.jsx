import React, { useState, useEffect, useCallback } from 'react';
import { motion, AnimatePresence } from 'framer-motion';
import {
  Shield,
  ShieldAlert,
  ShieldCheck,
  RefreshCw,
  Copy,
  Check,
  KeyRound,
  UserPlus,
  PlusCircle,
  Siren,
  Sparkles,
  Lock,
  MessageSquareWarning,
  Building2,
  Users,
} from 'lucide-react';
import apiClient, { extractErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';

export default function TrustCircleView() {
  const { user, seniorMode, setAuthModalOpen } = useAuth();

  const [circles, setCircles] = useState([]);
  const [selectedCircleId, setSelectedCircleId] = useState(null);
  const [safeWordData, setSafeWordData] = useState(null);
  const [secondsLeft, setSecondsLeft] = useState(60);

  const [challenge, setChallenge] = useState(null);
  const [challengeSecondsLeft, setChallengeSecondsLeft] = useState(0);
  const [spokenPhrase, setSpokenPhrase] = useState('');
  const [callerPhone, setCallerPhone] = useState('');
  const [verifyResult, setVerifyResult] = useState(null);

  const [newCircleName, setNewCircleName] = useState('');
  const [newCircleType, setNewCircleType] = useState('FAMILY_SHIELD');
  const [inviteCodeInput, setInviteCodeInput] = useState('');
  const [duressPhraseInput, setDuressPhraseInput] = useState('');
  const [copiedCode, setCopiedCode] = useState(false);

  const [statusMessage, setStatusMessage] = useState('');
  const [error, setError] = useState('');

  const loadCircles = useCallback(async () => {
    if (!user) return;
    try {
      const res = await apiClient.get('/circles');
      setCircles(res.data);
      if (res.data.length > 0 && !selectedCircleId) {
        setSelectedCircleId(res.data[0].id);
      }
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to load Trust Circles'));
    }
  }, [user, selectedCircleId]);

  const fetchSafeWord = useCallback(async (circleId) => {
    if (!user || !circleId) return;
    try {
      const res = await apiClient.get(`/circles/${circleId}/safeword`);
      setSafeWordData(res.data);
      setSecondsLeft(res.data.secondsRemaining);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to fetch rolling Safe-Word'));
    }
  }, [user]);

  useEffect(() => {
    loadCircles();
  }, [loadCircles]);

  useEffect(() => {
    if (selectedCircleId) {
      fetchSafeWord(selectedCircleId);
      setChallenge(null);
    }
  }, [selectedCircleId, fetchSafeWord]);

  useEffect(() => {
    if (!safeWordData || !selectedCircleId) return;
    const interval = setInterval(() => {
      setSecondsLeft((prev) => {
        if (prev <= 1) {
          fetchSafeWord(selectedCircleId);
          return safeWordData.rotationSeconds;
        }
        return prev - 1;
      });
    }, 1000);
    return () => clearInterval(interval);
  }, [safeWordData, selectedCircleId, fetchSafeWord]);

  useEffect(() => {
    if (!challenge) return;
    const interval = setInterval(() => {
      const diff = Math.max(0, Math.round((new Date(challenge.expiresAt).getTime() - Date.now()) / 1000));
      setChallengeSecondsLeft(diff);
    }, 1000);
    return () => clearInterval(interval);
  }, [challenge]);

  if (!user) {
    return (
      <div className="max-w-3xl mx-auto px-4 py-16 text-center">
        <div className="glass-panel rounded-3xl p-8 space-y-4">
          <div className="w-14 h-14 rounded-2xl bg-indigo-500/20 border border-indigo-400/30 flex items-center justify-center mx-auto text-indigo-400">
            <Lock className="w-7 h-7" />
          </div>
          <h2 className="text-2xl font-bold text-white">Family &amp; Executive Rolling Safe-Word Shield</h2>
          <p className="text-sm text-slate-400 max-w-lg mx-auto">
            Sign in with the 1-click Demo Account (<span className="font-mono text-indigo-300">demo@voicevault.ai</span>)
            to switch between <strong>Hussain Family Shield</strong> and <strong>Codestrikers Wire Guard</strong>,
            issue 90s Anti-Replay Challenges, and test the Silent Duress trap.
          </p>
          <button
            onClick={() => setAuthModalOpen(true)}
            className="px-6 py-3 rounded-xl bg-gradient-to-r from-indigo-600 to-violet-600 hover:from-indigo-500 hover:to-violet-500 text-white font-semibold text-sm transition shadow-glowIndigo"
          >
            Sign In / Launch Demo Shield
          </button>
        </div>
      </div>
    );
  }

  const activeCircle = circles.find((c) => c.id === selectedCircleId);

  const handleGenerateChallenge = async () => {
    if (!selectedCircleId) return;
    setError('');
    try {
      const res = await apiClient.post(`/circles/${selectedCircleId}/challenge`);
      setChallenge(res.data);
      setChallengeSecondsLeft(90);
    } catch (err) {
      setError(extractErrorMessage(err));
    }
  };

  const handleVerifyCaller = async (e) => {
    e.preventDefault();
    if (!selectedCircleId || !spokenPhrase.trim()) return;
    setError('');
    try {
      const res = await apiClient.post(`/circles/${selectedCircleId}/verify-caller`, {
        spokenPhrase,
        callerPhoneNumber: callerPhone,
      });
      setVerifyResult(res.data);
      loadCircles();
    } catch (err) {
      setError(extractErrorMessage(err));
    }
  };

  const handleCreateCircle = async (e) => {
    e.preventDefault();
    setError('');
    try {
      const res = await apiClient.post('/circles', {
        circleName: newCircleName,
        circleType: newCircleType,
        rotationSeconds: 60,
      });
      setNewCircleName('');
      setCircles((prev) => [...prev, res.data]);
      setSelectedCircleId(res.data.id);
      setStatusMessage(`Created Trust Circle "${res.data.circleName}" (${res.data.circleType})`);
    } catch (err) {
      setError(extractErrorMessage(err));
    }
  };

  const handleJoinCircle = async (e) => {
    e.preventDefault();
    setError('');
    try {
      const res = await apiClient.post('/circles/join', { inviteCode: inviteCodeInput });
      setInviteCodeInput('');
      await loadCircles();
      setSelectedCircleId(res.data.id);
      setStatusMessage(`Joined Trust Circle "${res.data.circleName}"`);
    } catch (err) {
      setError(extractErrorMessage(err));
    }
  };

  const handleSetDuress = async (e) => {
    e.preventDefault();
    if (!selectedCircleId) return;
    setError('');
    try {
      await apiClient.post(`/circles/${selectedCircleId}/duress-phrase`, {
        duressPhrase: duressPhraseInput,
      });
      setDuressPhraseInput('');
      await loadCircles();
      setStatusMessage('Personal Silent Duress Phrase updated (stored securely as SHA-256 hash).');
    } catch (err) {
      setError(extractErrorMessage(err));
    }
  };

  const copyInvite = (code) => {
    navigator.clipboard.writeText(code);
    setCopiedCode(true);
    setTimeout(() => setCopiedCode(false), 1800);
  };

  const rotationTotal = safeWordData?.rotationSeconds || 60;
  const ringRadius = 38;
  const ringCircumference = 2 * Math.PI * ringRadius;
  const ringOffset = ringCircumference - (secondsLeft / rotationTotal) * ringCircumference;
  const safeWords = safeWordData ? safeWordData.currentSafePhrase.toUpperCase().split('-') : [];

  return (
    <div className={`max-w-7xl mx-auto px-4 sm:px-6 py-8 space-y-6 ${seniorMode ? 'senior-mode' : ''}`}>
      {/* Header & Circle Switcher */}
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl sm:text-3xl font-extrabold text-white flex items-center gap-2.5">
            <Shield className="w-7 h-7 text-indigo-400" />
            Family &amp; Executive Rolling Safe-Word Shield
          </h1>
          <p className="text-xs sm:text-sm text-slate-400 mt-1">
            Out-of-band RFC 6238 HMAC-SHA256 rotating Safe-Phrases, 90s Anti-Replay Challenges &amp; Silent Duress
          </p>
        </div>

        {circles.length > 0 && (
          <div className="flex flex-wrap items-center gap-2">
            {circles.map((c) => (
              <button
                key={c.id}
                onClick={() => {
                  setSelectedCircleId(c.id);
                  setVerifyResult(null);
                }}
                className={`px-3.5 py-2 rounded-xl text-xs font-semibold border transition flex items-center gap-2 ${
                  c.id === selectedCircleId
                    ? 'bg-gradient-to-r from-indigo-600/30 to-violet-600/30 border-indigo-400/50 text-white shadow-glowIndigo'
                    : 'bg-slate-900/80 border-slate-800 text-slate-400 hover:text-white'
                }`}
              >
                {c.circleType === 'EXECUTIVE_WIRE_GUARD' ? (
                  <Building2 className="w-3.5 h-3.5 text-violet-300" />
                ) : (
                  <Users className="w-3.5 h-3.5 text-emerald-300" />
                )}
                <span>{c.circleName}</span>
                {c.alertStatus === 'CRITICAL_DURESS_ALERT' && (
                  <span className="w-2 h-2 rounded-full bg-red-500 animate-ping" />
                )}
              </button>
            ))}
          </div>
        )}
      </div>

      {activeCircle?.alertStatus === 'CRITICAL_DURESS_ALERT' && verifyResult?.outcome !== 'SILENT_DURESS_TRIGGERED' && (
        <motion.div
          initial={{ opacity: 0, y: -8 }}
          animate={{ opacity: 1, y: 0 }}
          className="glass-panel-crimson rounded-2xl p-4 flex flex-wrap items-center justify-between gap-3"
        >
          <div className="flex items-center gap-3">
            <Siren className="w-6 h-6 text-red-400 animate-bounce shrink-0" />
            <div>
              <div className="text-sm font-bold text-red-200">
                CRITICAL DURESS ALERT ACTIVE IN "{activeCircle.circleName}"
              </div>
              <div className="text-xs text-red-300/90">
                A circle member triggered the Silent Duress Protocol. Open the Forensic Vault Guardian Feed to inspect or resolve.
              </div>
            </div>
          </div>
        </motion.div>
      )}

      {error && (
        <div className="p-3.5 rounded-xl bg-red-500/15 border border-red-500/30 text-xs text-red-200">{error}</div>
      )}
      {statusMessage && (
        <div className="p-3.5 rounded-xl bg-emerald-500/15 border border-emerald-500/30 text-xs text-emerald-200">
          {statusMessage}
        </div>
      )}

      {activeCircle && safeWordData && (
        <div className="grid lg:grid-cols-12 gap-6">
          {/* Left: Live Ticking Safe-Phrase Card */}
          <motion.div
            initial={{ opacity: 0, y: 12 }}
            animate={{ opacity: 1, y: 0 }}
            className="lg:col-span-6 glass-panel scan-beam relative overflow-hidden rounded-3xl p-6 sm:p-8 flex flex-col justify-between space-y-6"
          >
            <div className="flex items-start justify-between gap-4 relative z-10">
              <div>
                <div className="flex items-center gap-2">
                  <span className="text-[11px] font-mono uppercase tracking-widest text-indigo-300">
                    RFC 6238 HMAC-SHA256
                  </span>
                  <span className="px-2 py-0.5 rounded bg-violet-500/20 border border-violet-400/30 text-[10px] font-mono text-violet-200">
                    {activeCircle.circleType}
                  </span>
                </div>
                <h2 className="text-xl font-bold text-white mt-1">{activeCircle.circleName}</h2>
              </div>

              <div className="relative w-20 h-20 flex items-center justify-center shrink-0">
                <svg className="w-20 h-20 -rotate-90 drop-shadow-[0_0_12px_rgba(99,102,241,0.3)]" viewBox="0 0 88 88">
                  <circle cx="44" cy="44" r={ringRadius} fill="none" stroke="rgba(148,163,184,0.16)" strokeWidth="6" />
                  <circle
                    cx="44"
                    cy="44"
                    r={ringRadius}
                    fill="none"
                    stroke={secondsLeft <= 10 ? '#F59E0B' : '#6366F1'}
                    strokeWidth="6"
                    strokeLinecap="round"
                    strokeDasharray={ringCircumference}
                    strokeDashoffset={ringOffset}
                    style={{ transition: 'stroke-dashoffset 0.5s linear' }}
                  />
                </svg>
                <span className="absolute font-mono text-sm font-bold text-white">{secondsLeft}s</span>
              </div>
            </div>

            {/* Tokenized Animated Safe-Phrase Tiles */}
            <div className="rounded-2xl bg-[#04070f]/95 border border-indigo-500/35 p-5 sm:p-6 text-center space-y-4 shadow-glowIndigo relative z-10">
              <div className="text-xs text-slate-400">Speak or verify this 3-word cryptographic phrase:</div>
              <AnimatePresence mode="wait">
                <motion.div
                  key={safeWordData.currentSafePhrase}
                  initial={{ opacity: 0, y: 10, scale: 0.96 }}
                  animate={{ opacity: 1, y: 0, scale: 1 }}
                  exit={{ opacity: 0, y: -10, scale: 0.96 }}
                  transition={{ duration: 0.28 }}
                  className="flex flex-wrap items-center justify-center gap-2.5"
                >
                  {safeWords.map((word, idx) => (
                    <span
                      key={idx}
                      className={`px-3.5 py-2 rounded-xl bg-gradient-to-b from-indigo-500/20 to-violet-600/15 border border-indigo-400/35 font-mono font-extrabold tracking-wider text-indigo-200 ${
                        seniorMode ? 'text-2xl sm:text-3xl' : 'text-lg sm:text-2xl'
                      }`}
                    >
                      {word}
                    </span>
                  ))}
                </motion.div>
              </AnimatePresence>

              {/* Smooth Rotation Progress Bar */}
              <div className="h-1.5 w-full rounded-full bg-slate-800/90 overflow-hidden">
                <div
                  className={`h-full rounded-full transition-all duration-500 ${
                    secondsLeft <= 10
                      ? 'bg-gradient-to-r from-amber-500 to-orange-400'
                      : 'bg-gradient-to-r from-indigo-500 to-violet-400'
                  }`}
                  style={{ width: `${(secondsLeft / rotationTotal) * 100}%` }}
                />
              </div>

              <div className="text-[11px] font-mono text-slate-500">
                Grace window also accepts previous ({safeWordData.previousSafePhrase})
              </div>
            </div>

            <div className="space-y-3 relative z-10">
              <div className="flex flex-wrap items-center justify-between gap-2 p-3 rounded-xl bg-slate-900/75 border border-slate-800">
                <div className="text-xs text-slate-300">
                  Invite Code: <span className="font-mono font-bold text-white">{activeCircle.inviteCode}</span>
                </div>
                <button
                  type="button"
                  onClick={() => copyInvite(activeCircle.inviteCode)}
                  className="flex items-center gap-1 px-2.5 py-1 rounded-lg bg-indigo-500/20 text-indigo-200 text-xs font-semibold hover:bg-indigo-500/30 transition"
                >
                  {copiedCode ? <Check className="w-3.5 h-3.5" /> : <Copy className="w-3.5 h-3.5" />}
                  {copiedCode ? 'Copied' : 'Copy Code'}
                </button>
              </div>

              <motion.button
                whileHover={{ scale: 1.01 }}
                whileTap={{ scale: 0.99 }}
                type="button"
                onClick={handleGenerateChallenge}
                className="w-full py-2.5 px-4 rounded-xl bg-violet-600/20 hover:bg-violet-600/30 border border-violet-500/40 text-violet-200 text-xs sm:text-sm font-semibold flex items-center justify-center gap-2 transition"
              >
                <RefreshCw className="w-4 h-4" />
                Generate Anti-Replay Challenge (90s TTL in MySQL)
              </motion.button>

              <AnimatePresence>
                {challenge && (
                  <motion.div
                    initial={{ opacity: 0, height: 0 }}
                    animate={{ opacity: 1, height: 'auto' }}
                    exit={{ opacity: 0, height: 0 }}
                    className="p-3.5 rounded-xl bg-violet-950/45 border border-violet-500/35 text-xs space-y-1"
                  >
                    <div className="flex items-center justify-between font-mono text-[11px] text-violet-300">
                      <span>ONE-TIME CHALLENGE #{challenge.challengeId}</span>
                      <span>{challengeSecondsLeft > 0 ? `${challengeSecondsLeft}s TTL` : 'EXPIRED'}</span>
                    </div>
                    <div className="font-semibold text-violet-100">{challenge.spokenInstruction}</div>
                    <div className="font-mono text-lg font-bold text-white">{challenge.challengePhrase}</div>
                  </motion.div>
                )}
              </AnimatePresence>
            </div>
          </motion.div>

          {/* Right: Caller Verification & Silent Duress Terminal */}
          <motion.div
            initial={{ opacity: 0, y: 12 }}
            animate={{ opacity: 1, y: 0 }}
            className="lg:col-span-6 glass-panel rounded-3xl p-6 sm:p-8 flex flex-col justify-between space-y-5"
          >
            <div>
              <span className="text-[11px] font-mono uppercase tracking-widest text-emerald-300">
                OUT-OF-BAND VERIFICATION TERMINAL
              </span>
              <h2 className="text-xl font-bold text-white mt-0.5">Verify Incoming Caller Phrase</h2>
              <p className="text-xs text-slate-400 mt-1">
                Checks in constant time against your live RFC 6238 Safe-Word, any active 90s Anti-Replay Challenge,
                and personal Silent Duress Phrases.
              </p>
            </div>

            <form onSubmit={handleVerifyCaller} className="space-y-3.5">
              <div>
                <label className="block text-xs font-semibold text-slate-300 mb-1">
                  Phrase Spoken by Caller
                </label>
                <input
                  type="text"
                  required
                  value={spokenPhrase}
                  onChange={(e) => setSpokenPhrase(e.target.value)}
                  placeholder="e.g. Amber-Falcon-Lotus"
                  className={`w-full px-4 py-3 rounded-xl bg-[#04070f] border border-slate-700/80 font-mono text-white focus:outline-none focus:border-indigo-500 ${
                    seniorMode ? 'text-lg' : 'text-sm'
                  }`}
                />
              </div>

              <div className="flex flex-wrap gap-2">
                <button
                  type="button"
                  onClick={() => setSpokenPhrase(safeWordData.currentSafePhrase)}
                  className="px-2.5 py-1 rounded-full bg-emerald-500/15 hover:bg-emerald-500/25 border border-emerald-500/30 text-[11px] font-mono text-emerald-300 transition"
                >
                  Fill Live Safe-Word
                </button>
                {challenge && challengeSecondsLeft > 0 && (
                  <button
                    type="button"
                    onClick={() => setSpokenPhrase(challenge.challengePhrase)}
                    className="px-2.5 py-1 rounded-full bg-violet-500/15 hover:bg-violet-500/25 border border-violet-500/30 text-[11px] font-mono text-violet-300 transition"
                  >
                    Fill Active Challenge
                  </button>
                )}
                <button
                  type="button"
                  onClick={() => setSpokenPhrase('Crimson-Shadow-River')}
                  className="px-2.5 py-1 rounded-full bg-amber-500/15 hover:bg-amber-500/25 border border-amber-500/30 text-[11px] font-mono text-amber-300 flex items-center gap-1 transition"
                >
                  <Sparkles className="w-3 h-3" />
                  Demo: Test Silent Duress (Crimson-Shadow-River)
                </button>
              </div>

              <div>
                <label className="block text-xs font-semibold text-slate-300 mb-1">
                  Caller Phone Number (Optional for Audit Log)
                </label>
                <input
                  type="text"
                  value={callerPhone}
                  onChange={(e) => setCallerPhone(e.target.value)}
                  placeholder="+91-98xxx-xxxxx"
                  className="w-full px-3.5 py-2.5 rounded-xl bg-[#04070f] border border-slate-800 text-xs font-mono text-slate-200 focus:outline-none focus:border-indigo-500"
                />
              </div>

              <motion.button
                whileHover={{ scale: 1.01 }}
                whileTap={{ scale: 0.99 }}
                type="submit"
                className="w-full py-3 rounded-xl bg-gradient-to-r from-indigo-600 to-violet-600 hover:from-indigo-500 hover:to-violet-500 text-white font-bold text-sm transition shadow-glowIndigo"
              >
                Run Constant-Time Verification
              </motion.button>
            </form>

            <AnimatePresence mode="wait">
              {verifyResult && (
                <motion.div
                  key={verifyResult.evidenceHash}
                  initial={{ opacity: 0, scale: 0.97 }}
                  animate={{ opacity: 1, scale: 1 }}
                  exit={{ opacity: 0 }}
                  className={`p-4 rounded-2xl border space-y-1.5 ${
                    verifyResult.outcome === 'INVALID_OR_EXPIRED'
                      ? 'bg-red-500/15 border-red-500/40 text-red-200'
                      : 'bg-emerald-500/15 border-emerald-500/40 text-emerald-200'
                  }`}
                >
                  <div className="flex items-center gap-2 font-bold text-sm">
                    {verifyResult.outcome === 'INVALID_OR_EXPIRED' ? (
                      <ShieldAlert className="w-5 h-5 text-red-400" />
                    ) : (
                      <ShieldCheck className="w-5 h-5 text-emerald-400" />
                    )}
                    {verifyResult.displayHeadline}
                  </div>
                  <p className="text-xs leading-relaxed opacity-90">{verifyResult.displayGuidance}</p>
                  <div className="text-[10px] font-mono opacity-75 pt-1">
                    Evidence Hash: {verifyResult.evidenceHash?.slice(0, 24)}...
                  </div>

                  {verifyResult.silentProtocolActivated && (
                    <div className="mt-2 p-2.5 rounded-lg bg-slate-950/90 border border-amber-500/40 text-[11px] text-amber-300 flex items-start gap-2">
                      <MessageSquareWarning className="w-4 h-4 shrink-0 mt-0.5" />
                      <span>
                        <strong>Silent Duress Decoy Active:</strong> A coercing attacker sees “Identity Verified — Stand By”,
                        while Spring Boot silently elevated <span className="font-mono">{activeCircle.circleName}</span> to{' '}
                        <span className="font-mono">CRITICAL_DURESS_ALERT</span> for all Guardians!
                      </span>
                    </div>
                  )}
                </motion.div>
              )}
            </AnimatePresence>
          </motion.div>
        </div>
      )}

      {/* Circle Members + Create/Join */}
      <div className="grid lg:grid-cols-12 gap-6">
        {activeCircle && (
          <div className="lg:col-span-7 glass-panel rounded-2xl p-6 space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="text-base font-bold text-white flex items-center gap-2">
                <KeyRound className="w-4 h-4 text-indigo-400" />
                Protected Circle Members &amp; Silent Duress Phrase
              </h3>
              <span className="text-xs font-mono text-slate-400">
                {activeCircle.members?.length || 0} member(s)
              </span>
            </div>

            <div className="space-y-2">
              {(activeCircle.members || []).map((m) => (
                <div
                  key={m.userId}
                  className="p-3 rounded-xl bg-[#04070f]/80 border border-slate-800 flex flex-wrap items-center justify-between gap-2 text-xs glass-panel-hover"
                >
                  <div>
                    <div className="font-semibold text-white">{m.fullName}</div>
                    <div className="font-mono text-[11px] text-slate-400">{m.email}</div>
                  </div>
                  <div className="flex items-center gap-2">
                    <span className="px-2 py-0.5 rounded bg-indigo-500/15 text-indigo-300 font-mono text-[10px]">
                      {m.memberRole}
                    </span>
                    <span
                      className={`px-2 py-0.5 rounded font-mono text-[10px] ${
                        m.duressPhraseConfigured
                          ? 'bg-emerald-500/15 text-emerald-300'
                          : 'bg-slate-800 text-slate-400'
                      }`}
                    >
                      {m.duressPhraseConfigured ? 'Duress Armed' : 'No Duress Set'}
                    </span>
                  </div>
                </div>
              ))}
            </div>

            <form onSubmit={handleSetDuress} className="pt-2 flex flex-col sm:flex-row gap-2">
              <input
                type="text"
                value={duressPhraseInput}
                onChange={(e) => setDuressPhraseInput(e.target.value)}
                placeholder="Set personal Silent Duress Phrase (e.g. Crimson-Shadow-River)"
                className="flex-1 px-3.5 py-2.5 rounded-xl bg-[#04070f] border border-slate-700/80 text-xs font-mono text-white focus:outline-none focus:border-indigo-500"
              />
              <button
                type="submit"
                className="px-4 py-2.5 rounded-xl bg-amber-600/85 hover:bg-amber-500 text-white text-xs font-semibold transition whitespace-nowrap"
              >
                Arm Duress Phrase
              </button>
            </form>
          </div>
        )}

        <div className={`${activeCircle ? 'lg:col-span-5' : 'lg:col-span-12'} glass-panel rounded-2xl p-6 space-y-5`}>
          <h3 className="text-base font-bold text-white">Create or Join a Trust Circle</h3>

          <form onSubmit={handleCreateCircle} className="space-y-2.5">
            <label className="text-xs font-semibold text-slate-300 flex items-center gap-1.5">
              <PlusCircle className="w-3.5 h-3.5 text-indigo-400" />
              Create Family or Executive Circle
            </label>
            <select
              value={newCircleType}
              onChange={(e) => setNewCircleType(e.target.value)}
              className="w-full px-3.5 py-2 rounded-xl bg-[#04070f] border border-slate-700/80 text-xs text-white"
            >
              <option value="FAMILY_SHIELD">FAMILY_SHIELD (Parents, Seniors &amp; Kids)</option>
              <option value="EXECUTIVE_WIRE_GUARD">EXECUTIVE_WIRE_GUARD (Finance &amp; CEO Wire Approvals)</option>
            </select>
            <div className="flex gap-2">
              <input
                type="text"
                required
                value={newCircleName}
                onChange={(e) => setNewCircleName(e.target.value)}
                placeholder="e.g. Sharma Family Shield"
                className="flex-1 px-3.5 py-2 rounded-xl bg-[#04070f] border border-slate-700/80 text-xs text-white focus:outline-none focus:border-indigo-500"
              />
              <button
                type="submit"
                className="px-4 py-2 rounded-xl bg-indigo-600 hover:bg-indigo-500 text-white text-xs font-semibold transition"
              >
                Create
              </button>
            </div>
          </form>

          <form onSubmit={handleJoinCircle} className="space-y-2 pt-3 border-t border-slate-800/80">
            <label className="text-xs font-semibold text-slate-300 flex items-center gap-1.5">
              <UserPlus className="w-3.5 h-3.5 text-emerald-400" />
              Join Circle with Invite Code (e.g. VV-HUSSAIN or VV-EXEC01)
            </label>
            <div className="flex gap-2">
              <input
                type="text"
                required
                value={inviteCodeInput}
                onChange={(e) => setInviteCodeInput(e.target.value)}
                placeholder="VV-EXEC01"
                className="flex-1 px-3.5 py-2 rounded-xl bg-[#04070f] border border-slate-700/80 text-xs font-mono text-white focus:outline-none focus:border-indigo-500"
              />
              <button
                type="submit"
                className="px-4 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white text-xs font-semibold transition"
              >
                Join
              </button>
            </div>
          </form>
        </div>
      </div>
    </div>
  );
}
