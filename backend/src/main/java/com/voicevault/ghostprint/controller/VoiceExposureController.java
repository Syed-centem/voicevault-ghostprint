package com.voicevault.ghostprint.controller;

import com.voicevault.ghostprint.dto.ForensicDtos.ExposureProfileRequest;
import com.voicevault.ghostprint.dto.ForensicDtos.ExposureProfileResponse;
import com.voicevault.ghostprint.entity.User;
import com.voicevault.ghostprint.service.AuthService;
import com.voicevault.ghostprint.service.VoiceExposureService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/exposure")
@RequiredArgsConstructor
public class VoiceExposureController {

    private final VoiceExposureService exposureService;
    private final AuthService authService;

    @GetMapping("/profile")
    public ResponseEntity<ExposureProfileResponse> getProfile(Authentication authentication) {
        User user = authService.getCurrentUser(authentication);
        return ResponseEntity.ok(exposureService.getProfile(user));
    }

    @PutMapping("/audit")
    public ResponseEntity<ExposureProfileResponse> updateAudit(
            @Valid @RequestBody ExposureProfileRequest req,
            Authentication authentication) {
        User user = authService.getCurrentUser(authentication);
        return ResponseEntity.ok(exposureService.updateExposureAudit(user, req));
    }

    @PostMapping(value = "/baseline", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ExposureProfileResponse> enrollBaseline(
            @RequestParam("file") MultipartFile file,
            Authentication authentication) {
        User user = authService.getCurrentUser(authentication);
        return ResponseEntity.ok(exposureService.enrollBaseline(user, file));
    }
}
