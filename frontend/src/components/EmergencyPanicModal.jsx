import React, { useState } from 'react';
import { motion, AnimatePresence } from 'framer-motion';
import { useNavigate } from 'react-router-dom';
import {
  X,
  AlertOctagon,
  PhoneOff,
  ShieldCheck,
  AudioWaveform,
  LockKeyhole,
  ArrowRight,
  PhoneCall,
} from 'lucide-react';

export default function EmergencyPanicModal({ open, onClose }) {
  const [step, setStep] = useState(1);
  const navigate = useNavigate();

  if (!open) return null;

  const goTo = (path) => {
    onClose();
    setStep(1);
    navigate(path);
  };

  return (
    <AnimatePresence>
      <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 backdrop-blur-md p-4">
        <motion.div
          initial={{ opacity: 0, scale: 0.94, y: 12 }}
          animate={{ opacity: 1, scale: 1, y: 0 }}
          exit={{ opacity: 0, scale: 0.95 }}
          className="glass-panel-crimson w-full max-w-xl rounded-3xl p-6 sm:p-8 relative space-y-6"
        >
          <button
            onClick={() => {
              setStep(1);
              onClose();
            }}
            className="absolute right-5 top-5 text-slate-400 hover:text-white transition"
          >
            <X className="w-5 h-5" />
          </button>

          <div className="flex items-center gap-3">
            <div className="w-12 h-12 rounded-2xl bg-red-500/20 border border-red-400/40 flex items-center justify-center text-red-400 shrink-0">
              <AlertOctagon className="w-6 h-6 animate-pulse" />
            </div>
            <div>
              <div className="text-[11px] font-mono uppercase tracking-widest text-red-300">
                30-SECOND EMERGENCY TRIAGE WIZARD
              </div>
              <h2 className="text-xl font-extrabold text-white">Suspicious Call Right Now?</h2>
            </div>
          </div>

          {/* Stepper Pills */}
          <div className="grid grid-cols-3 gap-2">
            {[
              { n: 1, title: '1. Freeze Money' },
              { n: 2, title: '2. Hang Up' },
              { n: 3, title: '3. Verify Trap' },
            ].map((s) => (
              <button
                key={s.n}
                type="button"
                onClick={() => setStep(s.n)}
                className={`py-2 px-3 rounded-xl text-xs font-bold border transition ${
                  step === s.n
                    ? 'bg-red-600/30 border-red-400 text-white'
                    : 'bg-[#060911]/70 border-slate-800 text-slate-400 hover:text-white'
                }`}
              >
                {s.title}
              </button>
            ))}
          </div>

          {/* Step Content */}
          {step === 1 && (
            <div className="p-5 rounded-2xl bg-[#060911]/90 border border-red-500/30 space-y-3">
              <div className="text-base font-bold text-red-200">
                Step 1: Breathe — Do NOT Send Money, OTPs, or Wire Transfers
              </div>
              <p className="text-sm text-slate-300 leading-relaxed">
                AI voice-clone scammers create extreme panic (*“accident”*, *“police custody”*, *“digital arrest”*,
                or *“urgent CEO wire”*) to force you to pay before thinking. A voice alone is NEVER proof of identity.
              </p>
              <button
                type="button"
                onClick={() => setStep(2)}
                className="mt-2 px-5 py-2.5 rounded-xl bg-red-600 hover:bg-red-500 text-white text-sm font-bold inline-flex items-center gap-2 transition"
              >
                Next: Break the Illusion <ArrowRight className="w-4 h-4" />
              </button>
            </div>
          )}

          {step === 2 && (
            <div className="p-5 rounded-2xl bg-[#060911]/90 border border-amber-500/30 space-y-3">
              <div className="text-base font-bold text-amber-200 flex items-center gap-2">
                <PhoneOff className="w-5 h-5 text-amber-400" />
                Step 2: Hang Up &amp; Call Back on Their Saved Number
              </div>
              <p className="text-sm text-slate-300 leading-relaxed">
                End the incoming call immediately — even if they scream *“don’t hang up!”*. Open your own Contacts app
                and dial your loved one or executive directly. Legitimate authorities never demand UPI/gift-card bail
                or keep you trapped on a video/voice call.
              </p>
              <div className="flex flex-wrap gap-2 pt-1">
                <button
                  type="button"
                  onClick={() => setStep(3)}
                  className="px-5 py-2.5 rounded-xl bg-amber-600 hover:bg-amber-500 text-white text-sm font-bold inline-flex items-center gap-2 transition"
                >
                  Next: Verify or Capture Audio <ArrowRight className="w-4 h-4" />
                </button>
              </div>
            </div>
          )}

          {step === 3 && (
            <div className="p-5 rounded-2xl bg-[#060911]/90 border border-indigo-500/35 space-y-4">
              <div className="text-base font-bold text-indigo-200 flex items-center gap-2">
                <ShieldCheck className="w-5 h-5 text-emerald-400" />
                Step 3: Demand Your Safe-Word or Run Live Speakerphone Trap
              </div>
              <p className="text-sm text-slate-300 leading-relaxed">
                Ask for your Trust Circle’s 60-second Rolling Safe-Word, or put the phone on speaker and analyze the
                caller’s live acoustics in GhostPrint.
              </p>

              <div className="grid sm:grid-cols-2 gap-3">
                <button
                  type="button"
                  onClick={() => goTo('/trust-circle')}
                  className="p-3.5 rounded-xl bg-indigo-600/25 hover:bg-indigo-600/40 border border-indigo-400/40 text-left space-y-1 transition"
                >
                  <div className="text-sm font-bold text-white flex items-center gap-1.5">
                    <LockKeyhole className="w-4 h-4 text-indigo-300" />
                    Ask Live Safe-Word
                  </div>
                  <div className="text-xs text-slate-300">Open Rolling Phrase &amp; Anti-Replay Trap</div>
                </button>

                <button
                  type="button"
                  onClick={() => goTo('/')}
                  className="p-3.5 rounded-xl bg-red-600/25 hover:bg-red-600/40 border border-red-400/40 text-left space-y-1 transition"
                >
                  <div className="text-sm font-bold text-white flex items-center gap-1.5">
                    <AudioWaveform className="w-4 h-4 text-red-300" />
                    Live Speakerphone Check
                  </div>
                  <div className="text-xs text-slate-300">Analyze real-time room &amp; vocoder artifacts</div>
                </button>
              </div>
            </div>
          )}

          <div className="pt-2 border-t border-red-500/20 flex flex-wrap items-center justify-between gap-2 text-xs text-slate-400">
            <span className="flex items-center gap-1.5 text-red-200 font-semibold">
              <PhoneCall className="w-3.5 h-3.5" />
              India Cybercrime Helpline: <span className="font-mono">1930</span> · cybercrime.gov.in
            </span>
            <span className="font-mono text-[11px]">Zero-Trust Human Protocol</span>
          </div>
        </motion.div>
      </div>
    </AnimatePresence>
  );
}
