package com.voicevault.ghostprint.repository;

import com.voicevault.ghostprint.entity.AudioForensicScan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AudioForensicScanRepository extends JpaRepository<AudioForensicScan, Long> {
    List<AudioForensicScan> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<AudioForensicScan> findTop20ByOrderByCreatedAtDesc();
    long countByVerdict(AudioForensicScan.Verdict verdict);
}
