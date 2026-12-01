import React, { useEffect, useRef } from 'react';

export default function LiveOscilloscope({ verdict = null, active = false }) {
  const canvasRef = useRef(null);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    let animId;
    let phase = 0;

    const getPalette = () => {
      if (verdict === 'HIGH_PROBABILITY_AI_CLONE') {
        return ['rgba(239, 68, 68, 0.85)', 'rgba(244, 63, 94, 0.45)', 'rgba(251, 113, 133, 0.22)'];
      }
      if (verdict === 'INCONCLUSIVE_STEP_UP_VERIFY') {
        return ['rgba(245, 158, 11, 0.85)', 'rgba(251, 191, 36, 0.45)', 'rgba(252, 211, 77, 0.2)'];
      }
      if (verdict === 'LIKELY_AUTHENTIC_HUMAN') {
        return ['rgba(16, 185, 129, 0.85)', 'rgba(52, 211, 153, 0.45)', 'rgba(110, 231, 183, 0.2)'];
      }
      return ['rgba(99, 102, 241, 0.85)', 'rgba(139, 92, 246, 0.45)', 'rgba(56, 189, 248, 0.2)'];
    };

    const render = () => {
      const dpr = window.devicePixelRatio || 1;
      const width = canvas.clientWidth;
      const height = canvas.clientHeight;
      if (canvas.width !== width * dpr || canvas.height !== height * dpr) {
        canvas.width = width * dpr;
        canvas.height = height * dpr;
      }

      ctx.save();
      ctx.scale(dpr, dpr);
      ctx.clearRect(0, 0, width, height);

      const colors = getPalette();
      const midY = height / 2;
      const speed = active ? 0.085 : 0.035;
      phase += speed;

      colors.forEach((strokeColor, layerIdx) => {
        ctx.beginPath();
        ctx.strokeStyle = strokeColor;
        ctx.lineWidth = layerIdx === 0 ? 2.2 : 1.3;

        const freq = 0.018 + layerIdx * 0.008;
        const ampBase = (height * 0.28) * (active ? 1.25 : 0.85) * (1 - layerIdx * 0.22);

        for (let x = 0; x <= width; x += 2) {
          const envelope = Math.sin((x / width) * Math.PI);
          const harmonic =
            Math.sin(x * freq + phase + layerIdx * 1.4) +
            0.45 * Math.sin(x * freq * 2.3 - phase * 1.3);
          const y = midY + harmonic * ampBase * envelope;
          if (x === 0) ctx.moveTo(x, y);
          else ctx.lineTo(x, y);
        }
        ctx.stroke();
      });

      ctx.restore();
      animId = requestAnimationFrame(render);
    };

    animId = requestAnimationFrame(render);
    return () => cancelAnimationFrame(animId);
  }, [verdict, active]);

  return (
    <canvas
      ref={canvasRef}
      className="w-full h-14 sm:h-16 rounded-xl bg-[#04070f]/70 border border-indigo-500/15"
    />
  );
}
