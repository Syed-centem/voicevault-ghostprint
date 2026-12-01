package com.voicevault.ghostprint.controller;

import com.voicevault.ghostprint.dto.ScamRadarDtos.AdminUpdateIncidentRequest;
import com.voicevault.ghostprint.dto.ScamRadarDtos.ScamIncidentResponse;
import com.voicevault.ghostprint.dto.ScamRadarDtos.ThreatAnalyticsResponse;
import com.voicevault.ghostprint.service.ScamCampaignService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@RequiredArgsConstructor
public class AdminThreatController {

    private final ScamCampaignService scamCampaignService;

    @GetMapping("/incidents")
    public ResponseEntity<List<ScamIncidentResponse>> getAllIncidents() {
        return ResponseEntity.ok(scamCampaignService.getAllIncidentsForAdmin());
    }

    @PatchMapping("/incidents/{id}")
    public ResponseEntity<ScamIncidentResponse> updateIncidentStatus(
            @PathVariable Long id,
            @Valid @RequestBody AdminUpdateIncidentRequest req) {
        return ResponseEntity.ok(scamCampaignService.updateIncidentStatus(id, req));
    }

    @GetMapping("/analytics")
    public ResponseEntity<ThreatAnalyticsResponse> getThreatAnalytics() {
        return ResponseEntity.ok(scamCampaignService.getThreatAnalytics());
    }
}
