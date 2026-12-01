import React, { useState } from 'react';
import { BrowserRouter, Routes, Route, Navigate, useLocation } from 'react-router-dom';
import { AnimatePresence, motion, MotionConfig } from 'framer-motion';
import { AuthProvider } from './context/AuthContext';
import AmbientBackdrop from './components/AmbientBackdrop';
import Navbar from './components/Navbar';
import AuthModal from './components/AuthModal';
import EmergencyPanicModal from './components/EmergencyPanicModal';
import AcousticLabView from './views/AcousticLabView';
import TrustCircleView from './views/TrustCircleView';
import ScamRadarView from './views/ScamRadarView';
import ExposureGuardView from './views/ExposureGuardView';
import ForensicVaultView from './views/ForensicVaultView';
import AdminConsoleView from './views/AdminConsoleView';

function AnimatedRoutes() {
  const location = useLocation();
  return (
    <AnimatePresence mode="wait">
      <motion.div
        key={location.pathname}
        initial={{ opacity: 0, y: 10 }}
        animate={{ opacity: 1, y: 0 }}
        exit={{ opacity: 0, y: -8 }}
        transition={{ duration: 0.22, ease: 'easeOut' }}
      >
        <Routes location={location}>
          <Route path="/" element={<AcousticLabView />} />
          <Route path="/trust-circle" element={<TrustCircleView />} />
          <Route path="/scam-radar" element={<ScamRadarView />} />
          <Route path="/exposure-guard" element={<ExposureGuardView />} />
          <Route path="/forensic-vault" element={<ForensicVaultView />} />
          <Route path="/exposure-vault" element={<Navigate to="/forensic-vault" replace />} />
          <Route path="/admin" element={<AdminConsoleView />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </motion.div>
    </AnimatePresence>
  );
}

export default function App() {
  const [panicOpen, setPanicOpen] = useState(false);

  return (
    <MotionConfig reducedMotion="user">
      <AuthProvider>
        <BrowserRouter>
          <div className="min-h-screen flex flex-col relative">
            <AmbientBackdrop />
            <Navbar onOpenPanic={() => setPanicOpen(true)} />
            <main className="flex-1">
              <AnimatedRoutes />
            </main>
            <footer className="border-t border-indigo-500/15 bg-[#04070f]/70 backdrop-blur-md py-5 px-4 text-center text-xs text-slate-400 flex flex-wrap items-center justify-center gap-x-4 gap-y-1">
              <span className="inline-flex items-center gap-1.5 font-mono text-[11px] text-emerald-400">
                <span className="w-1.5 h-1.5 rounded-full bg-emerald-400 animate-pulse" />
                DSP ENGINE ONLINE · 8-LAYER
              </span>
              <span>·</span>
              <span>VoiceVault / GhostPrint · Acoustic Anti-Spoofing, RFC 6238 Safe-Word, Silent Duress &amp; OpenPDF Dossier</span>
            </footer>
            <AuthModal />
            <EmergencyPanicModal open={panicOpen} onClose={() => setPanicOpen(false)} />
          </div>
        </BrowserRouter>
      </AuthProvider>
    </MotionConfig>
  );
}
