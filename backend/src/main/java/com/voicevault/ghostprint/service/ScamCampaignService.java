package com.voicevault.ghostprint.service;

import com.voicevault.ghostprint.dto.ScamRadarDtos.*;
import com.voicevault.ghostprint.entity.AudioForensicScan;
import com.voicevault.ghostprint.entity.DuressAndScamIncident;
import com.voicevault.ghostprint.entity.User;
import com.voicevault.ghostprint.exception.BadRequestException;
import com.voicevault.ghostprint.exception.ResourceNotFoundException;
import com.voicevault.ghostprint.repository.AudioForensicScanRepository;
import com.voicevault.ghostprint.repository.DuressAndScamIncidentRepository;
import com.voicevault.ghostprint.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class ScamCampaignService {

    private final DuressAndScamIncidentRepository incidentRepository;
    private final AudioForensicScanRepository scanRepository;
    private final UserRepository userRepository;

    public List<ScamIncidentResponse> searchPublicRadar(String query) {
        String cleanQuery = (query == null || query.isBlank()) ? null : query.trim();
        return incidentRepository.searchPublicScamRadar(cleanQuery)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ScamIncidentResponse reportScam(User user, ReportScamRequest req) {
        DuressAndScamIncident.IncidentType type;
        try {
            type = DuressAndScamIncident.IncidentType.valueOf(req.getIncidentType().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid incident type: " + req.getIncidentType());
        }

        if (type == DuressAndScamIncident.IncidentType.SILENT_DURESS) {
            throw new BadRequestException("SILENT_DURESS incidents are triggered strictly by the Safe-Word engine");
        }

        String phone = normalizeOptional(req.getCallerPhoneNumber());
        String upi = normalizeOptional(req.getExtortedUpiId());

        if (phone != null) {
            List<DuressAndScamIncident> existing = incidentRepository.findByCallerPhoneNumberAndIncidentTypeNot(
                    phone, DuressAndScamIncident.IncidentType.SILENT_DURESS);
            if (!existing.isEmpty()) {
                DuressAndScamIncident hit = existing.get(0);
                hit.setConfirmationCount(hit.getConfirmationCount() + 1);
                if (hit.getConfirmationCount() >= 3) {
                    hit.setStatus(DuressAndScamIncident.IncidentStatus.VERIFIED_SCAM);
                }
                return toResponse(incidentRepository.save(hit));
            }
        }

        if (upi != null) {
            List<DuressAndScamIncident> existing = incidentRepository.findByExtortedUpiIdAndIncidentTypeNot(
                    upi, DuressAndScamIncident.IncidentType.SILENT_DURESS);
            if (!existing.isEmpty()) {
                DuressAndScamIncident hit = existing.get(0);
                hit.setConfirmationCount(hit.getConfirmationCount() + 1);
                if (hit.getConfirmationCount() >= 3) {
                    hit.setStatus(DuressAndScamIncident.IncidentStatus.VERIFIED_SCAM);
                }
                return toResponse(incidentRepository.save(hit));
            }
        }

        DuressAndScamIncident saved = incidentRepository.save(DuressAndScamIncident.builder()
                .reportedByUserId(user.getId())
                .incidentType(type)
                .callerPhoneNumber(phone)
                .extortedUpiId(upi)
                .scamScriptSummary(req.getScamScriptSummary().trim())
                .status(DuressAndScamIncident.IncidentStatus.ACTIVE_ALERT)
                .confirmationCount(1)
                .build());

        return toResponse(saved);
    }

    @Transactional
    public ScamIncidentResponse confirmIncident(Long incidentId) {
        DuressAndScamIncident inc = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Scam incident not found"));
        if (inc.getIncidentType() == DuressAndScamIncident.IncidentType.SILENT_DURESS) {
            throw new BadRequestException("Cannot upvote private Silent Duress alerts");
        }
        inc.setConfirmationCount(inc.getConfirmationCount() + 1);
        if (inc.getConfirmationCount() >= 3 && inc.getStatus() == DuressAndScamIncident.IncidentStatus.ACTIVE_ALERT) {
            inc.setStatus(DuressAndScamIncident.IncidentStatus.VERIFIED_SCAM);
        }
        return toResponse(incidentRepository.save(inc));
    }

    public List<ScamIncidentResponse> getAllIncidentsForAdmin() {
        return incidentRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ScamIncidentResponse updateIncidentStatus(Long id, AdminUpdateIncidentRequest req) {
        DuressAndScamIncident inc = incidentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found"));
        try {
            inc.setStatus(DuressAndScamIncident.IncidentStatus.valueOf(req.getStatus().trim().toUpperCase()));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid status: " + req.getStatus());
        }
        return toResponse(incidentRepository.save(inc));
    }

    public ThreatAnalyticsResponse getThreatAnalytics() {
        List<DuressAndScamIncident> allIncidents = incidentRepository.findAll();
        long totalScans = scanRepository.count();
        long highRiskScans = scanRepository.countByVerdict(AudioForensicScan.Verdict.HIGH_PROBABILITY_AI_CLONE);
        long inconclusiveScans = scanRepository.countByVerdict(AudioForensicScan.Verdict.INCONCLUSIVE_STEP_UP_VERIFY);
        long authenticScans = scanRepository.countByVerdict(AudioForensicScan.Verdict.LIKELY_AUTHENTIC_HUMAN);

        long activeDuress = allIncidents.stream()
                .filter(i -> i.getIncidentType() == DuressAndScamIncident.IncidentType.SILENT_DURESS
                        && i.getStatus() == DuressAndScamIncident.IncidentStatus.ACTIVE_ALERT)
                .count();

        Map<String, Long> typeCounts = new LinkedHashMap<>();
        for (DuressAndScamIncident.IncidentType t : DuressAndScamIncident.IncidentType.values()) {
            typeCounts.put(t.name(), 0L);
        }
        Map<String, Integer> topEntities = new LinkedHashMap<>();

        for (DuressAndScamIncident inc : allIncidents) {
            typeCounts.merge(inc.getIncidentType().name(), 1L, Long::sum);
            if (inc.getExtortedUpiId() != null && !inc.getExtortedUpiId().isBlank()) {
                topEntities.merge(inc.getExtortedUpiId(), inc.getConfirmationCount(), Integer::sum);
            } else if (inc.getCallerPhoneNumber() != null && !inc.getCallerPhoneNumber().isBlank()) {
                topEntities.merge(inc.getCallerPhoneNumber(), inc.getConfirmationCount(), Integer::sum);
            }
        }

        List<CategoryCount> incidentByType = typeCounts.entrySet().stream()
                .map(e -> new CategoryCount(e.getKey(), e.getValue()))
                .toList();

        List<CategoryCount> scansByVerdict = List.of(
                new CategoryCount("HIGH_PROBABILITY_AI_CLONE", highRiskScans),
                new CategoryCount("INCONCLUSIVE_STEP_UP_VERIFY", inconclusiveScans),
                new CategoryCount("LIKELY_AUTHENTIC_HUMAN", authenticScans)
        );

        return ThreatAnalyticsResponse.builder()
                .totalScans(totalScans)
                .highRiskCloneScans(highRiskScans)
                .totalScamReports(allIncidents.size())
                .activeDuressAlerts(activeDuress)
                .incidentByType(incidentByType)
                .scansByVerdict(scansByVerdict)
                .topTargetedUpiOrNumbers(topEntities)
                .build();
    }

    private ScamIncidentResponse toResponse(DuressAndScamIncident inc) {
        String alias = userRepository.findById(inc.getReportedByUserId())
                .map(u -> u.getFullName().split(" ")[0] + " (Verified)")
                .orElse("Guardian Member");

        int score = Math.min(100, 35 + (inc.getConfirmationCount() * 14)
                + (inc.getStatus() == DuressAndScamIncident.IncidentStatus.VERIFIED_SCAM ? 20 : 0));

        return ScamIncidentResponse.builder()
                .id(inc.getId())
                .circleId(inc.getCircleId())
                .incidentType(inc.getIncidentType().name())
                .callerPhoneNumber(inc.getCallerPhoneNumber())
                .extortedUpiId(inc.getExtortedUpiId())
                .scamScriptSummary(inc.getScamScriptSummary())
                .status(inc.getStatus().name())
                .confirmationCount(inc.getConfirmationCount())
                .upvotes(inc.getConfirmationCount())
                .threatScore(score)
                .reporterAlias(alias)
                .createdAt(inc.getCreatedAt())
                .build();
    }

    private String normalizeOptional(String s) {
        if (s == null || s.isBlank()) return null;
        return s.trim();
    }
}
