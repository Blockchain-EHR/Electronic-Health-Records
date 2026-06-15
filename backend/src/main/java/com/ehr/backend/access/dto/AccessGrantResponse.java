package com.ehr.backend.access.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record AccessGrantResponse(
    UUID id,

    UUID patientId,
    String patientFullName,

    UUID doctorUserId,
    String doctorFullName,
    String doctorWalletAddress,

    boolean active,

    String grantTransactionHash,
    String revokeTransactionHash,

    LocalDateTime grantedAt,
    LocalDateTime revokedAt
) {
}