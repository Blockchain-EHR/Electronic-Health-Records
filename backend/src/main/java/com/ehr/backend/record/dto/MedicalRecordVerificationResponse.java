package com.ehr.backend.record.dto;

import java.time.Instant;
import java.util.UUID;

public record MedicalRecordVerificationResponse(

        UUID recordId,

        String databaseHash,

        String recalculatedFileHash,

        boolean fileIntegrityValid,

        boolean existsOnBlockchain,

        boolean blockchainRecordValid,

        Instant blockchainTimestamp,

        String blockchainUploadedBy,

        boolean uploaderMatchesDoctor,

        boolean fullyVerified

) {
}