package com.voicevault.ghostprint.service;

import com.voicevault.ghostprint.entity.TrustCircle;
import com.voicevault.ghostprint.repository.TrustCircleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Background @Scheduled monitor for active Critical Duress Alerts across Trust Circles.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CircleAlertScheduler {

    private final TrustCircleRepository circleRepository;

    @Scheduled(fixedRate = 60000)
    public void monitorActiveDuressAlerts() {
        List<TrustCircle> activeAlerts = circleRepository.findByAlertStatus(TrustCircle.AlertStatus.CRITICAL_DURESS_ALERT);
        if (!activeAlerts.isEmpty()) {
            log.warn("[GhostPrint Guardian Monitor] {} Trust Circle(s) currently in CRITICAL_DURESS_ALERT state.",
                    activeAlerts.size());
        }
    }
}
