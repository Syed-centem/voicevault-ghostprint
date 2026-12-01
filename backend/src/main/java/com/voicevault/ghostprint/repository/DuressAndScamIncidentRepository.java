package com.voicevault.ghostprint.repository;

import com.voicevault.ghostprint.entity.DuressAndScamIncident;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface DuressAndScamIncidentRepository extends JpaRepository<DuressAndScamIncident, Long> {
    List<DuressAndScamIncident> findByCircleIdOrderByCreatedAtDesc(Long circleId);
    List<DuressAndScamIncident> findByIncidentTypeNotOrderByCreatedAtDesc(DuressAndScamIncident.IncidentType incidentType);
    List<DuressAndScamIncident> findAllByOrderByCreatedAtDesc();

    @Query("SELECT d FROM DuressAndScamIncident d WHERE d.incidentType <> 'SILENT_DURESS' " +
           "AND (LOWER(COALESCE(d.callerPhoneNumber, '')) LIKE LOWER(CONCAT('%', :query, '%')) " +
           "OR LOWER(COALESCE(d.extortedUpiId, '')) LIKE LOWER(CONCAT('%', :query, '%')) " +
           "OR LOWER(COALESCE(d.scamScriptSummary, '')) LIKE LOWER(CONCAT('%', :query, '%'))) " +
           "ORDER BY d.confirmationCount DESC, d.createdAt DESC")
    List<DuressAndScamIncident> searchPublicScamRadar(@Param("query") String query);

    List<DuressAndScamIncident> findByCallerPhoneNumberAndIncidentTypeNot(
            String callerPhoneNumber, DuressAndScamIncident.IncidentType incidentType);

    List<DuressAndScamIncident> findByExtortedUpiIdAndIncidentTypeNot(
            String extortedUpiId, DuressAndScamIncident.IncidentType incidentType);
}
