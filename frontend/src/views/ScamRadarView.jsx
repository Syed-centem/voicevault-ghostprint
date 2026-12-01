import React, { useState, useEffect, useCallback } from 'react';
import { motion } from 'framer-motion';
import {
  Radio,
  Search,
  ThumbsUp,
  Plus,
  PhoneOff,
  CreditCard,
  AlertOctagon,
  X,
  ShieldAlert,
} from 'lucide-react';
import apiClient, { extractErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';

export default function ScamRadarView() {
  const { user, setAuthModalOpen, seniorMode } = useAuth();
  const [incidents, setIncidents] = useState([]);
  const [query, setQuery] = useState('');
  const [typeFilter, setTypeFilter] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [reportOpen, setReportOpen] = useState(false);
  const [incidentType, setIncidentType] = useState('AI_VOICE_EXTORTION');
  const [callerPhoneNumber, setCallerPhoneNumber] = useState('');
  const [extortedUpiId, setExtortedUpiId] = useState('');
  const [scamScriptSummary, setScamScriptSummary] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const fetchRadar = useCallback(async (searchTerm = '') => {
    setLoading(true);
    setError('');
    try {
      const res = await apiClient.get('/scam-radar/public', {
        params: searchTerm ? { query: searchTerm } : {},
      });
      setIncidents(res.data);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to fetch Scam Radar feed'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchRadar('');
  }, [fetchRadar]);

  const handleSearch = (e) => {
    e.preventDefault();
    fetchRadar(query);
  };

  const handleConfirm = async (id) => {
    if (!user) {
      setAuthModalOpen(true);
      return;
    }
    try {
      const res = await apiClient.post(`/scam-radar/${id}/confirm`);
      setIncidents((prev) => prev.map((item) => (item.id === id ? res.data : item)));
    } catch (err) {
      setError(extractErrorMessage(err));
    }
  };

  const handleReportSubmit = async (e) => {
    e.preventDefault();
    if (!user) {
      setAuthModalOpen(true);
      return;
    }
    setSubmitting(true);
    setError('');
    try {
      await apiClient.post('/scam-radar/report', {
        incidentType,
        callerPhoneNumber,
        extortedUpiId,
        scamScriptSummary,
      });
      setReportOpen(false);
      setCallerPhoneNumber('');
      setExtortedUpiId('');
      setScamScriptSummary('');
      await fetchRadar(query);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to submit report'));
    } finally {
      setSubmitting(false);
    }
  };

  const filtered = incidents.filter((inc) =>
    typeFilter === 'ALL' ? true : inc.incidentType === typeFilter
  );

  return (
    <div className={`max-w-7xl mx-auto px-4 sm:px-6 py-8 space-y-6 ${seniorMode ? 'senior-mode' : ''}`}>
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl sm:text-3xl font-extrabold text-white flex items-center gap-2.5">
            <Radio className="w-7 h-7 text-red-400" />
            Global AI-Voice Scam &amp; Extortion Call Radar
          </h1>
          <p className="text-xs sm:text-sm text-slate-400 mt-1">
            Crowd-verified AI voice-clone caller IDs, fake “Digital Arrest” scripts, executive wire scams &amp; extortion UPI handles
          </p>
        </div>

        <button
          onClick={() => (user ? setReportOpen(true) : setAuthModalOpen(true))}
          className="flex items-center gap-2 px-4 py-2.5 rounded-xl bg-red-600 hover:bg-red-500 text-white text-xs sm:text-sm font-bold transition shadow-glowCrimson"
        >
          <Plus className="w-4 h-4" />
          Report Scam Call
        </button>
      </div>

      <div className="glass-panel rounded-2xl p-4 flex flex-col lg:flex-row gap-3 items-stretch lg:items-center justify-between">
        <form onSubmit={handleSearch} className="flex-1 flex gap-2">
          <div className="relative flex-1">
            <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
            <input
              type="text"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Search phone number, UPI ID (e.g. @okaxis, @ybl), or scam script..."
              className="w-full pl-10 pr-4 py-2.5 rounded-xl bg-[#060911] border border-slate-700/80 text-xs sm:text-sm text-white focus:outline-none focus:border-indigo-500"
            />
          </div>
          <button
            type="submit"
            className="px-4 py-2.5 rounded-xl bg-indigo-600 hover:bg-indigo-500 text-white text-xs font-semibold transition"
          >
            Search
          </button>
        </form>

        <div className="flex flex-wrap gap-1.5">
          {['ALL', 'AI_VOICE_EXTORTION', 'FAKE_AUTHORITY_CALL', 'EXECUTIVE_IMPERSONATION', 'PRE_RECORDED_REPLAY'].map((t) => (
            <button
              key={t}
              onClick={() => setTypeFilter(t)}
              className={`px-3 py-1.5 rounded-lg text-[11px] font-mono font-semibold border transition ${
                typeFilter === t
                  ? 'bg-indigo-500/20 border-indigo-400/40 text-indigo-200'
                  : 'bg-[#060911] border-slate-800 text-slate-400 hover:text-white'
              }`}
            >
              {t.replaceAll('_', ' ')}
            </button>
          ))}
        </div>
      </div>

      {error && (
        <div className="p-3.5 rounded-xl bg-red-500/15 border border-red-500/30 text-xs text-red-200">{error}</div>
      )}

      {loading ? (
        <div className="glass-panel rounded-2xl p-10 text-center text-sm text-slate-400">
          Loading crowd-verified threat intelligence...
        </div>
      ) : filtered.length === 0 ? (
        <div className="glass-panel rounded-2xl p-10 text-center text-sm text-slate-400">
          No matching scam reports found.
        </div>
      ) : (
        <div className="grid md:grid-cols-2 gap-5">
          {filtered.map((inc, idx) => (
            <motion.div
              key={inc.id}
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: idx * 0.04 }}
              className="glass-panel glass-panel-hover rounded-2xl p-5 flex flex-col justify-between space-y-4"
            >
              <div className="space-y-3">
                <div className="flex items-center justify-between gap-2">
                  <span className="px-2.5 py-1 rounded-full bg-red-500/15 border border-red-500/30 text-[11px] font-mono font-bold text-red-300">
                    {inc.incidentType}
                  </span>
                  <div className="flex items-center gap-2">
                    <span
                      className={`px-2 py-0.5 rounded text-[10px] font-mono font-semibold ${
                        inc.status === 'VERIFIED_SCAM'
                          ? 'bg-red-500/20 text-red-200'
                          : inc.status === 'RESOLVED'
                          ? 'bg-emerald-500/20 text-emerald-300'
                          : 'bg-amber-500/20 text-amber-300'
                      }`}
                    >
                      {inc.status}
                    </span>
                    <span className="font-mono text-xs font-bold text-amber-300">
                      Threat {inc.threatScore}/100
                    </span>
                  </div>
                </div>

                {/* Threat Score Progress Meter */}
                <div className="h-1 w-full rounded-full bg-slate-800/90 overflow-hidden">
                  <div
                    className={`h-full rounded-full ${
                      inc.threatScore >= 80 ? 'bg-red-500' : 'bg-amber-500'
                    }`}
                    style={{ width: `${Math.min(100, inc.threatScore)}%` }}
                  />
                </div>

                <div className="grid sm:grid-cols-2 gap-2 text-xs font-mono">
                  <div className="p-2.5 rounded-xl bg-[#060911] border border-slate-800 flex items-center gap-2 text-slate-200">
                    <PhoneOff className="w-3.5 h-3.5 text-red-400 shrink-0" />
                    <span className="truncate">{inc.callerPhoneNumber || 'Spoofed / Hidden'}</span>
                  </div>
                  <div className="p-2.5 rounded-xl bg-[#060911] border border-slate-800 flex items-center gap-2 text-slate-200">
                    <CreditCard className="w-3.5 h-3.5 text-amber-400 shrink-0" />
                    <span className="truncate">{inc.extortedUpiId || 'No UPI Logged'}</span>
                  </div>
                </div>

                <p className="text-xs sm:text-sm text-slate-300 leading-relaxed">{inc.scamScriptSummary}</p>
              </div>

              <div className="pt-3 border-t border-slate-800/80 flex items-center justify-between text-xs">
                <span className="text-slate-400 font-mono text-[11px]">
                  Reported by {inc.reporterAlias}
                </span>
                <button
                  onClick={() => handleConfirm(inc.id)}
                  className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-indigo-500/15 hover:bg-indigo-500/25 border border-indigo-400/30 text-indigo-200 font-semibold transition"
                >
                  <ThumbsUp className="w-3.5 h-3.5" />
                  Confirm Sighting ({inc.confirmationCount})
                </button>
              </div>
            </motion.div>
          ))}
        </div>
      )}

      {reportOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 backdrop-blur-sm p-4">
          <div className="glass-panel w-full max-w-lg rounded-2xl p-6 relative space-y-4">
            <button
              onClick={() => setReportOpen(false)}
              className="absolute right-4 top-4 text-slate-400 hover:text-white"
            >
              <X className="w-5 h-5" />
            </button>

            <div className="flex items-center gap-2.5">
              <div className="w-9 h-9 rounded-xl bg-red-500/20 border border-red-400/30 flex items-center justify-center text-red-400">
                <ShieldAlert className="w-5 h-5" />
              </div>
              <div>
                <h2 className="text-lg font-bold text-white">Report AI-Voice Scam Attempt</h2>
                <p className="text-xs text-slate-400">
                  Duplicate numbers or UPI handles automatically aggregate community threat scores
                </p>
              </div>
            </div>

            <form onSubmit={handleReportSubmit} className="space-y-3">
              <div>
                <label className="block text-xs font-semibold text-slate-300 mb-1">Scam Category</label>
                <select
                  value={incidentType}
                  onChange={(e) => setIncidentType(e.target.value)}
                  className="w-full px-3.5 py-2.5 rounded-xl bg-[#060911] border border-slate-700 text-xs text-white focus:outline-none focus:border-indigo-500"
                >
                  <option value="AI_VOICE_EXTORTION">AI Voice Extortion (Family Emergency / Kidnap)</option>
                  <option value="FAKE_AUTHORITY_CALL">Fake Authority / Police / Digital Arrest</option>
                  <option value="EXECUTIVE_IMPERSONATION">Executive Impersonation / CEO Wire Fraud</option>
                  <option value="PRE_RECORDED_REPLAY">Pre-Recorded Soundboard Replay</option>
                </select>
              </div>

              <div className="grid sm:grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-semibold text-slate-300 mb-1">Caller Phone Number</label>
                  <input
                    type="text"
                    value={callerPhoneNumber}
                    onChange={(e) => setCallerPhoneNumber(e.target.value)}
                    placeholder="+91-98xxx-xxxxx"
                    className="w-full px-3.5 py-2.5 rounded-xl bg-[#060911] border border-slate-700 text-xs font-mono text-white"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-300 mb-1">Extortion UPI / Payment ID</label>
                  <input
                    type="text"
                    value={extortedUpiId}
                    onChange={(e) => setExtortedUpiId(e.target.value)}
                    placeholder="scammer@okaxis"
                    className="w-full px-3.5 py-2.5 rounded-xl bg-[#060911] border border-slate-700 text-xs font-mono text-white"
                  />
                </div>
              </div>

              <div>
                <label className="block text-xs font-semibold text-slate-300 mb-1">
                  Scam Script &amp; Tactical Summary
                </label>
                <textarea
                  required
                  minLength={10}
                  rows={3}
                  value={scamScriptSummary}
                  onChange={(e) => setScamScriptSummary(e.target.value)}
                  placeholder="Describe the voice clone pretext, urgency demands, or red flags..."
                  className="w-full px-3.5 py-2.5 rounded-xl bg-[#060911] border border-slate-700 text-xs text-white"
                />
              </div>

              <button
                type="submit"
                disabled={submitting}
                className="w-full py-2.5 rounded-xl bg-red-600 hover:bg-red-500 text-white font-bold text-sm flex items-center justify-center gap-2 transition"
              >
                <AlertOctagon className="w-4 h-4" />
                {submitting ? 'Publishing Alert...' : 'Submit to Scam Radar'}
              </button>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
