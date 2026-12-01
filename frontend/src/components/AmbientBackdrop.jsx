import React from 'react';
import { motion } from 'framer-motion';

export default function AmbientBackdrop() {
  return (
    <div className="fixed inset-0 -z-10 overflow-hidden pointer-events-none select-none">
      {/* Subtle Cyber Acoustic Grid */}
      <div className="absolute inset-0 cyber-grid-bg" />

      {/* Animated Atmospheric Aurora Orbs */}
      <motion.div
        animate={{
          x: [0, 35, -20, 0],
          y: [0, -25, 20, 0],
          scale: [1, 1.08, 0.96, 1],
        }}
        transition={{ duration: 18, repeat: Infinity, ease: 'easeInOut' }}
        className="absolute -top-40 -left-32 w-[520px] h-[520px] rounded-full bg-indigo-600/15 blur-[130px]"
      />
      <motion.div
        animate={{
          x: [0, -40, 25, 0],
          y: [0, 30, -20, 0],
          scale: [1, 0.94, 1.07, 1],
        }}
        transition={{ duration: 22, repeat: Infinity, ease: 'easeInOut' }}
        className="absolute top-1/4 -right-40 w-[480px] h-[480px] rounded-full bg-violet-600/12 blur-[130px]"
      />
      <motion.div
        animate={{
          x: [0, 25, -25, 0],
          y: [0, -20, 15, 0],
        }}
        transition={{ duration: 26, repeat: Infinity, ease: 'easeInOut' }}
        className="absolute -bottom-48 left-1/3 w-[560px] h-[560px] rounded-full bg-emerald-500/8 blur-[140px]"
      />
    </div>
  );
}
