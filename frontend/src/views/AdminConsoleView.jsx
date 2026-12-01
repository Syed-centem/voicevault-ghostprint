import React, { useState, useEffect, useCallback } from 'react';
import {
  BarChart,
  Bar,
  XAxis,
  YAxis,
  Tooltip,
  ResponsiveContainer,
  PieChart,
  Pie,
  Cell,
} from 'recharts';
import { BarChart3, ShieldAlert, CheckCircle2, Lock } from 'lucide-react';
import apiClient, { extractErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';

const PIE_COLORS = ['#EF4444', '#F59E0B', '#10B981', '#6366F1'];

export default function AdminConsoleView() {
  const { user, setAuthModalOpen } = useAuth();
  const [analytics, setAnalytics] = useState(null);
  const [incidents, setIncidents] = useState([]);
  const [error, setError] = useState('');

  const loadAdminData = useCallback(async () => {
    if (!user || user.role !== 'SYSTEM_ADMIN') return;
    setError('');
    try {
      const [anaRes, incRes] = await Promise.all([
        apiClient.get('/admin/analytics'),
        apiClient.get('/admin/incidents'),
      ]);
      setAnalytics(anaRes.data);
      setIncidents(incRes.data);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to load admin telemetry'));
    }
  }, [user]);

  useEffect(() => {
    loadAdminData();
  }, [loadAdminData]);

  if (!user || user.role !== 'SYSTEM_ADMIN') {
    return (
      <div className="max-w-3xl mx-auto px-4 py-16 text-center">
        <div className="glass-panel rounded-3xl p-8 space-y-4">
          <div className="w-14 h-14 rounded-2xl bg-violet-500/20 border border-violet-400/30 flex items-center justify-center mx-auto text-violet-400">
            <Lock className="w-7 h-7" />
          </div>
          <h2 className="text-2xl font-bold text-white">Threat Intelligence Console (SYSTEM_ADMIN)</h2>
          <p className="text-sm text-slate-400">
            Sign in with the Threat Admin demo account (<span className="font-mono text-violet-300">admin@voicevault.ai</span>)
            to view platform-wide Recharts threat analytics and moderate scam reports.
          </p>
          <button
            onClick={() => setAuthModalOpen(true)}
            className="px-6 py-3 rounded-xl bg-violet-600 hover:bg-violet-500 text-white font-semibold text-sm transition"
          >
            Sign In as Threat Admin
          </button>
        </div>
      </div>
    );
  }

  const handleStatusChange = async (id, status) => {
    try {
      const res = await apiClient.patch(`/admin/incidents/${id}`, { status });
      setIncidents((prev) => prev.map((inc) => (inc.id === id ? res.data : inc)));
      loadAdminData();
    } catch (err) {
      setError(extractErrorMessage(err));
    }
  };

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 py-8 space-y-8">
      <div>
        <h1 className="text-2xl sm:text-3xl font-extrabold text-white flex items-center gap-2.5">
          <BarChart3 className="w-7 h-7 text-violet-400" />
          Admin Threat Intelligence Console
        </h1>
        <p className="text-xs sm:text-sm text-slate-400 mt-1">
          Real-time vishing campaign telemetry, acoustic clone detection distribution &amp; moderation queue
        </p>
      </div>

      {error && (
        <div className="p-3.5 rounded-xl bg-red-500/15 border border-red-500/30 text-xs text-red-200">{error}</div>
      )}

      {analytics && (
        <>
          {/* KPI Row */}
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
            {[
              { label: 'Total DSP Scans', value: analytics.totalScans, color: 'text-indigo-400' },
              { label: 'High-Risk AI Clones', value: analytics.highRiskCloneScans, color: 'text-red-400' },
              { label: 'Total Scam Reports', value: analytics.totalScamReports, color: 'text-amber-400' },
              { label: 'Active Duress Alerts', value: analytics.activeDuressAlerts, color: 'text-rose-400' },
            ].map((kpi, i) => (
              <div key={i} className="glass-panel glass-panel-hover rounded-2xl p-5">
                <div className="text-xs text-slate-400">{kpi.label}</div>
                <div className={`text-3xl font-extrabold font-mono mt-1 ${kpi.color}`}>{kpi.value}</div>
              </div>
            ))}
          </div>

          {/* Charts Row */}
          <div className="grid lg:grid-cols-2 gap-6">
            <div className="glass-panel rounded-2xl p-6 space-y-4">
              <h2 className="text-base font-bold text-white">Scam &amp; Duress Incidents by Category</h2>
              <div className="h-64">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={analytics.incidentByType}>
                    <XAxis dataKey="category" tick={{ fill: '#94a3b8', fontSize: 10 }} />
                    <YAxis tick={{ fill: '#94a3b8', fontSize: 11 }} allowDecimals={false} />
                    <Tooltip
                      contentStyle={{
                        backgroundColor: '#0D1322',
                        borderColor: 'rgba(99,102,241,0.3)',
                        borderRadius: '12px',
                        fontSize: '12px',
                      }}
                    />
                    <Bar dataKey="count" fill="#6366F1" radius={[6, 6, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </div>

            <div className="glass-panel rounded-2xl p-6 space-y-4">
              <h2 className="text-base font-bold text-white">Acoustic Scan Verdicts Distribution</h2>
              <div className="h-64">
                <ResponsiveContainer width="100%" height="100%">
                  <PieChart>
                    <Pie
                      data={analytics.scansByVerdict}
                      dataKey="count"
                      nameKey="category"
                      cx="50%"
                      cy="50%"
                      outerRadius={88}
                      label={({ category, count }) => `${category.split('_')[0]}: ${count}`}
                    >
                      {analytics.scansByVerdict.map((_, index) => (
                        <Cell key={index} fill={PIE_COLORS[index % PIE_COLORS.length]} />
                      ))}
                    </Pie>
                    <Tooltip
                      contentStyle={{
                        backgroundColor: '#0D1322',
                        borderColor: 'rgba(99,102,241,0.3)',
                        borderRadius: '12px',
                        fontSize: '12px',
                      }}
                    />
                  </PieChart>
                </ResponsiveContainer>
              </div>
            </div>
          </div>
        </>
      )}

      {/* Moderation Queue */}
      <div className="glass-panel rounded-2xl p-6 space-y-4">
        <h2 className="text-lg font-bold text-white flex items-center gap-2">
          <ShieldAlert className="w-5 h-5 text-amber-400" />
          Incident Moderation Queue ({incidents.length})
        </h2>

        <div className="space-y-3">
          {incidents.map((inc) => (
            <div
              key={inc.id}
              className="p-4 rounded-xl bg-[#060911] border border-slate-800 flex flex-col md:flex-row md:items-center justify-between gap-4 text-xs"
            >
              <div className="space-y-1">
                <div className="flex flex-wrap items-center gap-2 font-mono">
                  <span className="text-indigo-300 font-bold">#{inc.id}</span>
                  <span className="px-2 py-0.5 rounded bg-red-500/15 text-red-300">{inc.incidentType}</span>
                  <span className="text-slate-400">{inc.callerPhoneNumber}</span>
                  <span className="text-amber-300">{inc.extortedUpiId}</span>
                </div>
                <p className="text-slate-300">{inc.scamScriptSummary}</p>
              </div>

              <div className="flex items-center gap-2 shrink-0">
                <span className="px-2.5 py-1 rounded-lg bg-slate-900 border border-slate-700 font-mono text-[11px]">
                  {inc.status}
                </span>
                <button
                  onClick={() => handleStatusChange(inc.id, 'VERIFIED_SCAM')}
                  className="px-3 py-1.5 rounded-lg bg-red-600/25 hover:bg-red-600/40 text-red-200 font-semibold transition"
                >
                  Verify Scam
                </button>
                <button
                  onClick={() => handleStatusChange(inc.id, 'RESOLVED')}
                  className="px-3 py-1.5 rounded-lg bg-emerald-600/25 hover:bg-emerald-600/40 text-emerald-200 font-semibold flex items-center gap-1 transition"
                >
                  <CheckCircle2 className="w-3.5 h-3.5" />
                  Resolve
                </button>
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
