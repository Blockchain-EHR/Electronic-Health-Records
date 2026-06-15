package com.ehr.backend.audit;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AuditLogRepository
    extends JpaRepository<AuditLog, UUID> {

    List<AuditLog>
    findAllByPatient_IdOrderByCreatedAtDesc(
        UUID patientId
    );

    List<AuditLog>
    findAllByActor_IdOrTargetUser_IdOrderByCreatedAtDesc(
        UUID actorId,
        UUID targetUserId
    );

    List<AuditLog> findAllByOrderByCreatedAtDesc();
}