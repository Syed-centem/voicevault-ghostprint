# VoiceVault / GhostPrint

**Real-Time AI Voice-Clone & Deepfake Call Trap, Live Speakerphone Acoustic Detector, Cryptographic Rolling Family & Executive Safe-Word Shield, Silent Duress Protocol, and Legal Forensic Evidence PDF Generator**

Built with **Java 17 + Spring Boot 3.3.5 + MySQL 8.x + OpenPDF** and **React 18 + Vite + Tailwind CSS + Framer Motion + Recharts**.

---

## Screenshots

### 1. Live AI Voice-Clone Acoustic Lab & GhostPrint Radar
*8-metric Java DSP forensics, interactive crimson-highlighted spectral waveform X-Ray, radial AI Clone Probability Gauge, 6-axis Acoustic Spoof Polygon, and 1-click OpenPDF Certificate download.*
![VoiceVault Acoustic Lab](docs/screenshots/01-acoustic-lab-ai-clone.png)

### 2. Family & Executive Rolling Safe-Word Shield + Silent Duress Trap
*Out-of-band RFC 6238 HMAC-SHA256 60-second rotating Safe-Phrase, 90-second MySQL-persisted Anti-Replay Challenges, and Silent Duress decoy mode (`CRITICAL_DURESS_ALERT`).*
![Safe-Word Shield & Silent Duress](docs/screenshots/02-safeword-silent-duress.png)

### 3. Global AI-Voice Scam & Extortion Call Radar
*Crowd-verified database of reported AI voice-clone phone numbers, fake "Digital Arrest" scripts, executive wire impersonations, and extortion UPI handles.*
![Global Scam Radar](docs/screenshots/03-scam-radar.png)

### 4. Admin Threat Intelligence Console (`SYSTEM_ADMIN`)
*Real-time Recharts analytics (`BarChart` & `PieChart`) and incident moderation queue.*
![Admin Threat Console](docs/screenshots/04-admin-threat-console.png)

---

## Core Capabilities

- **8-Metric Physiological, Spectral & Replay-Attack DSP Engine (`AudioForensicEngine.java`):**
  - Automatic `WIDEBAND_STUDIO` vs. `TELEPHONY_8KHZ` calibration to prevent PSTN false positives.
  - Evaluates **Pitch Jitter**, **Amplitude Shimmer**, **High-Frequency Attenuation (8–10+ kHz)**, **Silence-Floor & Micro-Breath**, **Speaker-to-Mic Replay Reverberation (Comb-Filtering)**, **16-Band Mel Entropy**, **Formant/ZCR Continuity**, and **Call-Context Risk Multiplier**.
  - Low-latency live call chunk ingestion (`POST /api/forensics/analyze-chunk`) + built-in WAV synthesizer (`GET /api/forensics/sample-audio/{type}`).
- **Out-of-Band RFC 6238 Rolling Safe-Word & Silent Duress (`SafeWordEngine.java`):**
  - AES-256-GCM encrypted circle secrets, `HmacSHA256` 3-word phonetic passphrases, 90-second single-use Anti-Replay Challenges (`dynamic_challenges`), and constant-time verification (`MessageDigest.isEqual`).
  - Silent Duress phrase returns a calm decoy confirmation (*"Identity Verified — Stand By"*) while silently flipping the Trust Circle into `CRITICAL_DURESS_ALERT`.
- **Official Cryptographic Forensic Evidence PDF (`ForensicDossierService.java`):**
  - Generates downloadable court/bank-ready `.pdf` verification certificates (`GET /api/forensics/scans/{scanId}/evidence-pdf`) via OpenPDF.
- **VoiceVault Exposure Guard & Calibration Lab:**
  - Privacy-safe 5-second voice calibration (stores only non-reversible spectral stats & SHA-256 hash—zero raw audio) + social-media vulnerability audit.
- **Global Accessibility & Emergency Panic Wizard:**
  - **"Suspicious Call Right Now!"** 30-second Emergency Triage Modal & **"Senior Mode"** toggle.

---

## Tech Stack

- **Backend:** Java 17+, Spring Boot 3.3.5, Spring Security (JWT Access + Refresh Tokens), Spring Data JPA / Hibernate, MySQL 8.x, OpenPDF (`1.3.43`), Lombok
- **Frontend:** React 18, Vite, Tailwind CSS, Framer Motion, Recharts, Lucide React, Axios

---

## Local Quick Start (Windows)

1. Ensure **MySQL 8.x** is running on `localhost:3306` (auto-creates `voicevault_ghostprint_db`).
2. Set your MySQL password via `DB_PASSWORD` environment variable or `backend/src/main/resources/application-local.properties`.
3. Double-click `start-voicevault.bat` (or run `mvn spring-boot:run` in `/backend` and `npm run dev` in `/frontend`).
4. Open `http://localhost:5173`.

## Pre-Seeded Demo Accounts
- **Family Guardian Demo (`GUARDIAN_ADMIN`):** `demo@voicevault.ai` / `Demo@123` (Circles: `VV-HUSSAIN`, `VV-EXEC01`, Silent Duress: `Crimson-Shadow-River`)
- **Threat Admin (`SYSTEM_ADMIN`):** `admin@voicevault.ai` / `Admin@123`
