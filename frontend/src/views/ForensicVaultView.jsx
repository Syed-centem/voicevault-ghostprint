import React, { useState, useEffect, useCallback } from 'react';
import {
  History,
  Siren,
  Lock,
  Activity,
  Download,
  FileCheck2,
} from 'lucide-react';
import apiClient, { API_BASE, extractErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';

export default function ForensicVaultView() {
  const { user, setAuthModalOpen, seniorMode } = useAuth();

  const [scanHistory, setScanHistory] = useState([]);
  const [circles, setCircles] = useState([]);
  const [circleAlerts, setCircleAlerts] = useState([]);
  const [expandedScanId, setExpandedScanId] = useState(null);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const loadVaultData = useCallback(async () => {
    if (!user) return;
    setError('');
    try {
      const [histRes, circRes] = await Promise.all([
        apiClient.get('/forensics/history'),
        apiClient.get('/circles'),
      ]);
      setScanHistory(histRes.data || []);
      setCircles(circRes.data || []);

      if (circRes.data && circRes.data.length > 0) {
        const alertsList = await Promise.all(
          circRes.data.map((c) =>
            apiClient
              .get(`/circles/${c.id}/alerts`)
              .then((r) => r.data.map((a) => ({ ...a, circleName: c.circleName })))
              .catch(() => [])
          )
        );
        setCircleAlerts(alertsList.flat());
      }
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to load Forensic Vault'));
    }
  }, [user]);

  useEffect(() => {
    loadVaultData();
  }, [loadVaultData]);

  if (!user) {
    return (
      <div className="max-w-3xl mx-auto px-4 py-16 text-center">
        <div className="glass-panel rounded-3xl p-8 space-y-4">
          <div className="w-14 h-14 rounded-2xl bg-indigo-500/20 border border-indigo-400/30 flex items-center justify-center mx-auto text-indigo-400">
            <Lock className="w-7 h-7" />
          </div>
          <h2 className="text-2xl font-bold text-white">Forensic Scan Vault &amp; Guardian Alert Command Center</h2>
          <p className="text-sm text-slate-400 max-w-lg mx-auto">
            Sign in to download court/bank-ready OpenPDF Forensic Verification Certificates for past scans and
            manage active Trust Circle Silent Duress alerts.
          </p>
          <button
            onClick={() => setAuthModalOpen(true)}
            className="px-6 py-3 rounded-xl bg-indigo-600 hover:bg-indigo-500 text-white font-semibold text-sm transition shadow-glowIndigo"
          >
            Sign In / Launch Demo Account
          </button>
        </div>
      </div>
    );
  }

  const handleResolveAlert = async (circleId) => {
    setError('');
    setMessage('');
    try {
      await apiClient.post(`/circles/${circleId}/resolve-alert`, {
        resolutionNote: 'Guardian verified safety via callback.',
      });
      setMessage('Critical Duress Alert resolved and Trust Circle restored to NORMAL.');
      loadVaultData();
    } catch (err) {
      setError(extractErrorMessage(err));
    }
  };

  const downloadPdf = (scanId) => {
    window.open(`${API_BASE}/forensics/scans/${scanId}/evidence-pdf`, '_blank');
  };

  return (
    <div className={`max-w-7xl mx-auto px-4 sm:px-6 py-8 space-y-8 ${seniorMode ? 'senior-mode' : ''}`}>
      <div>
        <h1 className="text-2xl sm:text-3xl font-extrabold text-white flex items-center gap-2.5">
          <FileCheck2 className="w-7 h-7 text-indigo-400" />
          Forensic Scan Vault &amp; Guardian Alert Command Center
        </h1>
        <p className="text-xs sm:text-sm text-slate-400 mt-1">
          Download Cryptographic PDF Evidence Certificates for cybercrime / bank chargeback disputes &amp; resolve Guardian alerts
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

      {/* Guardian Alert Command Center */}
      <section className="glass-panel rounded-2xl p-6 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="text-lg font-bold text-white flex items-center gap-2">
            <Siren className="w-5 h-5 text-red-400" />
            Trust Circle Guardian Alert Feed
          </h2>
          <div className="flex flex-wrap gap-2">
            {circles
              .filter((c) => c.alertStatus === 'CRITICAL_DURESS_ALERT')
              .map((c) => (
                <button
                  key={c.id}
                  onClick={() => handleResolveAlert(c.id)}
                  className="px-4 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white text-xs font-bold transition"
                >
                  Resolve Duress Alert ({c.circleName})
                </button>
              ))}
          </div>
        </div>

        {circleAlerts.length === 0 ? (
          <div className="p-4 rounded-xl bg-[#060911] border border-slate-800 text-xs text-slate-400">
            All Trust Circles are currently normal. Silent Duress alerts appear here immediately with forensic evidence hashes.
          </div>
        ) : (
          <div className="space-y-2.5">
            {circleAlerts.map((alert) => (
              <div
                key={alert.id}
                className={`p-4 rounded-xl border text-xs space-y-1 ${
                  alert.status === 'ACTIVE_ALERT'
                    ? 'bg-red-500/15 border-red-500/40 text-red-200'
                    : 'bg-[#060911] border-slate-800 text-slate-300'
                }`}
              >
                <div className="flex flex-wrap items-center justify-between gap-2 font-mono">
                  <span className="font-bold">
                    [{alert.circleName}] {alert.incidentType}
                  </span>
                  <span
                    className={`px-2 py-0.5 rounded text-[10px] font-bold ${
                      alert.status === 'ACTIVE_ALERT'
                        ? 'bg-red-600 text-white'
                        : 'bg-emerald-500/20 text-emerald-300'
                    }`}
                  >
                    {alert.status}
                  </span>
                </div>
                <div>{alert.scamScriptSummary}</div>
                <div className="text-[11px] font-mono text-slate-400">
                  Caller: {alert.callerPhoneNumber} · {new Date(alert.createdAt).toLocaleString()}
                </div>
              </div>
            ))}
          </div>
        )}
      </section>

      {/* Forensic Scan History with 1-Click PDF Dossier */}
      <section className="glass-panel rounded-2xl p-6 space-y-4">
        <h2 className="text-lg font-bold text-white flex items-center gap-2">
          <History className="w-5 h-5 text-indigo-400" />
          Archived Forensic Scans ({scanHistory.length})
        </h2>

        {scanHistory.length === 0 ? (
          <div className="p-4 rounded-xl bg-[#060911] border border-slate-800 text-xs text-slate-400">
            No scans archived under your account yet. Run a scan in the Acoustic Lab!
          </div>
        ) : (
          <div className="space-y-3">
            {scanHistory.map((scan) => {
              const isExpanded = expandedScanId === scan.id;
              return (
                <div key={scan.id} className="p-4 rounded-xl bg-[#04070f] border border-slate-800 space-y-3 glass-panel-hover">
                  <div className="flex flex-wrap items-center justify-between gap-3">
                    <div>
                      <div className="text-sm font-bold text-white">{scan.fileName}</div>
                      <div className="text-[11px] font-mono text-slate-400">
                        SHA-256: {scan.fileSha256Hash.slice(0, 20)}... · {scan.channelMode} · {scan.generatorSignature}
                      </div>
                    </div>
                    <div className="flex flex-wrap items-center gap-2.5">
                      <span
                        className={`px-2.5 py-1 rounded-full text-[11px] font-mono font-bold ${
                          scan.verdict === 'HIGH_PROBABILITY_AI_CLONE'
                            ? 'bg-red-500/20 text-red-300'
                            : scan.verdict === 'INCONCLUSIVE_STEP_UP_VERIFY'
                            ? 'bg-amber-500/20 text-amber-300'
                            : 'bg-emerald-500/20 text-emerald-300'
                        }`}
                      >
                        {scan.aiProbabilityScore.toFixed(1)}% · {scan.verdict}
                      </span>

                      <button
                        type="button"
                        onClick={() => downloadPdf(scan.id)}
                        className="px-3 py-1.5 rounded-lg bg-indigo-600/25 hover:bg-indigo-600/40 border border-indigo-400/40 text-indigo-200 text-xs font-semibold flex items-center gap-1.5 transition"
                      >
                        <Download className="w-3.5 h-3.5" />
                        Evidence PDF
                      </button>

                      <button
                        type="button"
                        onClick={() => setExpandedScanId(isExpanded ? null : scan.id)}
                        className="text-xs text-slate-300 hover:text-white font-semibold flex items-center gap-1"
                      >
                        <Activity className="w-3.5 h-3.5" />
                        {isExpanded ? 'Hide DSP' : 'Inspect DSP'}
                      </button>
                    </div>
                  </div>

                  {isExpanded && scan.metrics && (
                    <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-2 pt-2 border-t border-slate-800/80 text-xs font-mono">
                      <div className="p-2 rounded bg-slate-900">
                        Jitter/Shimmer: <span className="text-white">{scan.metrics.jitterShimmerScore}</span>
                      </div>
                      <div className="p-2 rounded bg-slate-900">
                        8–10kHz Atten: <span className="text-white">{scan.metrics.highFreqAttenuationScore}</span>
                      </div>
                      <div className="p-2 rounded bg-slate-900">
                        Silence Floor: <span className="text-white">{scan.metrics.silenceFloorScore}</span>
                      </div>
                      <div className="p-2 rounded bg-slate-900">
                        Replay Loop: <span className="text-white">{scan.metrics.replayArtifactScore}</span>
                      </div>
                      <div className="p-2 rounded bg-slate-900">
                        Mel Entropy: <span className="text-white">{scan.metrics.melEntropyScore}</span>
                      </div>
                      <div className="p-2 rounded bg-slate-900">
                        ZCR Flux: <span className="text-white">{scan.metrics.zcrContinuityScore}</span>
                      </div>
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        )}
      </section>
    </div>
  );
}
