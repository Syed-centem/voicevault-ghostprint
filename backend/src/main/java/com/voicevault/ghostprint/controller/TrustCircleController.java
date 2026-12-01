package com.voicevault.ghostprint.controller;

import com.voicevault.ghostprint.dto.SafeWordDtos.*;
import com.voicevault.ghostprint.dto.ScamRadarDtos.ScamIncidentResponse;
import com.voicevault.ghostprint.entity.User;
import com.voicevault.ghostprint.service.AuthService;
import com.voicevault.ghostprint.service.TrustCircleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/circles")
@RequiredArgsConstructor
public class TrustCircleController {

    private final TrustCircleService circleService;
    private final AuthService authService;

    @GetMapping
    public ResponseEntity<List<CircleSummaryResponse>> listMyCircles(Authentication authentication) {
        User user = authService.getCurrentUser(authentication);
        return ResponseEntity.ok(circleService.listUserCircles(user));
    }

    @PostMapping
    public ResponseEntity<CircleSummaryResponse> createCircle(
            @Valid @RequestBody CreateCircleRequest req,
            Authentication authentication) {
        User user = authService.getCurrentUser(authentication);
        return ResponseEntity.status(HttpStatus.CREATED).body(circleService.createCircle(user, req));
    }

    @PostMapping("/join")
    public ResponseEntity<CircleSummaryResponse> joinCircle(
            @Valid @RequestBody JoinCircleRequest req,
            Authentication authentication) {
        User user = authService.getCurrentUser(authentication);
        return ResponseEntity.ok(circleService.joinCircle(user, req));
    }

    @GetMapping("/{circleId}/safeword")
    public ResponseEntity<RollingSafeWordResponse> getRollingSafeWord(
            @PathVariable Long circleId,
            Authentication authentication) {
        User user = authService.getCurrentUser(authentication);
        return ResponseEntity.ok(circleService.getCurrentSafeWord(user, circleId));
    }

    @PostMapping("/{circleId}/challenge")
    public ResponseEntity<ChallengePromptResponse> generateChallenge(
            @PathVariable Long circleId,
            Authentication authentication) {
        User user = authService.getCurrentUser(authentication);
        return ResponseEntity.ok(circleService.generateAntiReplayChallenge(user, circleId));
    }

    @PostMapping("/{circleId}/duress-phrase")
    public ResponseEntity<CircleSummaryResponse> setDuressPhrase(
            @PathVariable Long circleId,
            @Valid @RequestBody SetDuressPhraseRequest req,
            Authentication authentication) {
        User user = authService.getCurrentUser(authentication);
        return ResponseEntity.ok(circleService.setDuressPhrase(user, circleId, req));
    }

    @PostMapping("/{circleId}/verify-caller")
    public ResponseEntity<VerifyCallerResponse> verifyCaller(
            @PathVariable Long circleId,
            @Valid @RequestBody VerifyCallerRequest req,
            Authentication authentication) {
        User user = authService.getCurrentUser(authentication);
        return ResponseEntity.ok(circleService.verifyCallerPhrase(user, circleId, req));
    }

    @GetMapping("/{circleId}/alerts")
    public ResponseEntity<List<ScamIncidentResponse>> getCircleAlerts(
            @PathVariable Long circleId,
            Authentication authentication) {
        User user = authService.getCurrentUser(authentication);
        return ResponseEntity.ok(circleService.getCircleAlerts(user, circleId));
    }

    @PostMapping("/{circleId}/resolve-alert")
    public ResponseEntity<CircleSummaryResponse> resolveAlert(
            @PathVariable Long circleId,
            @RequestBody(required = false) ResolveAlertRequest req,
            Authentication authentication) {
        User user = authService.getCurrentUser(authentication);
        return ResponseEntity.ok(circleService.resolveCircleAlert(user, circleId, req));
    }
}
