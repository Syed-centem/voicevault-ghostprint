package com.voicevault.ghostprint.controller;

import com.voicevault.ghostprint.dto.ForensicDtos.ForensicScanResponse;
import com.voicevault.ghostprint.entity.User;
import com.voicevault.ghostprint.service.AuthService;
import com.voicevault.ghostprint.service.ForensicDossierService;
import com.voicevault.ghostprint.service.ForensicService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/forensics")
@RequiredArgsConstructor
public class ForensicController {

    private final ForensicService forensicService;
    private final ForensicDossierService dossierService;
    private final AuthService authService;

    @PostMapping(value = "/scan", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ForensicScanResponse> scanAudio(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "unknownCaller", defaultValue = "false") boolean unknownCaller,
            @RequestParam(value = "callerNotes", required = false) String callerNotes,
            @RequestParam(value = "compressedPhoneCodec", defaultValue = "false") boolean compressedPhoneCodec,
            Authentication authentication) {

        User optionalUser = authService.getOptionalUser(authentication);
        return ResponseEntity.ok(
                forensicService.scanAudio(file, optionalUser, unknownCaller, callerNotes, compressedPhoneCodec)
        );
    }

    @PostMapping(value = "/analyze-chunk", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ForensicScanResponse> analyzeLiveChunk(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "unknownCaller", defaultValue = "true") boolean unknownCaller,
            @RequestParam(value = "callerNotes", required = false) String callerNotes,
            @RequestParam(value = "compressedPhoneCodec", defaultValue = "true") boolean compressedPhoneCodec,
            Authentication authentication) {

        User optionalUser = authService.getOptionalUser(authentication);
        return ResponseEntity.ok(
                forensicService.analyzeLiveChunk(file, optionalUser, unknownCaller, callerNotes, compressedPhoneCodec)
        );
    }

    @GetMapping("/sample-audio/{type}")
    public ResponseEntity<byte[]> getSampleAudio(@PathVariable String type) {
        byte[] wav = forensicService.generateSampleWav(type);
        String upper = type.toUpperCase();
        String fileName = upper.contains("REPLAY")
                ? "replay_attack_simulated.wav"
                : (upper.contains("CLONE") || upper.contains("SYNTHETIC") || upper.contains("VOCODER"))
                ? "ai_clone_vocoder_sample.wav"
                : "natural_human_sample.wav";

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("audio/wav"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + fileName + "\"")
                .body(wav);
    }

    @GetMapping("/scans/{scanId}/evidence-pdf")
    public ResponseEntity<byte[]> downloadEvidencePdf(@PathVariable Long scanId) {
        byte[] pdfBytes = dossierService.generateEvidencePdf(scanId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"VoiceVault_Forensic_Certificate_" + scanId + ".pdf\"")
                .body(pdfBytes);
    }

    @GetMapping("/history")
    public ResponseEntity<List<ForensicScanResponse>> getHistory(Authentication authentication) {
        User user = authService.getCurrentUser(authentication);
        return ResponseEntity.ok(forensicService.getUserScanHistory(user));
    }
}
