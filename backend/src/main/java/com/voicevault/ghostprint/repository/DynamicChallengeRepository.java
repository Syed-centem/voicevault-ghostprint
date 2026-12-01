package com.voicevault.ghostprint.repository;

import com.voicevault.ghostprint.entity.DynamicChallenge;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface DynamicChallengeRepository extends JpaRepository<DynamicChallenge, Long> {
    List<DynamicChallenge> findByCircleIdAndIsUsedFalseAndExpiresAtAfterOrderByCreatedAtDesc(
            Long circleId, Instant now);
}
