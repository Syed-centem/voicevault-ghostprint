package com.voicevault.ghostprint.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.voicevault.ghostprint.dto.ForensicDtos.AnomalySegment;
import com.voicevault.ghostprint.entity.AudioForensicScan;
import com.voicevault.ghostprint.exception.ResourceNotFoundException;
import com.voicevault.ghostprint.repository.AudioForensicScanRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;

/**
 * Generates court & bank-dispute-ready Cryptographic Forensic Verification Certificates (.pdf)
 * using OpenPDF for victims of AI voice-cloning and vishing scams.
 */
@Service
@RequiredArgsConstructor
public class ForensicDossierService {

    private static final DateTimeFormatter UTC_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC'").withZone(ZoneId.of("UTC"));
    private static final DateTimeFormatter IST_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'IST'").withZone(ZoneId.of("Asia/Kolkata"));

    private final AudioForensicScanRepository scanRepository;
    private final ObjectMapper objectMapper;

    public byte[] generateEvidencePdf(Long scanId) {
        AudioForensicScan scan = scanRepository.findById(scanId)
                .orElseThrow(() -> new ResourceNotFoundException("Forensic scan not found: " + scanId));

        List<AnomalySegment> anomalies = parseAnomalies(scan.getAnomalyTimelineJson());
        String certificateId = "VV-GP-" + String.format("%06d", scan.getId());
        Instant scanTime = scan.getCreatedAt() != null ? scan.getCreatedAt() : Instant.now();
        String chainedSeal = computeChainedSeal(certificateId, scan, scanTime);

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            Font titleFont = new Font(Font.HELVETICA, 18, Font.BOLD, new Color(30, 41, 59));
            Font subtitleFont = new Font(Font.HELVETICA, 10, Font.BOLD, new Color(79, 70, 229));
            Font sectionFont = new Font(Font.HELVETICA, 11, Font.BOLD, new Color(15, 23, 42));
            Font bodyFont = new Font(Font.HELVETICA, 9.5f, Font.NORMAL, new Color(51, 65, 85));
            Font monoFont = new Font(Font.COURIER, 8.5f, Font.NORMAL, new Color(30, 41, 59));
            Font boldBody = new Font(Font.HELVETICA, 9.5f, Font.BOLD, new Color(15, 23, 42));

            // Header Banner
            Paragraph brand = new Paragraph("VOICEVAULT / GHOSTPRINT — ACOUSTIC FORENSIC DOSSIER", subtitleFont);
            doc.add(brand);
            Paragraph title = new Paragraph("Cryptographic Voice-Clone Verification Certificate", titleFont);
            title.setSpacingAfter(4f);
            doc.add(title);

            Paragraph metaLine = new Paragraph(
                    "Certificate ID: " + certificateId +
                    "   |   Scan Timestamp: " + UTC_FMT.format(scanTime) +
                    " (" + IST_FMT.format(scanTime) + ")",
                    bodyFont
            );
            metaLine.setSpacingAfter(12f);
            doc.add(metaLine);

            // Summary Verdict Box
            Color verdictColor = switch (scan.getVerdict()) {
                case HIGH_PROBABILITY_AI_CLONE -> new Color(185, 28, 28);
                case INCONCLUSIVE_STEP_UP_VERIFY -> new Color(180, 83, 9);
                case LIKELY_AUTHENTIC_HUMAN -> new Color(4, 120, 87);
            };
            PdfPTable verdictTable = new PdfPTable(2);
            verdictTable.setWidthPercentage(100);
            verdictTable.setWidths(new float[]{2.2f, 1.2f});
            verdictTable.setSpacingAfter(12f);

            PdfPCell vLeft = new PdfPCell();
            vLeft.setPadding(10f);
            vLeft.setBackgroundColor(new Color(248, 250, 252));
            vLeft.setBorderColor(verdictColor);
            vLeft.setBorderWidth(1.5f);
            vLeft.addElement(new Paragraph("VERDICT: " + scan.getVerdict().name(),
                    new Font(Font.HELVETICA, 11, Font.BOLD, verdictColor)));
            vLeft.addElement(new Paragraph("Generator Signature: " + scan.getGeneratorSignature().name(), bodyFont));
            vLeft.addElement(new Paragraph("Channel Calibration: " + scan.getChannelMode().name()
                    + " (" + scan.getSampleRate() + " Hz, " + String.format("%.2fs", scan.getDurationMs() / 1000.0) + ")", bodyFont));
            verdictTable.addCell(vLeft);

            PdfPCell vRight = new PdfPCell();
            vRight.setPadding(10f);
            vRight.setBackgroundColor(new Color(248, 250, 252));
            vRight.setBorderColor(verdictColor);
            vRight.setBorderWidth(1.5f);
            Paragraph scoreP = new Paragraph(String.format("%.1f%%", scan.getAiProbabilityScore()),
                    new Font(Font.HELVETICA, 22, Font.BOLD, verdictColor));
            scoreP.setAlignment(Element.ALIGN_CENTER);
            vRight.addElement(scoreP);
            Paragraph labelP = new Paragraph("AI Clone Probability", bodyFont);
            labelP.setAlignment(Element.ALIGN_CENTER);
            vRight.addElement(labelP);
            verdictTable.addCell(vRight);
            doc.add(verdictTable);

            // Evidence Integrity Metadata
            Paragraph sec1 = new Paragraph("1. Evidence File & Cryptographic Fingerprints", sectionFont);
            sec1.setSpacingAfter(5f);
            doc.add(sec1);

            PdfPTable infoTable = new PdfPTable(2);
            infoTable.setWidthPercentage(100);
            infoTable.setWidths(new float[]{1.4f, 3.6f});
            infoTable.setSpacingAfter(12f);
            addKvRow(infoTable, "Analyzed File Name", scan.getFileName(), boldBody, monoFont);
            addKvRow(infoTable, "Audio SHA-256 Hash", scan.getFileSha256Hash(), boldBody, monoFont);
            addKvRow(infoTable, "Call-Context Metadata",
                    scan.getCallerContextSummary() != null ? scan.getCallerContextSummary() : "Standard Acoustic Scan",
                    boldBody, bodyFont);
            addKvRow(infoTable, "Chained Certificate Seal", chainedSeal, boldBody, monoFont);
            doc.add(infoTable);

            // 8-Layer Acoustic Metric Breakdown
            Paragraph sec2 = new Paragraph("2. Multi-Layer Java DSP Acoustic & Replay Metrics", sectionFont);
            sec2.setSpacingAfter(5f);
            doc.add(sec2);

            PdfPTable metricsTable = new PdfPTable(3);
            metricsTable.setWidthPercentage(100);
            metricsTable.setWidths(new float[]{2.4f, 1.0f, 2.6f});
            metricsTable.setSpacingAfter(12f);
            addHeaderCell(metricsTable, "Forensic Dimension");
            addHeaderCell(metricsTable, "Spoof Risk");
            addHeaderCell(metricsTable, "Technical Interpretation");

            addMetricRow(metricsTable, "Pitch-Jitter & Amp Shimmer",
                    String.format("%.1f / 100", scan.getJitterShimmerScore()),
                    "Cycle-to-cycle glottal F0 stability & amplitude envelope", bodyFont);
            addMetricRow(metricsTable, "High-Freq Attenuation (8-10+ kHz)",
                    String.format("%.1f / 100", scan.getHighFreqAttenuationScore()),
                    "Upper vocal-tract harmonic roll-off (" + scan.getChannelMode().name() + ")", bodyFont);
            addMetricRow(metricsTable, "Silence-Floor & Micro-Breath",
                    String.format("%.1f / 100", scan.getSilenceFloorScore()),
                    "Zero-variance digital silence vs organic inhalation breaths", bodyFont);
            addMetricRow(metricsTable, "Acoustic Replay Reverberation",
                    String.format("%.1f / 100", scan.getReplayArtifactScore()),
                    "Speaker-to-mic room comb-filtering & echo loop detection", bodyFont);
            addMetricRow(metricsTable, "Mel-Band Energy Entropy",
                    String.format("%.1f / 100", scan.getMelEntropyScore()),
                    "16-band Mel spectral Shannon entropy distribution", bodyFont);
            addMetricRow(metricsTable, "ZCR & Formant Continuity",
                    String.format("%.1f / 100", scan.getZcrContinuityScore()),
                    "Articulatory phoneme boundary & spectral-flux continuity", bodyFont);
            addMetricRow(metricsTable, "Behavioral Context Multiplier",
                    String.format("%.2fx", scan.getContextRiskMultiplier()),
                    "Caller ID & high-urgency vishing/extortion keyword risk", bodyFont);
            doc.add(metricsTable);

            // Flagged Anomaly Timeline
            Paragraph sec3 = new Paragraph("3. Timestamped Spectral Anomaly Timeline", sectionFont);
            sec3.setSpacingAfter(5f);
            doc.add(sec3);

            if (anomalies.isEmpty()) {
                Paragraph none = new Paragraph(
                        "No discrete synthetic silence gaps, comb-filtering loops, or splice spikes flagged.", bodyFont);
                none.setSpacingAfter(12f);
                doc.add(none);
            } else {
                PdfPTable anomTable = new PdfPTable(4);
                anomTable.setWidthPercentage(100);
                anomTable.setWidths(new float[]{1.1f, 1.8f, 0.8f, 2.3f});
                anomTable.setSpacingAfter(12f);
                addHeaderCell(anomTable, "Window (s)");
                addHeaderCell(anomTable, "Artifact Type");
                addHeaderCell(anomTable, "Conf.");
                addHeaderCell(anomTable, "Explanation");
                for (AnomalySegment seg : anomalies) {
                    addCell(anomTable, String.format("%.2fs - %.2fs", seg.getStartSec(), seg.getEndSec()), monoFont);
                    addCell(anomTable, seg.getArtifactType(), boldBody);
                    addCell(anomTable, String.format("%.0f%%", seg.getConfidence()), monoFont);
                    addCell(anomTable, seg.getExplanation(), bodyFont);
                }
                doc.add(anomTable);
            }

            // Advisory Footer
            Paragraph footer = new Paragraph(
                    "Advisory for Law Enforcement & Bank Fraud Desks: This report provides deterministic DSP acoustic telemetry " +
                    "and cryptographic SHA-256 audio provenance generated by VoiceVault / GhostPrint. Victims of financial vishing " +
                    "in India may reference this dossier when reporting to Helpline 1930 / cybercrime.gov.in or requesting an urgent bank dispute hold.",
                    new Font(Font.HELVETICA, 8.5f, Font.ITALIC, new Color(100, 116, 139))
            );
            doc.add(footer);

            doc.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate OpenPDF forensic certificate", e);
        }
    }

    private void addHeaderCell(PdfPTable table, String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text, new Font(Font.HELVETICA, 9, Font.BOLD, Color.WHITE)));
        cell.setBackgroundColor(new Color(30, 41, 59));
        cell.setPadding(6f);
        table.addCell(cell);
    }

    private void addKvRow(PdfPTable table, String key, String val, Font kFont, Font vFont) {
        PdfPCell c1 = new PdfPCell(new Phrase(key, kFont));
        c1.setBackgroundColor(new Color(241, 245, 249));
        c1.setPadding(6f);
        PdfPCell c2 = new PdfPCell(new Phrase(val, vFont));
        c2.setPadding(6f);
        table.addCell(c1);
        table.addCell(c2);
    }

    private void addMetricRow(PdfPTable table, String name, String score, String desc, Font font) {
        addCell(table, name, new Font(Font.HELVETICA, 9, Font.BOLD, new Color(15, 23, 42)));
        addCell(table, score, new Font(Font.COURIER, 9, Font.BOLD, new Color(79, 70, 229)));
        addCell(table, desc, font);
    }

    private void addCell(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text != null ? text : "", font));
        cell.setPadding(5.5f);
        table.addCell(cell);
    }

    private List<AnomalySegment> parseAnomalies(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private String computeChainedSeal(String certId, AudioForensicScan scan, Instant time) {
        try {
            String raw = certId + "|" + scan.getFileSha256Hash() + "|" + scan.getAiProbabilityScore() + "|" + time.toString();
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return scan.getFileSha256Hash();
        }
    }
}
