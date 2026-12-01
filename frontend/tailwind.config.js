/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  theme: {
    extend: {
      colors: {
        obsidian: '#060911',
        panel: '#0D1322',
        indigoWave: '#6366F1',
        violetWave: '#8B5CF6',
        safeEmerald: '#10B981',
        cautionAmber: '#F59E0B',
        alertCrimson: '#EF4444',
      },
      fontFamily: {
        sans: ['"Plus Jakarta Sans"', 'Inter', 'system-ui', 'sans-serif'],
        mono: ['"JetBrains Mono"', 'ui-monospace', 'monospace'],
      },
      boxShadow: {
        glass: '0 8px 32px rgba(0, 0, 0, 0.45)',
        glowIndigo: '0 0 28px rgba(99, 102, 241, 0.25)',
        glowCrimson: '0 0 28px rgba(239, 68, 68, 0.28)',
        glowEmerald: '0 0 28px rgba(16, 185, 129, 0.22)',
      },
    },
  },
  plugins: [],
}
