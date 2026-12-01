package com.voicevault.ghostprint.repository;

import com.voicevault.ghostprint.entity.TrustCircle;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TrustCircleRepository extends JpaRepository<TrustCircle, Long> {
    Optional<TrustCircle> findByInviteCode(String inviteCode);
    List<TrustCircle> findByAlertStatus(TrustCircle.AlertStatus alertStatus);
}
