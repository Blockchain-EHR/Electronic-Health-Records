package com.ehr.backend.audit.dto;

import com.ehr.backend.audit.AuditAction;
import com.ehr.backend.user.Role;

import java.time.LocalDateTime;
import java.util.UUID;

public record AuditLogResponse(
    UUID id,
    AuditAction action,

    UUID actorUserId,
    String actorFullName,
    String actorEmail,
    Role actorRole,

    UUID patientId,
    UUID medicalRecordId,

    UUID targetUserId,
    String targetUserFullName,

    String transactionHash,
    String details,
    LocalDateTime createdAt
) {
}