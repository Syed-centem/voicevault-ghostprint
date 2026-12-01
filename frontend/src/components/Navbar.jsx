import React from 'react';
import { NavLink, useLocation } from 'react-router-dom';
import { motion } from 'framer-motion';
import {
  AudioWaveform,
  ShieldAlert,
  Radio,
  LockKeyhole,
  BarChart3,
  HeartHandshake,
  LogOut,
  LogIn,
  Eye,
  AlertOctagon,
  FileCheck2,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';

export default function Navbar({ onOpenPanic }) {
  const { user, logout, seniorMode, setSeniorMode, setAuthModalOpen } = useAuth();
  const location = useLocation();

  const navItems = [
    { to: '/', label: 'Acoustic Lab', icon: AudioWaveform },
    { to: '/trust-circle', label: 'Safe-Word Shield', icon: LockKeyhole },
    { to: '/scam-radar', label: 'Scam Radar', icon: Radio },
    { to: '/exposure-guard', label: 'Exposure Guard', icon: ShieldAlert },
    { to: '/forensic-vault', label: 'Forensic Vault', icon: FileCheck2 },
  ];

  if (user?.role === 'SYSTEM_ADMIN') {
    navItems.push({ to: '/admin', label: 'Threat Console', icon: BarChart3 });
  }

  return (
    <header className="sticky top-0 z-40 border-b border-indigo-500/20 bg-[#04070f]/80 backdrop-blur-2xl">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 h-16 flex items-center justify-between gap-2">
        {/* Brand */}
        <NavLink to="/" className="flex items-center gap-2.5 shrink-0 group">
          <div className="w-9 h-9 rounded-xl bg-gradient-to-br from-indigo-500 via-violet-500 to-fuchsia-600 flex items-center justify-center shadow-glowIndigo group-hover:scale-105 transition-transform">
            <AudioWaveform className="w-5 h-5 text-white" />
          </div>
          <div className="leading-tight">
            <div className="font-extrabold text-sm sm:text-base tracking-tight text-white flex items-center gap-1.5">
              VoiceVault <span className="text-indigo-400">/ GhostPrint</span>
              <span className="hidden sm:inline-flex w-2 h-2 rounded-full bg-emerald-400 shadow-[0_0_8px_#10b981]" />
            </div>
            <div className="text-[10px] font-mono uppercase tracking-widest text-slate-400 hidden xl:block">
              8-Layer Anti-Spoofing &amp; Safe-Word Defense
            </div>
          </div>
        </NavLink>

        {/* Desktop Nav Links with Sliding Active Pill */}
        <nav className="hidden xl:flex items-center gap-1 p-1 rounded-2xl bg-[#090f1f]/90 border border-slate-800/80">
          {navItems.map(({ to, label, icon: Icon }) => {
            const active = location.pathname === to;
            return (
              <NavLink
                key={to}
                to={to}
                className={`relative flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold transition-colors ${
                  active ? 'text-white' : 'text-slate-400 hover:text-slate-100'
                }`}
              >
                {active && (
                  <motion.span
                    layoutId="activeNavPill"
                    transition={{ type: 'spring', stiffness: 420, damping: 32 }}
                    className="absolute inset-0 rounded-xl bg-gradient-to-r from-indigo-600/35 to-violet-600/35 border border-indigo-400/40 shadow-glowIndigo -z-0"
                  />
                )}
                <Icon className={`w-3.5 h-3.5 relative z-10 ${active ? 'text-indigo-300' : ''}`} />
                <span className="relative z-10">{label}</span>
              </NavLink>
            );
          })}
        </nav>

        {/* Right Controls */}
        <div className="flex items-center gap-2">
          <motion.button
            whileHover={{ scale: 1.03 }}
            whileTap={{ scale: 0.97 }}
            type="button"
            onClick={onOpenPanic}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-gradient-to-r from-red-600 to-rose-600 hover:from-red-500 hover:to-rose-500 text-white text-xs font-bold shadow-[0_0_20px_rgba(239,68,68,0.4)] transition"
          >
            <AlertOctagon className="w-3.5 h-3.5 animate-pulse" />
            <span className="hidden sm:inline">Suspicious Call Right Now!</span>
            <span className="sm:hidden">Panic Help</span>
          </motion.button>

          <button
            type="button"
            onClick={() => setSeniorMode(!seniorMode)}
            title="Enlarges Safe-Word cards, verification terminal & emergency rules for parents and grandparents"
            className={`flex items-center gap-1.5 px-2.5 py-1.5 rounded-full text-xs font-semibold border transition ${
              seniorMode
                ? 'bg-emerald-500/20 border-emerald-400/50 text-emerald-300 shadow-glowEmerald'
                : 'bg-slate-900/80 border-slate-700/80 text-slate-300 hover:border-indigo-400/40'
            }`}
          >
            {seniorMode ? <HeartHandshake className="w-3.5 h-3.5" /> : <Eye className="w-3.5 h-3.5" />}
            <span className="hidden md:inline">Senior</span>
            <span className="font-mono text-[10px]">{seniorMode ? 'ON' : 'OFF'}</span>
          </button>

          {user ? (
            <div className="flex items-center gap-2 pl-1">
              <div className="hidden lg:block text-right leading-tight">
                <div className="text-xs font-semibold text-white">{user.fullName}</div>
                <div className="text-[10px] font-mono text-indigo-300">{user.role}</div>
              </div>
              <button
                onClick={logout}
                className="p-2 rounded-xl bg-slate-900/90 border border-slate-700/80 text-slate-300 hover:text-red-300 hover:border-red-500/40 transition"
                title="Sign Out"
              >
                <LogOut className="w-4 h-4" />
              </button>
            </div>
          ) : (
            <button
              onClick={() => setAuthModalOpen(true)}
              className="flex items-center gap-1.5 px-3.5 py-1.5 rounded-xl bg-gradient-to-r from-indigo-600 to-violet-600 hover:from-indigo-500 hover:to-violet-500 text-white text-xs font-semibold transition shadow-glowIndigo"
            >
              <LogIn className="w-3.5 h-3.5" />
              <span className="hidden sm:inline">Sign In</span>
            </button>
          )}
        </div>
      </div>

      {/* Tablet/Mobile Navigation Bar */}
      <div className="xl:hidden flex items-center gap-1 overflow-x-auto px-3 pb-2.5">
        {navItems.map(({ to, label, icon: Icon }) => (
          <NavLink
            key={to}
            to={to}
            className={({ isActive }) =>
              `flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold whitespace-nowrap transition ${
                isActive
                  ? 'bg-indigo-500/25 text-indigo-200 border border-indigo-400/40'
                  : 'text-slate-400 hover:text-white bg-slate-900/50'
              }`
            }
          >
            <Icon className="w-3.5 h-3.5" />
            {label}
          </NavLink>
        ))}
      </div>
    </header>
  );
}
