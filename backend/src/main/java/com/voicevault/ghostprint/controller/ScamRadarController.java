package com.voicevault.ghostprint.controller;

import com.voicevault.ghostprint.dto.ScamRadarDtos.ReportScamRequest;
import com.voicevault.ghostprint.dto.ScamRadarDtos.ScamIncidentResponse;
import com.voicevault.ghostprint.entity.User;
import com.voicevault.ghostprint.service.AuthService;
import com.voicevault.ghostprint.service.ScamCampaignService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/scam-radar")
@RequiredArgsConstructor
public class ScamRadarController {

    private final ScamCampaignService scamCampaignService;
    private final AuthService authService;

    @GetMapping("/public")
    public ResponseEntity<List<ScamIncidentResponse>> searchPublicRadar(
            @RequestParam(value = "query", required = false) String query) {
        return ResponseEntity.ok(scamCampaignService.searchPublicRadar(query));
    }

    @PostMapping("/report")
    public ResponseEntity<ScamIncidentResponse> reportScam(
            @Valid @RequestBody ReportScamRequest req,
            Authentication authentication) {
        User user = authService.getCurrentUser(authentication);
        return ResponseEntity.status(HttpStatus.CREATED).body(scamCampaignService.reportScam(user, req));
    }

    @PostMapping("/{incidentId}/confirm")
    public ResponseEntity<ScamIncidentResponse> confirmIncident(@PathVariable Long incidentId) {
        return ResponseEntity.ok(scamCampaignService.confirmIncident(incidentId));
    }
}
